package site.hammerlimbo.zerobars.core.ai

import android.content.Context
import java.time.LocalDate

/**
 * Each install gets a share of the project's free-tier cloud quota per day, so one phone cannot spend the demo's
 * whole allowance during judging. On-device answers are never counted.
 */
class CloudBudget(
    context: Context,
    private val perDay: Int = DEFAULT_PER_DAY,
    name: String = "zerobars_budget",
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Synchronized
    fun tryTake(): Boolean {
        val day = today().toString()
        val used = if (sp.getString("day", null) == day) sp.getInt("used", 0) else 0
        if (used >= perDay) return false
        sp.edit().putString("day", day).putInt("used", used + 1).apply()
        return true
    }

    fun hasLeft(): Boolean = usedToday() < perDay

    fun usedToday(): Int = if (sp.getString("day", null) == today().toString()) sp.getInt("used", 0) else 0

    companion object {
        const val DEFAULT_PER_DAY = 40
        /** Assistant chats get their own share, so chatting never uses up the trail's online answers. */
        const val ASSISTANT_PER_DAY = 60
    }
}
