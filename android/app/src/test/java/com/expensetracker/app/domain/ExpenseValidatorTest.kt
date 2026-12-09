package com.expensetracker.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseValidatorTest {

    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun validInputBecomesTrimmedExpense() {
        val result = ExpenseValidator.validate(ExpenseInput("25,50", "  אוכל ", " קפה ", date), id = 7)
        assertTrue(result is ValidationResult.Valid)
        val expense = (result as ValidationResult.Valid).expense
        assertEquals(7L, expense.id)
        assertEquals(2550L, expense.amountAgorot)
        assertEquals("אוכל", expense.category)
        assertEquals("קפה", expense.description)
        assertEquals("2026-12-01", expense.date)
    }

    @Test
    fun emptyFieldsAreAllReported() {
        val result = ExpenseValidator.validate(ExpenseInput("", "  ", "", null))
        val errors = (result as ValidationResult.Invalid).errors
        assertNotNull(errors.amount)
        assertNotNull(errors.category)
        assertNotNull(errors.description)
        assertNotNull(errors.date)
    }

    @Test
    fun amountMustBePositive() {
        listOf("0", "-10", "0.00").forEach { text ->
            val result = ExpenseValidator.validate(ExpenseInput(text, "אוכל", "קפה", date))
            assertTrue("$text should be rejected", result is ValidationResult.Invalid)
            assertEquals("הסכום חייב להיות גדול מאפס.", (result as ValidationResult.Invalid).errors.amount)
        }
    }

    @Test
    fun onlyTheBadFieldHasAnError() {
        val result = ExpenseValidator.validate(ExpenseInput("1.234", "אוכל", "קפה", date))
        val errors = (result as ValidationResult.Invalid).errors
        assertEquals("נא להזין עד שתי ספרות אחרי הנקודה.", errors.amount)
        assertNull(errors.category)
        assertNull(errors.description)
        assertNull(errors.date)
    }
}
