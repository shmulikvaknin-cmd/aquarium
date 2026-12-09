package com.expensetracker.app.domain

import com.expensetracker.app.data.Expense
import java.time.LocalDate

/** What the user typed in the add/edit form. */
data class ExpenseInput(
    val amountText: String,
    val category: String,
    val description: String,
    val date: LocalDate?,
)

/** One error message per field; null means the field is fine. */
data class ValidationErrors(
    val amount: String? = null,
    val category: String? = null,
    val description: String? = null,
    val date: String? = null,
) {
    val hasErrors: Boolean get() = listOf(amount, category, description, date).any { it != null }
}

sealed interface ValidationResult {
    data class Valid(val expense: Expense) : ValidationResult
    data class Invalid(val errors: ValidationErrors) : ValidationResult
}

object ExpenseValidator {

    const val MAX_TEXT_LENGTH = 100

    fun validate(input: ExpenseInput, id: Long = 0): ValidationResult {
        val amountResult = Money.parse(input.amountText)
        val category = input.category.trim()
        val description = input.description.trim()

        val errors = ValidationErrors(
            amount = when (amountResult) {
                is AmountResult.Valid -> null
                AmountResult.Empty -> "נא להזין סכום."
                AmountResult.NotANumber -> "הסכום אינו תקין. לדוגמה: 25 או 25.50."
                AmountResult.NotPositive -> "הסכום חייב להיות גדול מאפס."
                AmountResult.TooManyDecimals -> "נא להזין עד שתי ספרות אחרי הנקודה."
                AmountResult.TooLarge -> "הסכום גדול מדי."
            },
            category = when {
                category.isEmpty() -> "נא להזין קטגוריה."
                category.length > MAX_TEXT_LENGTH -> "הקטגוריה ארוכה מדי."
                else -> null
            },
            description = when {
                description.isEmpty() -> "נא להזין תיאור."
                description.length > MAX_TEXT_LENGTH -> "התיאור ארוך מדי."
                else -> null
            },
            date = if (input.date == null) "נא לבחור תאריך." else null,
        )

        if (errors.hasErrors) return ValidationResult.Invalid(errors)

        return ValidationResult.Valid(
            Expense(
                id = id,
                amountAgorot = (amountResult as AmountResult.Valid).agorot,
                category = category,
                description = description,
                date = input.date.toString(),
            )
        )
    }
}
