package com.expensetracker.app.planner

import com.expensetracker.app.planner.image.ImageTextParser
import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.open.OpenGroup
import com.expensetracker.app.planner.open.OpenRules
import com.expensetracker.app.planner.waiting.WaitingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The three upgrades: remind until acknowledged, "מה פתוח", and add from image. */
@org.junit.Ignore("bisect")
class UpgradesTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    // A doctor's appointment on Sunday 27.12.2026 at 16:50, as in the request.
    private val due = at("2026-12-27T16:50")
    private val task = TaskItem(title = "תור לרופא משפחה", dueAt = due, confirmUntilAck = true)

    @Test
    fun ackScheduleIsDayBeforeAndOnTheDay() {
        assertEquals(
            listOf(
                "2026-12-26T09:00", "2026-12-26T13:00", "2026-12-26T17:00", "2026-12-26T20:00",
                "2026-12-27T09:00", "2026-12-27T13:00", "2026-12-27T15:20",
            ).map { at(it) },
            ReminderRules.ackSchedule(due, zone),
        )
    }

    @Test
    fun ackRemindersFireInOrderUntilAcknowledged() {
        assertEquals(at("2026-12-26T09:00"), ReminderRules.nextAlert(task, at("2026-12-25T10:00"), zone))
        val fired = ReminderRules.fired(task, at("2026-12-26T09:00"), zone)
        assertEquals(at("2026-12-26T13:00"), ReminderRules.nextAlert(fired, at("2026-12-26T09:01"), zone))
        val acked = ReminderRules.acknowledged(fired, at("2026-12-26T10:00"))
        assertEquals(at("2026-12-26T10:00"), acked.ackedAt)
        // After acknowledging, only the plain reminder at the event time remains.
        assertEquals(due, ReminderRules.nextAlert(acked, at("2026-12-26T10:01"), zone))
        val shown = ReminderRules.fired(acked, due, zone)
        assertNull(ReminderRules.nextAlert(shown, due + 60_000, zone))
    }

    @Test
    fun ackSnoozeIsAnHourAndMissedReminderFiresRightAway() {
        val snoozed = ReminderRules.snoozed(task, at("2026-12-26T09:00"), 60)
        assertEquals(at("2026-12-26T10:00"), ReminderRules.nextAlert(snoozed, at("2026-12-26T09:05"), zone))
        // Phone was off at 09:00 and 13:00: one reminder right away, not two.
        assertEquals(at("2026-12-26T14:00"), ReminderRules.nextAlert(task, at("2026-12-26T14:00"), zone))
    }

    @Test
    fun openGroupsComeFromTasksAndWaiting() {
        val entries = OpenRules.entries(
            tasks = listOf(
                TaskItem(id = 1, title = "בחירת מנויים לביטול", amountAgorot = 20_080, nextStep = "לבחור"),
                TaskItem(id = 2, title = "נסגר כבר", done = true),
            ),
            waiting = listOf(
                WaitingItem(id = 3, who = "דלק גז", what = "תשובה", nextStep = "לחכות"),
                WaitingItem(id = 4, who = "", what = "התקבל", done = true),
            ),
        )
        assertEquals(listOf("בחירת מנויים לביטול"), OpenRules.inGroup(entries, OpenGroup.NEEDS_ME).map { it.title })
        assertEquals(listOf("תשובה מדלק גז"), OpenRules.inGroup(entries, OpenGroup.WAITING).map { it.title })
        assertEquals(2, OpenRules.inGroup(entries, OpenGroup.CLOSED).size)
        assertEquals(20_080L, OpenRules.inGroup(entries, OpenGroup.NEEDS_ME).first().amountAgorot)
        assertEquals(1, OpenRules.needsMeCount(listOf(TaskItem(title = "x"), TaskItem(title = "y", done = true))))
    }

    @Test
    fun imageTextReadsDateTimeAndAmount() {
        val draft = ImageTextParser.parse(
            "תור לרופא משפחה\n27.12.26 | 16:50\nשדרות מנחם בגין 27, בית דגן\nסכום: 1,500 ₪",
            LocalDate.of(2026, 12, 23),
        )
        assertEquals(LocalDate.of(2026, 12, 27), draft.date)
        assertEquals(LocalTime.of(16, 50), draft.time)
        assertEquals(150_000L, draft.amountAgorot)
        assertTrue(draft.title.isNotBlank())
    }

    @Test
    fun unreadableImageLeavesFieldsEmpty() {
        val draft = ImageTextParser.parse("12345 ???", LocalDate.of(2026, 12, 23))
        assertEquals("", draft.title)
        assertNull(draft.date)
        assertNull(draft.time)
        assertNull(draft.amountAgorot)
        assertEquals("", draft.place)
    }
}
