package com.dayflow.app.core

import kotlin.math.max
import kotlin.math.roundToInt

/** Local-first models and deterministic planning logic. No network or AI key required. */
enum class ActivityArea { LEARNING, RESPONSIBILITIES, PERSONAL, REST, OTHER }

data class PlannedAction(
    val id: String,
    val title: String,
    val estimatedMinutes: Int,
    val priority: Int = 2,
    val completed: Boolean = false,
    val deadlineEpochMillis: Long? = null
)

data class ScheduledAction(val action: PlannedAction, val startMinute: Int, val endMinute: Int)

data class TimeRecord(val area: ActivityArea, val minutes: Int, val label: String = "")

data class Goal(val title: String, val outcome: String, val milestones: List<String>)

data class DayReflection(
    val wentWell: String = "",
    val blockers: String = "",
    val adjustment: String = ""
)

data class EstimateHistory(val estimatedMinutes: Int, val actualMinutes: Int)

/** Rebuilds the remaining plan from now, keeping high-priority work first. */
object AdaptiveDayEngine {
    fun reschedule(actions: List<PlannedAction>, startMinute: Int, availableMinutes: Int): List<ScheduledAction> {
        var cursor = startMinute.coerceIn(0, 1439)
        var budget = max(0, availableMinutes)
        return actions.filterNot { it.completed }
            .sortedWith(compareByDescending<PlannedAction> { it.priority }.thenBy { it.deadlineEpochMillis ?: Long.MAX_VALUE })
            .mapNotNull { action ->
                val duration = action.estimatedMinutes.coerceIn(5, 480)
                if (duration > budget) null else {
                    val slot = ScheduledAction(action, cursor, cursor + duration)
                    cursor += duration
                    budget -= duration
                    slot
                }
            }
    }
}

/** Splits broad tasks into useful next actions without pretending to know subject-specific content. */
object TaskIntelligence {
    fun breakdown(title: String): List<String> {
        val clean = title.trim().ifBlank { "Untitled task" }
        return listOf("Prepare what you need for: $clean", "Work on the first small part", "Review the result and decide the next step")
    }

    fun estimateMinutes(history: List<EstimateHistory>, fallback: Int = 25): Int {
        val valid = history.filter { it.estimatedMinutes > 0 && it.actualMinutes > 0 }
        if (valid.isEmpty()) return fallback.coerceIn(5, 240)
        val ratios = valid.takeLast(8).map { it.actualMinutes.toDouble() / it.estimatedMinutes }
        return (fallback * ratios.average()).roundToInt().coerceIn(5, 240)
    }
}

/** Compares planned and actual effort and returns a gentle calibration factor. */
object RealityTracker {
    fun calibration(history: List<EstimateHistory>): Double {
        val valid = history.filter { it.estimatedMinutes > 0 && it.actualMinutes > 0 }
        if (valid.isEmpty()) return 1.0
        return (valid.takeLast(10).map { it.actualMinutes.toDouble() / it.estimatedMinutes }.average())
            .coerceIn(0.5, 2.0)
    }
}

/** Turns a long-term goal into milestones; users can edit every generated step. */
object GoalActionEngine {
    fun create(title: String, outcome: String): Goal {
        val subject = title.trim().ifBlank { "Your goal" }
        return Goal(subject, outcome.trim(), listOf("Define the first measurable milestone", "Schedule the next action", "Review progress and adjust"))
    }
}

object BalanceEngine {
    fun totals(records: List<TimeRecord>): Map<ActivityArea, Int> =
        ActivityArea.entries.associateWith { area -> records.filter { it.area == area }.sumOf { max(0, it.minutes) } }

    fun share(records: List<TimeRecord>, area: ActivityArea): Float {
        val total = records.sumOf { max(0, it.minutes) }
        return if (total == 0) 0f else totals(records)[area]!!.toFloat() / total
    }
}
