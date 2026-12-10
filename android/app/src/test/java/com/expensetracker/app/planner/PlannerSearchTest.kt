package com.expensetracker.app.planner

import com.expensetracker.app.planner.logic.ItemFilter
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.logic.TaskFilter
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PlannerSearchTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-10T10:00")

    private val tasks = listOf(
        TaskItem(1, "לשלוח חשבונית", dueAt = at("2026-12-10T09:00"), category = "עבודה"),
        TaskItem(2, "להתקשר לאינסטלטור", dueAt = at("2026-12-10T17:00"), notes = "ברז במטבח"),
        TaskItem(3, "לחדש ביטוח", dueAt = at("2026-12-14T10:00"), priority = Priority.HIGH),
        TaskItem(4, "לתקן מדף"),
        TaskItem(5, "לקבוע תור", done = true, completedAt = at("2026-12-09T12:00")),
        TaskItem(6, "לסדר מסמכים", done = true, completedAt = at("2026-12-10T08:00")),
    )

    @Test
    fun openTasksSortedOverdueAndSoonestFirstUndatedLast() {
        val ids = PlannerSearch.filterTasks(tasks, "", TaskFilter.OPEN, now, zone).map { it.id }
        assertEquals(listOf(1L, 2L, 3L, 4L), ids)
    }

    @Test
    fun todayIncludesOverdue() {
        assertEquals(listOf(1L, 2L), PlannerSearch.filterTasks(tasks, "", TaskFilter.TODAY, now, zone).map { it.id })
    }

    @Test
    fun doneMostRecentFirst() {
        assertEquals(listOf(6L, 5L), PlannerSearch.filterTasks(tasks, "", TaskFilter.DONE, now, zone).map { it.id })
    }

    @Test
    fun searchLooksInTitleNotesAndCategory() {
        assertEquals(listOf(2L), PlannerSearch.filterTasks(tasks, "מטבח", TaskFilter.ALL, now, zone).map { it.id })
        assertEquals(listOf(1L), PlannerSearch.filterTasks(tasks, "עבודה", TaskFilter.ALL, now, zone).map { it.id })
        // Every word must match, in any order.
        assertEquals(listOf(1L), PlannerSearch.filterTasks(tasks, "חשבונית לשלוח", TaskFilter.ALL, now, zone).map { it.id })
        assertEquals(emptyList<Long>(), PlannerSearch.filterTasks(tasks, "חשבונית ביטוח", TaskFilter.ALL, now, zone).map { it.id })
    }

    @Test
    fun itemsFilterAndSearch() {
        val items = listOf(
            ListItem(1, 1, "חלב", done = true, createdAt = 1),
            ListItem(2, 1, "לחם", createdAt = 2),
            ListItem(3, 1, "חלב סויה", createdAt = 3),
        )
        assertEquals(listOf(2L, 3L, 1L), PlannerSearch.filterItems(items, "", ItemFilter.ALL).map { it.id })
        assertEquals(listOf(2L, 3L), PlannerSearch.filterItems(items, "", ItemFilter.OPEN).map { it.id })
        assertEquals(listOf(3L, 1L), PlannerSearch.filterItems(items, "חלב", ItemFilter.ALL).map { it.id })
    }

    @Test
    fun listNamesMatchWithOrWithoutHe() {
        val lists = listOf(PersonalList(1, "קניות"), PersonalList(2, "הסידורים"))
        assertEquals(1L, PlannerSearch.findList(lists, "הקניות")?.id)
        assertEquals(1L, PlannerSearch.findList(lists, "רשימת קניות")?.id)
        assertEquals(2L, PlannerSearch.findList(lists, "סידורים")?.id)
        assertNull(PlannerSearch.findList(lists, "עבודה"))
    }
}
