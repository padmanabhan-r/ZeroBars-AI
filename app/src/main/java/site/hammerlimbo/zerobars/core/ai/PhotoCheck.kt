package site.hammerlimbo.zerobars.core.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.math.max

/** "What's this?": one photo plus a question, on the phone first. */
object PhotoCheck {
    const val PROMPT = """You are looking at one photo a hiker took on the trail with no signal. Say briefly what it most likely shows and what it means for them.
Rules:
- At most 2 short sentences. Say how sure you are.
- Never say a plant, berry or mushroom is safe to eat or touch.
- If it shows a bite, sting, wound or injury, set k to "wound" and say only what it looks like.
Reply with JSON only: {"k":"plant|animal|terrain|wound|other","a":"<answer>","c":"h|m|l"}"""

    /** Added in code to every plant answer, whatever the model said. */
    const val PLANT_LINE = "Never eat or touch a wild plant, berry or mushroom because of a photo."

    data class Result(val kind: String, val answer: Answer)

    fun parse(text: String, served: Served, ms: Long): Result? {
        val o = ModelJson.objectOrNull(text) ?: return null
        val a = o["a"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val k = o["k"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: "other"
        val c = when (o["c"]?.jsonPrimitive?.contentOrNull?.firstOrNull()) { 'h' -> Confidence.HIGH; 'm' -> Confidence.MEDIUM; else -> Confidence.LOW }
        return finish(k, a, c, served, ms)
    }

    fun finish(kind: String, raw: String, c: Confidence, served: Served, ms: Long): Result {
        val clean = AnswerCheck.stripFalsePromises(raw)
        val text = if (kind == "plant" && !clean.contains(PLANT_LINE)) "$clean $PLANT_LINE" else clean
        // A plant photo is always a safety answer, so an on-device one is always re-checked online.
        val safety = kind == "plant" || kind == "wound" || kind == "animal"
        return Result(kind, Answer(text, if (kind == "plant" && c == Confidence.HIGH) Confidence.MEDIUM else c, safety, served, ms))
    }

    /** Decodes and scales to at most [maxSide] px, keeping memory and on-device tokens low. */
    fun load(file: File, maxSide: Int = 1024): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val b = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = maxSide.toFloat() / max(b.width, b.height)
        return if (scale >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * scale).toInt(), (b.height * scale).toInt(), true)
    }
}
