package com.expensetracker.app.planner

import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.CommandParser
import com.expensetracker.app.planner.command.ParsedCommand
import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.waiting.WaitingItem
import com.expensetracker.app.planner.waiting.WaitingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WaitingTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-10T10:00")
    private val today = LocalDate.of(2026, 12, 10)

    @Test
    fun parsesWhoAndWhat() {
        assertEquals(ParsedCommand.Waiting("דני", "תשובה על ההצעה"), CommandParser.parse("אני מחכה לתשובה מדני על ההצעה", today))
        assertEquals(ParsedCommand.Waiting("הבנק", "אישור על ההלוואה"), CommandParser.parse("מחכה לאישור מהבנק על ההלוואה", today))
        assertEquals(ParsedCommand.Waiting("", "תוצאות בדיקת דם"), CommandParser.parse("ממתין לתוצאות בדיקת דם", today))
        assertEquals(ParsedCommand.Waiting("דני כהן", "תשובה"), CommandParser.parse("מחכה לתשובה מדני כהן", today))
    }

    @Test
    fun agentConfirmsBeforeAddingAndAsksWhenEmpty() {
        val agent = CommandAgent(zone)
        val outcome = agent.handle("אני מחכה לתשובה מדני על ההצעה", CommandContext(now = now)) as CommandOutcome.Confirm
        val item = (outcome.action as PlannedAction.AddWaiting).item
        assertEquals("דני", item.who)
        assertEquals(at("2026-12-13T09:00"), item.checkAt)
        assertTrue(outcome.summary.contains("• ממי: דני"))
        assertTrue(agent.handle("אני מחכה", CommandContext(now = now)) is CommandOutcome.Clarify)
    }

    @Test
    fun orderDueAndReminder() {
        val items = listOf(
            WaitingItem(1, "דני", "הצעה", checkAt = at("2026-12-12T09:00")),
            WaitingItem(2, "הבנק", "אישור", checkAt = at("2026-12-09T09:00")),
            WaitingItem(3, "", "תוצאות"),
            WaitingItem(4, "רינה", "חוזה", done = true, doneAt = at("2026-12-10T08:00")),
        )
        assertEquals(listOf(2L, 1L, 3L, 4L), items.sortedWith(WaitingRules.order).map { it.id })
        assertEquals(listOf(2L), WaitingRules.dueForCheck(items, now, zone).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), WaitingRules.filter(items, "", showDone = false).map { it.id })
        assertEquals(listOf(1L), WaitingRules.filter(items, "דני", showDone = true).map { it.id })
        val reminder = WaitingRules.toReminder(items[2], fallbackAt = 42)
        assertEquals("לבדוק: תוצאות", reminder.title)
        assertEquals(42L, reminder.dueAt)
        assertEquals("לבדוק: אישור מהבנק", WaitingRules.toReminder(items[1], 0).title)
    }
}
