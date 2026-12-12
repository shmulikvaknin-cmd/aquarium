package com.expensetracker.app.ui.screens

import com.expensetracker.app.data.Expense
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.ui.components.CategoryStyles
import com.expensetracker.app.ui.theme.Accents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.expensetracker.app.planner.ui.withoutTagInfo
import java.time.DayOfWeek
import java.time.LocalDate

/** The small display rules behind the new design: greeting, tags, category colours and the month comparison. */
class RedesignLogicTest {
    @Test
    fun greetingFollowsTheDayOfTheWeek() {
        assertEquals("שבת שלום", greeting(DayOfWeek.FRIDAY, 15))
        assertEquals("בוקר טוב", greeting(DayOfWeek.FRIDAY, 9))
        assertEquals("שבת שלום", greeting(DayOfWeek.SATURDAY, 10))
        assertEquals("שבוע טוב", greeting(DayOfWeek.SATURDAY, 20))
        assertEquals("שבוע טוב", greeting(DayOfWeek.SUNDAY, 8))
        assertEquals("צהריים טובים", greeting(DayOfWeek.SUNDAY, 13))
        assertEquals("ערב טוב", greeting(DayOfWeek.TUESDAY, 19))
    }

    @Test
    fun tasksGetColouredTags() {
        // One tag only: "חשוב" wins over the category, never both.
        assertEquals(listOf("חשוב" to Accents.important),
            taskTags(TaskItem(title = "x", priority = Priority.HIGH, category = "אישי")))
        assertEquals(listOf("אישי" to Accents.personal),
            taskTags(TaskItem(title = "x", priority = Priority.HIGH, category = "אישי", done = true)))
        assertEquals(listOf("בית" to Accents.home), taskTags(TaskItem(title = "x", category = "בית")))
        assertEquals(emptyList<Any>(), taskTags(TaskItem(title = "x")))
        // A completed important task is no longer flagged.
        assertEquals(emptyList<Any>(), taskTags(TaskItem(title = "x", priority = Priority.HIGH, done = true)))
    }

    @Test
    fun categoriesGetAnIconAndColourByTheirWords() {
        assertEquals(Accents.food, CategoryStyles.of("אוכל").accent)
        assertEquals(Accents.food, CategoryStyles.of("סופרמרקט").accent)
        assertEquals(Accents.car, CategoryStyles.of("דלק").accent)
        assertEquals(Accents.home, CategoryStyles.of("חשמל").accent)
        assertEquals(Accents.health, CategoryStyles.of("תרופות").accent)
        assertEquals(Accents.other, CategoryStyles.of("שונות").accent)
    }

    @Test
    fun monthIsComparedWithTheSameDaysOfLastMonth() {
        val today = LocalDate.parse("2026-12-10")
        fun e(id: Long, amount: Long, date: String) = Expense(id = id, amountAgorot = amount, category = "אוכל", description = "x", date = date)
        val expenses = listOf(
            e(1, 30_000, "2026-12-02"),
            e(2, 20_000, "2026-11-05"),
            e(3, 99_000, "2026-11-20"), // after the same day last month: not counted
            e(4, 10_000, "2026-12-11"), // tomorrow: not counted
        )
        val c = monthComparison(expenses, today)
        assertEquals(30_000L, c.thisMonth)
        assertEquals(20_000L, c.lastMonthSamePeriod)
        assertEquals(50, c.percent)
        assertNull(monthComparison(listOf(e(1, 100, "2026-12-01")), today).percent)
        assertEquals(3_000L, dailyAverage(30_000, today))
    }

    @Test
    fun detailsLineDoesNotRepeatTheTag() {
        val zone = java.time.ZoneId.of("Asia/Jerusalem")
        val task = TaskItem(title = "x", priority = Priority.HIGH, category = "אישי")
        val format = com.expensetracker.app.planner.logic.PlannerFormat
        // The full details name both; the row's line, with the tag shown on its own, names neither.
        assertTrue(format.details(task, 0L, zone).contains("חשוב"))
        val shown = format.details(task.withoutTagInfo(), 0L, zone)
        assertFalse(shown.contains("חשוב"))
        assertFalse(shown.contains("אישי"))
        // Only the copy for display changes: the task itself keeps its priority and category.
        assertEquals(Priority.HIGH, task.priority)
        assertEquals("אישי", task.category)
    }
}
