package com.expensetracker.app.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val SECTIONS = listOf(
    "מה נקרא" to
        "רק אם חיברת חשבון Google: אירועים מהיומן הראשי, מתחילת היום ועד 7 ימים קדימה. " +
        "לכל אירוע נקראים רק הכותרת, שעת ההתחלה והסיום והמיקום. לא נקראים משתתפים, תיאורים, קבצים מצורפים, מיילים, " +
        "קבצים ב-Drive או אנשי קשר.",
    "לאן זה נשלח" to
        "הבקשה נשלחת ישירות מהטלפון לשרתי Google (Google Calendar API), בחיבור מוצפן. " +
        "האירועים נשמרים בזיכרון האפליקציה בלבד בזמן שהיא פתוחה, ולא נשמרים בקובץ. " +
        "אין שרת של האפליקציה, ושום מידע לא נשלח לשירות AI או לגורם אחר.",
    "איך העוזר עונה" to
        "התשובות לשאלות כמו \"מה יש לי היום?\" מחושבות בטלפון עצמו, לפי מילות מפתח. " +
        "אם בעתיד תתווסף אפשרות לשאול מודל AI, היא תהיה כבויה כברירת מחדל, " +
        "ולפני כל שליחה יוצג בדיוק מה יישלח, עם אפשרות לבטל.",
    "התחברות והרשאות" to
        "ההתחברות נעשית במסך של Google עצמה. האפליקציה לא רואה ולא שומרת את הסיסמה שלך. " +
        "ההרשאה היחידה שמתבקשת היא קריאת אירועי יומן (calendar.events.readonly). " +
        "האפליקציה לא יכולה ליצור, לשנות או למחוק דבר בחשבון שלך.",
    "מה נשמר בטלפון" to
        "שם חשבון Google שחובר, מוצפן במפתח של Android Keystore, וההגדרה של מצב ההדגמה. " +
        "אסימוני הגישה מנוהלים על ידי שירותי Google Play ולא נשמרים בקבצי האפליקציה. " +
        "שום טוקן או תוכן של אירוע לא נכתב ליומני המערכת (לוגים).",
    "ניתוק וביטול גישה" to
        "בהגדרות העוזר, \"ניתוק Google\" מבקש מ-Google לבטל את הגישה של האפליקציה ומוחק מהטלפון את פרטי החשבון. " +
        "אפשר גם לבטל את הגישה בכל זמן בדף ההרשאות של חשבון Google: myaccount.google.com/permissions.",
    "מעקב ההוצאות" to
        "ההוצאות נשארות במסד הנתונים המקומי בטלפון, כמו קודם. העוזר לא קורא אותן ולא שולח אותן.",
)

@Composable
fun PrivacyScreen() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SECTIONS.forEach { (title, body) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
