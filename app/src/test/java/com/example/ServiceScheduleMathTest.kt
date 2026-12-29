package com.example

import com.example.data.model.IntervalUnit
import com.example.data.model.ServiceScheduleStatus
import com.example.data.repository.computeScheduleProgress
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class ServiceScheduleMathTest {

  private val now = 1_800_000_000_000L

  private fun days(elapsedHours: Long, interval: Double = 30.0) = computeScheduleProgress(
    IntervalUnit.DAYS, interval, 5.0, now - TimeUnit.HOURS.toMillis(elapsedHours), null, 0.0, now
  )

  private fun meter(last: Double?, current: Double) =
    computeScheduleProgress(IntervalUnit.HOURS, 50.0, 10.0, null, last, current, now)

  @Test
  fun `day schedule started today is on track`() {
    assertEquals(ServiceScheduleStatus.ON_TRACK, days(0).status)
    assertEquals(30.0, days(0).remaining, 0.0)
  }

  @Test
  fun `day schedule due in one hour is due soon and not overdue`() {
    val result = days(30L * 24 - 1)
    assertEquals(ServiceScheduleStatus.DUE_SOON, result.status)
    assertEquals(1.0, result.remaining, 0.0)
  }

  @Test
  fun `day schedule one hour late is overdue by one day`() {
    val result = days(30L * 24 + 1)
    assertEquals(ServiceScheduleStatus.OVERDUE, result.status)
    assertEquals(-1.0, result.remaining, 0.0)
  }

  @Test
  fun `meter schedule counts from the last completed reading`() {
    assertEquals(ServiceScheduleStatus.ON_TRACK, meter(1200.0, 1200.0).status)
    assertEquals(ServiceScheduleStatus.DUE_SOON, meter(1200.0, 1240.0).status)
    assertEquals(ServiceScheduleStatus.OVERDUE, meter(1200.0, 1250.0).status)
  }
}
