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
        "רק מחשבונות שחיברת (Google או Microsoft): אירועים מהיומן הראשי, מתחילת היום ועד 7 ימים קדימה. " +
        "לכל אירוע נקראים רק הכותרת, שעת ההתחלה והסיום והמיקום. לא נקראים משתתפים, תיאורים, קבצים מצורפים, מיילים, " +
        "קבצים ב-Drive או ב-OneDrive, הודעות Teams או אנשי קשר.",
    "לאן זה נשלח" to
        "הבקשות נשלחות ישירות מהטלפון לשרתי Google (Google Calendar API) ו-Microsoft (Microsoft Graph), בחיבור מוצפן. " +
        "האירועים נשמרים בזיכרון האפליקציה בלבד בזמן שהיא פתוחה, ולא נשמרים בקובץ. " +
        "אין שרת של האפליקציה, ושום מידע לא נשלח לשירות AI או לגורם אחר.",
    "איך העוזר עונה" to
        "התשובות לשאלות כמו \"מה יש לי היום?\" מחושבות בטלפון עצמו, לפי מילות מפתח. " +
        "אם בעתיד תתווסף אפשרות לשאול מודל AI, היא תהיה כבויה כברירת מחדל, " +
        "ולפני כל שליחה יוצג בדיוק מה יישלח, עם אפשרות לבטל.",
    "התחברות והרשאות" to
        "ההתחברות נעשית במסך של Google או של Microsoft עצמן. האפליקציה לא רואה ולא שומרת את הסיסמה שלך. " +
        "ההרשאות היחידות שמתבקשות הן קריאת אירועי יומן: calendar.events.readonly ב-Google, ו-Calendars.Read ב-Microsoft " +
        "(בשם החשבון שלך בלבד, בלי הרשאות מנהל). " +
        "האפליקציה לא יכולה ליצור, לשנות או למחוק דבר בחשבון שלך.",
    "מה נשמר בטלפון" to
        "שמות החשבונות שחוברו, מוצפנים במפתח של Android Keystore, וההגדרה של מצב ההדגמה. " +
        "אסימוני Google מנוהלים על ידי שירותי Google Play ולא נשמרים בקבצי האפליקציה. " +
        "אסימוני Microsoft נשמרים במטמון של ספריית MSAL של Microsoft, מוצפנים במפתח של Android Keystore. " +
        "הנתונים האלה לא נכללים בגיבוי של Android. " +
        "שום טוקן או תוכן של אירוע לא נכתב ליומני המערכת (לוגים).",
    "ניתוק וביטול גישה" to
        "בהגדרות העוזר, \"ניתוק Google\" מבקש מ-Google לבטל את הגישה של האפליקציה ומוחק מהטלפון את פרטי החשבון. " +
        "אפשר גם לבטל את הגישה בכל זמן בדף ההרשאות של חשבון Google: myaccount.google.com/permissions. " +
        "\"ניתוק Microsoft\" מוחק מהטלפון את החשבון ואת האסימונים. את ההרשאה עצמה מבטלים אצל Microsoft: " +
        "בחשבון אישי ב-account.live.com/consent/Manage, ובחשבון עבודה ב-myapps.microsoft.com.",
    "משימות, תזכורות ורשימות" to
        "נשמרות רק בטלפון, במסד הנתונים של האפליקציה (אותו מסד של ההוצאות, בטבלאות נפרדות). " +
        "הן לא נשלחות לשום שרת או שירות AI. כמו ההוצאות, הן נכללות בגיבוי של Android אם הגיבוי מופעל בטלפון. " +
        "טלפון וכתובת ששומרים בתזכורת משמשים רק לפתיחת החייגן או המפות כשלוחצים עליהם. " +
        "אפשר למחוק את כל המשימות והרשימות בהגדרות העוזר.",
    "פקודות בעברית" to
        "פקודות כמו \"תזכיר לי מחר בתשע...\" מפוענחות בטלפון לפי כללים קבועים, בלי AI. " +
        "לפני ששומרים משהו מוצג מה שהעוזר הבין, ושום דבר לא נשמר בלי \"אישור\". " +
        "כשמשהו לא ברור, העוזר שואל במקום לנחש.",
    "התראות" to
        "התראה מוצגת בזמן התזכורת, עם כותרת המשימה. במסך הנעילה מוצג רק \"תזכורת\". " +
        "האפליקציה מבקשת הרשאת התראות רק כשנשמרת תזכורת ראשונה. היא לא משתמשת במיקום ולא מבקשת הרשאת מיקום.",
    "מעקב ההוצאות" to
        "ההוצאות נשארות במסד הנתונים המקומי בטלפון, כמו קודם. העוזר קורא אותן בטלפון רק כדי לענות על שאלות " +
        "כמו \"כמה הוצאתי השבוע על אוכל?\". הוא לא משנה אותן ולא שולח אותן לשום מקום.",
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
