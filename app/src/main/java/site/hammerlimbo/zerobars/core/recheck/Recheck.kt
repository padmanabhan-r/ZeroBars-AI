package site.hammerlimbo.zerobars.core.recheck

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import site.hammerlimbo.zerobars.MainActivity
import site.hammerlimbo.zerobars.R
import site.hammerlimbo.zerobars.ZeroBarsApp
import site.hammerlimbo.zerobars.core.ai.AiException
import site.hammerlimbo.zerobars.core.ai.AiFailure
import site.hammerlimbo.zerobars.core.ai.AiUse
import site.hammerlimbo.zerobars.core.ai.AnswerCheck
import java.util.concurrent.TimeUnit

/**
 * Answers made on the phone that were unsure or touched safety are asked again online once there is a network. Runs
 * in the background, so it is cloud only (on-device inference needs the app in the foreground). Triage and SOS are
 * never queued: they never leave the phone.
 */
object Recheck {
    private const val WORK = "recheck"
    const val CHANNEL = "rechecks"

    fun schedule(context: Context) {
        val req = OneTimeWorkRequestBuilder<RecheckWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun notify(context: Context, question: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Re-checked answers", NotificationManager.IMPORTANCE_DEFAULT))
        // Opens Trail › Ask, where the phone's answer and the online one sit side by side.
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_ASK)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_history)
            .setContentTitle("Updated answer for: $question")
            .setContentText("Re-checked online. Open ZeroBars AI to compare.")
            .setContentIntent(open).setAutoCancel(true).build()
        nm.notify(question.hashCode(), n)
    }
}

/** "Back online: 3 things from your flight are ready." */
fun Recheck.notifyLanding(context: Context, n: Int) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CHANNEL, "Re-checked answers", NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val n2 = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_flight)
        .setContentTitle("Back online: ${if (n == 1) "1 thing" else "$n things"} from your flight ${if (n == 1) "is" else "are"} ready")
        .setContentText("Open ZeroBars AI to send them.")
        .setContentIntent(open).setAutoCancel(true).build()
    nm.notify(7_001, n2)
}

class RecheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as ZeroBarsApp).container
        if (c.journal.entries.value.isEmpty()) c.journal.load()
        val queued = c.journal.entries.value.filter { it.kind == "ask" && it.recheckState == "queued" && it.prompt.isNotBlank() }
        for (e in queued) {
            try {
                val image = e.imagePath.takeIf { it.isNotBlank() }?.let { site.hammerlimbo.zerobars.core.ai.PhotoCheck.load(java.io.File(it)) }
                val r = c.ai.generate(AiUse.Recheck, e.prompt, image)
                val text = (if (image != null) site.hammerlimbo.zerobars.core.ai.PhotoCheck.parse(r.text, r.served, r.latencyMs)?.answer?.text else null)
                    ?: AnswerCheck.parse(r.text)?.first ?: r.text.trim().take(400)
                if (text.isBlank()) continue
                c.journal.update(e.id) {
                    it.copy(recheckState = "done", recheckAnswer = AnswerCheck.stripFalsePromises(text), recheckAtMillis = System.currentTimeMillis())
                }
                Recheck.notify(applicationContext, e.question)
            } catch (ex: AiException) {
                return when (ex.failure) {
                    AiFailure.OFFLINE, AiFailure.BUSY, AiFailure.TIMEOUT, AiFailure.OTHER -> Result.retry()
                    else -> Result.failure() // quota or App Check: leave queued, try on a later run
                }
            }
        }
        // Assistant answers made on the phone that the person asked to have checked online.
        try {
            if (!c.assistant.runQueued()) return Result.failure()
            if (!c.assistant.runLanding()) return Result.failure()
        } catch (ex: AiException) {
            return Result.retry()
        }
        return Result.success()
    }
}
