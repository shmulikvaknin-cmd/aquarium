package com.expensetracker.app.planner

import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import com.expensetracker.app.planner.command.CalendarSnapshot
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandCorrection
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.logic.MeetingConflicts
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.model.TaskKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Meetings kept on the phone, clashes, weekdays that are not clear, and "לא בארבע, בחמש". */
class MeetingAndCorrectionTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    // Thursday, 10 December 2026, 10:00.
    private val now = at("2026-12-10T10:00")
    private val agent = CommandAgent(zone)
    private fun handle(text: String, ctx: CommandContext = CommandContext(now = now)) = agent.handle(text, ctx)

    private fun confirm(text: String, ctx: CommandContext = CommandContext(now = now)): CommandOutcome.Confirm {
        val outcome = handle(text, ctx)
        assertTrue("expected a confirmation for \"$text\", got $outcome", outcome is CommandOutcome.Confirm)
        return outcome as CommandOutcome.Confirm
    }

    private fun clarify(text: String): CommandOutcome.Clarify {
        val outcome = handle(text)
        assertTrue("expected a question for \"$text\", got $outcome", outcome is CommandOutcome.Clarify)
        return outcome as CommandOutcome.Clarify
    }

    private fun task(c: CommandOutcome.Confirm) = (c.action as PlannedAction.AddTask).task

    @Test
    fun meetingOnThursdaySaidOnAThursdayAsksWhichThursdayThenWhichFour() {
        val day = clarify("קבע פגישה עם יוסי ביום חמישי בארבע")
        assertEquals("התכוונת להיום (10/12) או ליום חמישי הבא (17/12)?", day.question)

        val hour = clarify(day.options[1].followUp)
        assertTrue(hour.question, hour.question.contains("אחר הצהריים"))
        val afternoon = hour.options.single { it.label.startsWith("אחר הצהריים") }

        val c = confirm(afternoon.followUp)
        val meeting = task(c)
        assertEquals(TaskKind.MEETING, meeting.kind)
        assertEquals("פגישה עם יוסי", meeting.title)
        assertEquals(at("2026-12-17T16:00"), meeting.dueAt)
        assertEquals(at("2026-12-17T17:00"), meeting.endAt)
        // Never claimed to be in the calendar.
        assertTrue(c.summary, c.summary.contains("באפליקציה בלבד, לא ביומן Google"))
        assertTrue(c.summary, c.summary.contains("היומן לא מחובר"))
    }

    @Test
    fun nextWeekdayIsAskedNotGuessed() {
        val q = clarify("תזכיר לי ביום ראשון הבא בשעה 16:00 לאסוף את הילדים")
        assertEquals("התכוונת ליום ראשון הקרוב (13/12) או לזה שאחריו (20/12)?", q.question)
        assertEquals(at("2026-12-13T16:00"), task(confirm(q.options[0].followUp)).dueAt)
        assertEquals(at("2026-12-20T16:00"), task(confirm(q.options[1].followUp)).dueAt)
        // A plain weekday that is not today stays clear: the coming Sunday.
        assertEquals(at("2026-12-13T16:00"), task(confirm("תזכיר לי ביום ראשון בשעה 16:00 לאסוף את הילדים")).dueAt)
    }

    @Test
    fun meetingShowsClashesWithTheCalendarAndLocalMeetings() {
        val event = CalendarEvent(
            "e1", "ישיבת צוות", Instant.ofEpochMilli(at("2026-12-17T16:30")), Instant.ofEpochMilli(at("2026-12-17T17:30")),
            source = CalendarSource.GOOGLE,
        )
        val allDay = CalendarEvent(
            "e2", "יום הולדת", Instant.ofEpochMilli(at("2026-12-17T00:00")), Instant.ofEpochMilli(at("2026-12-18T00:00")),
            isAllDay = true, source = CalendarSource.GOOGLE,
        )
        val local = TaskItem(id = 7, title = "פגישה עם רינה", dueAt = at("2026-12-17T15:30"), endAt = at("2026-12-17T16:15"), kind = TaskKind.MEETING)
        val window = EventWindow(Instant.ofEpochMilli(now), Instant.ofEpochMilli(at("2026-12-18T00:00")))
        val ctx = CommandContext(now = now, tasks = listOf(local), calendar = CalendarSnapshot(listOf(event, allDay), window))

        val c = confirm("קבע פגישה עם דנה ב-17/12 בשעה 16:00", ctx)
        assertTrue(c.summary, c.summary.contains("⚠ התנגשות"))
        assertTrue(c.summary, c.summary.contains("ישיבת צוות (ביומן"))
        assertTrue(c.summary, c.summary.contains("פגישה עם רינה (באפליקציה"))
        assertFalse("an all-day event is not a clash", c.summary.contains("יום הולדת"))

        // A free slot says the calendar was checked.
        val free = confirm("קבע פגישה עם דנה ב-17/12 בשעה 19:00", ctx)
        assertTrue(free.summary, free.summary.contains("אין התנגשות ביומן ובאפליקציה"))
        assertEquals(1, MeetingConflicts.local(listOf(local), at("2026-12-17T16:00"), at("2026-12-17T17:00")).size)
    }

    @Test
    fun correctionReplacesOnlyThePartNamed() {
        val original = "תזכיר לי מחר בארבע אחר הצהריים להתקשר לדנה"
        assertEquals(at("2026-12-11T16:00"), task(confirm(original)).dueAt)

        val corrected = CommandCorrection.apply(original, "לא בארבע, בחמש")!!
        val fixed = task(confirm(corrected))
        assertEquals(at("2026-12-11T17:00"), fixed.dueAt)
        assertEquals("להתקשר לדנה", fixed.title)

        assertEquals(at("2026-12-12T16:00"), task(confirm(CommandCorrection.apply(original, "לא מחר אלא מחרתיים")!!)).dueAt)
        // A part that is not in the command is not guessed.
        assertNull(CommandCorrection.apply(original, "לא בשש, בשבע"))
        assertTrue(CommandCorrection.looksLikeCorrection("לא בארבע, בחמש"))
        assertFalse(CommandCorrection.looksLikeCorrection("לא חשוב"))
    }

    @Test
    fun spokenExamplesAreUnderstood() {
        // "בתשע" alone could be morning or evening: ask.
        assertEquals(2, clarify("תזכיר לי מחר בתשע להתקשר לדנה").options.size)
        assertTrue(handle("מה יש לי היום?") is CommandOutcome.Answer)
        assertTrue(handle("כמה הוצאתי השבוע על אוכל?") is CommandOutcome.Answer)
    }
}
