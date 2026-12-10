package com.expensetracker.app.assistant.data

import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.data.AssistantRepository.SourceResult
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CombineSourcesTest {

    private val window = EventWindow(Instant.parse("2026-12-10T00:00:00Z"), Instant.parse("2026-12-18T00:00:00Z"))

    private fun event(id: String, source: CalendarSource) = CalendarEvent(
        id, id, Instant.parse("2026-12-10T09:00:00Z"), Instant.parse("2026-12-10T10:00:00Z"), false, null, source,
    )

    private val googleEvents = SourceResult.Events(CalendarSource.GOOGLE, listOf(event("g1", CalendarSource.GOOGLE)))
    private val microsoftEvents = SourceResult.Events(CalendarSource.MICROSOFT, listOf(event("m1", CalendarSource.MICROSOFT)))

    @Test
    fun bothCalendarsAreMerged() {
        val result = AssistantRepository.combine(listOf(googleEvents, microsoftEvents), window) as LoadResult.Success
        assertEquals(listOf("g1", "m1"), result.events.map { it.id })
        assertEquals(listOf(CalendarSource.GOOGLE, CalendarSource.MICROSOFT), result.sources)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun oneFailingCalendarDoesNotHideTheOther() {
        val needsPermission = LoadResult.NeedsPermission(CalendarSource.MICROSOFT)
        val result = AssistantRepository.combine(
            listOf(googleEvents, SourceResult.Problem(CalendarSource.MICROSOFT, needsPermission)), window,
        ) as LoadResult.Success
        assertEquals(listOf("g1"), result.events.map { it.id })
        assertEquals(listOf("Outlook Calendar: נדרש אישור גישה מחדש."), result.problems)
        assertEquals(needsPermission, result.permissionNeeded)
    }

    @Test
    fun whenAllFailTheMostActionableStateWins() {
        val failed = SourceResult.Problem(CalendarSource.GOOGLE, LoadResult.Failed("x"))
        val offline = SourceResult.Problem(CalendarSource.GOOGLE, LoadResult.Offline)
        val permission = SourceResult.Problem(CalendarSource.MICROSOFT, LoadResult.NeedsPermission(CalendarSource.MICROSOFT))

        assertEquals(LoadResult.NeedsPermission(CalendarSource.MICROSOFT), AssistantRepository.combine(listOf(failed, permission), window))
        assertEquals(LoadResult.Offline, AssistantRepository.combine(listOf(failed, offline), window))
        assertEquals(LoadResult.Failed("x"), AssistantRepository.combine(listOf(failed), window))
        assertEquals(LoadResult.NotConnected, AssistantRepository.combine(emptyList(), window))
    }
}
