package com.expensetracker.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import com.expensetracker.app.ui.theme.Accent
import com.expensetracker.app.ui.theme.Accents

/** The icon and colour of an expense category. Categories are free text, so this goes by words in the name. */
data class CategoryStyle(val icon: ImageVector, val accent: Accent)

object CategoryStyles {
    private val rules: List<Pair<List<String>, CategoryStyle>> = listOf(
        listOf("אוכל", "מזון", "סופר", "מסעדה", "קפה", "מכולת", "ארוחה") to CategoryStyle(Icons.Filled.FoodIcon, Accents.food),
        listOf("רכב", "דלק", "תחבורה", "חניה", "מונית", "אוטובוס", "רכבת", "טסט") to CategoryStyle(Icons.Filled.CarIcon, Accents.car),
        listOf("בית", "דירה", "שכירות", "חשמל", "מים", "ארנונה", "גז", "ועד", "משכנתא", "אינטרנט") to CategoryStyle(Icons.Filled.Home, Accents.home),
        listOf("בריאות", "רופא", "תרופ", "קופת חולים", "ביטוח", "שיניים") to CategoryStyle(Icons.Filled.Favorite, Accents.health),
        listOf("בילוי", "בידור", "סרט", "הופעה", "חופש", "טיול", "פנאי", "מנוי") to CategoryStyle(Icons.Filled.Star, Accents.fun_),
        listOf("קניות", "בגדים", "ביגוד", "מתנה", "אלקטרוניקה") to CategoryStyle(Icons.Filled.ShoppingCart, Accents.shopping),
    )

    private val fallback = CategoryStyle(Icons.Filled.WalletIcon, Accents.other)

    fun of(category: String): CategoryStyle {
        val c = category.trim()
        return rules.firstOrNull { (words, _) -> words.any { c.contains(it) } }?.second ?: fallback
    }
}
