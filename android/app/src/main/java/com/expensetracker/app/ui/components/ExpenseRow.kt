package com.expensetracker.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.theme.AmountTextStyle
import com.expensetracker.app.ui.theme.GlassCard
import com.expensetracker.app.ui.theme.IconCircle
import com.expensetracker.app.ui.theme.TagBadge
import com.expensetracker.app.ui.theme.pressable

/**
 * One expense, as a clean card: a coloured icon for its category, the description, a category tag and the date,
 * and the amount at the end of the line. Tapping it opens the edit screen.
 * [card] false draws the same row without its own card, for rows grouped inside one card.
 */
@Composable
fun ExpenseRow(
    expense: Expense,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    card: Boolean = false,
) {
    val style = CategoryStyles.of(expense.category)
    val row: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconCircle(style.icon, style.accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.description,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagBadge(expense.category, style.accent)
                    Text(
                        text = DateFormats.day(expense.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            // RTL: the end of the line is the left side, where amounts line up.
            Text(text = Money.format(expense.amountAgorot), style = AmountTextStyle)
            if (onDeleteClick != null) {
                Column {
                    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "עריכת ${expense.description}", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "מחיקת ${expense.description}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
    if (card) {
        GlassCard(modifier, onClick = onClick, contentPadding = 12.dp) { row() }
    } else {
        Column(
            modifier.fillMaxWidth()
                .pressable(onClick, label = "עריכה")
                .padding(horizontal = 4.dp, vertical = 10.dp),
        ) { row() }
    }
}
