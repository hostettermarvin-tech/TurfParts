package com.example.data.repository

import com.example.data.model.IntervalUnit
import com.example.data.model.ServiceScheduleStatus
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.floor

data class ScheduleProgress(
    val nextDue: Double,
    val remaining: Double,
    val progress: Float,
    val status: ServiceScheduleStatus
)

fun computeScheduleProgress(
    intervalUnit: IntervalUnit,
    intervalValue: Double,
    warningThreshold: Double,
    lastCompletedAt: Long?,
    lastCompletedMeter: Double?,
    currentMeter: Double,
    now: Long
): ScheduleProgress {
    val safeInterval = intervalValue.coerceAtLeast(1.0)
    if (intervalUnit == IntervalUnit.DAYS) {
        val dayMillis = TimeUnit.DAYS.toMillis(1).toDouble()
        val elapsedDays = ((now - (lastCompletedAt ?: now)) / dayMillis).coerceAtLeast(0.0)
        val exactRemaining = intervalValue - elapsedDays
        // Round away from zero so a due date hours away is not "0 days" and a late one is at least 1
        val remainingDays = if (exactRemaining > 0) ceil(exactRemaining) else floor(exactRemaining)
        val status = when {
            exactRemaining <= 0.0 -> ServiceScheduleStatus.OVERDUE
            // No recorded completion: there is no date to count from, so ask for attention
            lastCompletedAt == null -> ServiceScheduleStatus.DUE_SOON
            remainingDays <= warningThreshold -> ServiceScheduleStatus.DUE_SOON
            else -> ServiceScheduleStatus.ON_TRACK
        }
        return ScheduleProgress(
            nextDue = intervalValue,
            remaining = remainingDays,
            progress = (elapsedDays / safeInterval).toFloat().coerceIn(0f, 1f),
            status = status
        )
    }

    val baseMeter = lastCompletedMeter ?: 0.0
    val remaining = baseMeter + intervalValue - currentMeter
    return ScheduleProgress(
        nextDue = baseMeter + intervalValue,
        remaining = remaining,
        progress = ((currentMeter - baseMeter).coerceAtLeast(0.0) / safeInterval).toFloat().coerceIn(0f, 1f),
        status = when {
            remaining <= 0.0 -> ServiceScheduleStatus.OVERDUE
            remaining <= warningThreshold -> ServiceScheduleStatus.DUE_SOON
            else -> ServiceScheduleStatus.ON_TRACK
        }
    )
}
