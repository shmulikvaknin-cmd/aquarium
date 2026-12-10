package com.expensetracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One expense, as stored in the local database.
 *
 * The amount is kept in agorot (1/100 shekel) so sums never suffer from
 * floating-point rounding. The date is an ISO string ("2026-12-01"),
 * which sorts correctly as text.
 */
@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountAgorot: Long,
    val category: String,
    val description: String,
    val date: String,
)
