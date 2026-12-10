# עוזר אישי: יומן (גרסה ראשונה)

מסך "עוזר" באפליקציית Android המקורית, ליד מעקב ההוצאות. הוא מציג תקציר יומי של אירועי היומן ועונה בעברית על שאלות פשוטות, כמו "מה יש לי היום?" ו"מתי הפגישה הבאה?". הוא בנוי ב-Kotlin ו-Jetpack Compose, בלי WebView.

## מה יש בגרסה הזו

| תכונה | מצב |
|---|---|
| מסך עוזר בעברית, מימין לשמאל | עובד ונבדק (בדיקות UI עם Robolectric) |
| תקציר יומי: אירועי היום, הפגישה הבאה, כמה אירועים מחר | עובד ונבדק |
| שאלות: היום, מחר, מחרתיים, יום בשבוע, השבוע, עכשיו, הפגישה הבאה, חיפוש לפי מילה | עובד ונבדק, הכול מקומי בטלפון |
| מצבים: לא מחובר, נדרש אישור, אין אינטרנט, שגיאה, אין אירועים | ממומש |
| מצב הדגמה עם אירועים לדוגמה | עובד ונבדק |
| חיבור Google Calendar (קריאה בלבד) | הקוד ממומש ונבנה בהצלחה. **החיבור עצמו לא נבדק מול Google**, כי הוא דורש הגדרה בחשבון Google Cloud שלך וטלפון אמיתי |
| חיבור Microsoft Outlook Calendar | **לא ממומש בגרסה זו.** מתוכנן לשלב 2 (פירוט בהמשך). הכפתור מוצג כ"בקרוב" ומושבת |
| שליחה למודל AI | אין. שום מידע לא נשלח לשירות AI |

## מבנה הקוד

כל הקוד החדש נמצא בחבילה נפרדת. הקוד של מעקב ההוצאות לא שוכתב.

```
app/src/main/java/com/expensetracker/app/assistant/
├── model/CalendarEvent.kt        מודל אירוע (קריאה בלבד) ומקור (הדגמה / Google / Microsoft)
├── agent/                        לוגיקת הסוכן, Kotlin טהור בלי Android
│   ├── EventQueries.kt           מיון וסינון: לפי יום, הבא בתור, עכשיו, חיפוש
│   ├── QuestionParser.kt         זיהוי השאלה בעברית לפי מילות מפתח
│   ├── AssistantAgent.kt         תקציר יומי ותשובות
│   └── HebrewFormat.kt           תאריכים, שעות ו"בעוד שעתיים" בעברית
├── auth/                         שירותי OAuth
│   ├── GoogleAuthService.kt      Google Identity Services: הרשאה, ביטול גישה, ניקוי טוקן
│   └── SecureStore.kt            אחסון מוצפן ב-Android Keystore (AES-GCM)
├── api/                          חיבורי API
│   ├── GoogleCalendarApi.kt      קריאות GET בלבד ל-Google Calendar API v3
│   └── GoogleEventParser.kt      קריאת ה-JSON של Google
├── data/
│   ├── AssistantRepository.kt    בוחר מקור (הדגמה / Google) ומתרגם שגיאות למצבי מסך
│   └── DemoEvents.kt             אירועים לדוגמה
├── ui/                           ממשק
│   ├── AssistantViewModel.kt
│   ├── AssistantScreen.kt        תקציר, אירועי היום, שאלות ותשובות
│   ├── AssistantSettingsScreen.kt  חיבור וניתוק לכל חשבון בנפרד, מצב הדגמה
│   └── PrivacyScreen.kt          מה נקרא ולאן זה נשלח
└── AssistantContainer.kt         יוצר את החלקים פעם אחת
```

## הרשאות שהאפליקציה מבקשת

**הרשאות Android** (ב-`AndroidManifest.xml`):

| הרשאה | למה | חלון אישור? |
|---|---|---|
| `INTERNET` | לקריאת היומן מ-Google Calendar API | לא, הרשאה רגילה שניתנת בהתקנה |
| `ACCESS_NETWORK_STATE` | כדי להציג "אין חיבור לאינטרנט" במקום שגיאה כללית | לא, הרשאה רגילה |

ב-APK מופיעה גם `com.expensetracker.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. ספריית AndroidX מוסיפה אותה לשימוש פנימי של האפליקציה, והיא לא נותנת גישה לשום נתון.

האפליקציה **לא** מבקשת `READ_CALENDAR` ולא קוראת את היומנים שמסונכרנים בטלפון.

**הרשאות OAuth של Google**: רק אחת.

| Scope | למה |
|---|---|
| `https://www.googleapis.com/auth/calendar.events.readonly` | קריאת אירועים. אין יצירה, שינוי או מחיקה |

לא מתבקשות הרשאות Gmail, Drive, אנשי קשר או כתיבה ליומן. בבקשה ל-API מתבקשים רק השדות `id, status, summary, location, start, end`, בלי משתתפים, תיאורים או קבצים מצורפים. נקרא רק היומן הראשי (`primary`), מתחילת היום ועד 7 ימים קדימה.

## אבטחה ופרטיות

- **סיסמה:** ההתחברות נעשית במסך של Google עצמה (שירותי Google Play). האפליקציה לא רואה את הסיסמה.
- **אין client secret:** Google מזהה את האפליקציה לפי שם החבילה וטביעת האצבע (SHA-1) של מפתח החתימה. אין בקוד מזהה לקוח, סוד או מפתח API.
- **טוקנים:** אסימון הגישה קצר-מועד ונשמר רק בזיכרון. שירותי Google Play מחדשים אותו, והוא לא נכתב לקובץ. אם Google דוחה אותו (401), הוא נמחק (`clearToken`), ונעשה ניסיון אחד לקבל אסימון חדש.
- **מה נשמר בטלפון:** שם חשבון Google, מוצפן ב-AES-GCM עם מפתח ב-Android Keystore (`SecureStore`), ושתי הגדרות פשוטות: "מחובר" ו"מצב הדגמה". הקובץ המוצפן מוחרג מגיבוי Android (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`), כי אי אפשר לשחזר את מפתח ה-Keystore בטלפון אחר. הגיבוי של ההוצאות לא השתנה.
- **ניתוק:** כפתור "ניתוק Google" מבקש מ-Google לבטל את הגישה (`revokeAccess`). אם זה לא מצליח, נשלחת בקשה ל-`https://oauth2.googleapis.com/revoke`. אחר כך פרטי החשבון נמחקים מהטלפון. אם Google לא מאשר את הביטול, מוצגת הודעה עם הדרך לבטל ידנית ב-myaccount.google.com/permissions.
- **יומנים:** בקוד העוזר אין שום קריאה ל-`Log`. הודעות השגיאה לא כוללות טוקנים או תוכן של אירועים.
- **AI:** אין. התשובות מחושבות בטלפון. אם תתווסף אפשרות כזו בעתיד, היא תהיה כבויה כברירת מחדל. לפני כל שליחה יוצג בדיוק מה יישלח, עם כפתור ביטול. מפתח המודל יהיה בשרת ביניים שלך, אף פעם לא ב-APK.
- **כתיבה לחשבון:** אין. האפליקציה עושה רק בקשות GET ליומן.

## הגדרה ידנית: Google Calendar

צריך לעשות את זה פעם אחת, בחשבון Google שלך. לא צריך להעתיק שום ערך לקוד.

1. **פרויקט:** נכנסים ל-[Google Cloud Console](https://console.cloud.google.com/) ויוצרים פרויקט חדש (למשל "Personal Assistant").
2. **הפעלת ה-API:** ‏**APIs & Services → Library**, מחפשים **Google Calendar API** ולוחצים **Enable**.
3. **מסך ההסכמה (Google Auth Platform):**
   - **Branding:** שם האפליקציה ואימייל לתמיכה.
   - **Audience:** סוג משתמש **External** (לחשבון Gmail פרטי). משאירים את האפליקציה במצב **Testing**, ומוסיפים את כתובת ה-Gmail שלך תחת **Test users**.
   - **Data Access:** מוסיפים רק את ה-scope ‏`.../auth/calendar.events.readonly`.
4. **טביעת האצבע (SHA-1) של מפתח החתימה.** מריצים מתוך התיקייה `android` במחשב שבו בונים:
   ```bash
   ./gradlew signingReport
   ```
   ומעתיקים את ה-`SHA1` של `debug`, ואם יש מפתח קבוע, גם של `release`. אפשר גם להשתמש ב-keytool:
   ```bash
   # מפתח debug (הסיסמה android היא ברירת המחדל הציבורית של Android, לא סוד)
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android
   # מפתח release: keytool יבקש את הסיסמה במסוף. לא כותבים אותה בשום מקום אחר
   keytool -list -v -keystore expense-tracker-release.jks -alias <השם-מ-keystore.properties>
   ```
   טביעת SHA-1 היא לא סוד, אבל אין צורך לשלוח אותה לאף אחד.
5. **לקוחות OAuth:** ‏**Clients → Create client → Android**:
   - Package name: `com.expensetracker.app`
   - SHA-1: מהשלב הקודם.

   יוצרים לקוח נפרד לכל מפתח: אחד ל-debug ואחד ל-release. לא יוצרים לקוח מסוג Web ולא מורידים קובץ client secret, כי הם לא נחוצים.
6. בונים ומתקינים. באפליקציה: **עוזר → ⚙ → חיבור Google**. Google יציג בחירת חשבון ומסך הסכמה. במצב Testing יופיע גם מסך "Google hasn't verified this app". זה צפוי באפליקציה פרטית שלא עברה אימות, וממשיכים דרך **Continue**.

**חשוב:** מפתח ה-debug שונה בכל מחשב. אם בונים במחשב אחר, צריך להוסיף את ה-SHA-1 שלו כלקוח Android נוסף. אחרת יופיע "האפליקציה עדיין לא רשומה ב-Google Cloud" (שגיאה `DEVELOPER_ERROR`).

### מגבלות ידועות (Google)

- **חשבון Gmail פרטי:** נתמך במצב Testing, אחרי שהוספת אותו כ-Test user (עד 100 משתמשי בדיקה).
- **חשבון Google Workspace** (עבודה או לימודים): תלוי במנהל הארגון. הוא יכול לחסום אפליקציות צד שלישי או את Calendar API. במקרה כזה Google מחזיר שגיאה, והאפליקציה מציגה הודעה שמזכירה את האפשרות הזו. זה לא נבדק.
- `calendar.events.readonly` מסווג אצל Google כ-scope רגיש. כדי לפרסם את האפליקציה לציבור (Production) צריך לעבור אימות של Google. לשימוש אישי במצב Testing זה לא נדרש.
- צריך שירותי Google Play בטלפון. בטלפונים בלי שירותי Google, החיבור לא יעבוד.
- נקרא רק היומן הראשי. יומנים משותפים או נוספים דורשים scope נוסף (`calendar.calendarlist.readonly`) ויתווספו רק אם תבקש.

## שלב 2 (מתוכנן, לא ממומש): Microsoft Outlook Calendar

התוכנית, כדי שהחיבור ייבנה בנפרד ובאותם עקרונות:

- **ספרייה:** MSAL for Android, הספרייה הרשמית של Microsoft identity platform. ההרשאה תהיה בשם המשתמש המחובר (delegated), בלי הרשאות מנהל ובלי client secret, כי זו אפליקציית public client.
- **הרשאה:** Microsoft Graph ‏`Calendars.Read` (delegated). הקריאה תהיה רק ל-`GET /me/calendarView`, עם `$select=id,subject,start,end,location,isAllDay,isCancelled`. MSAL יבקש בנוסף `openid`, `profile` ו-`offline_access` כדי לחדש את הגישה.
- **אחסון:** את מטמון הטוקנים של MSAL הספרייה מצפינה בעצמה עם Android Keystore.
- **הרישום שתצטרך לעשות:**
  1. ב-[Microsoft Entra admin center](https://entra.microsoft.com/), ‏**App registrations → New registration**, סוג חשבונות: "Accounts in any organizational directory and personal Microsoft accounts".
  2. **Authentication → Add a platform → Android:** שם חבילה `com.expensetracker.app` ו-Signature hash (SHA-1 בקידוד Base64). Entra ייצור Redirect URI בצורה `msauth://com.expensetracker.app/<hash>`.
  3. **API permissions:** ‏Microsoft Graph → Delegated → `Calendars.Read`. לא מוסיפים Mail, Files, Contacts או הרשאות Application.
  4. מזהה הלקוח (Application/client ID) אינו סוד. הוא יוזן דרך `local.properties`, שלא נשמר ב-git, ולא ייכתב ישירות בקוד.
- **מגבלות שצריך לבדוק:** חשבון Microsoft אישי (outlook.com, hotmail) נתמך ב-Graph. בחשבון עבודה, `Calendars.Read` לא דורש בדרך כלל הסכמת מנהל, אבל ארגון יכול לחסום הסכמת משתמשים. חשבונות Exchange מקומיים (on-premises) בלי Exchange Online לא נגישים דרך Graph.
- **למה לא עכשיו:** כך החיבורים נבנים אחד אחרי השני, כמו שביקשת. בנוסף, MSAL תלוי בספרייה ממאגר Maven של Microsoft (`pkgs.dev.azure.com`), שהגישה אליו חסומה בסביבה שבה נבנתה הגרסה הזו, כך שלא הייתה אפשרות לבנות ולבדוק אותו.

## בדיקות

```bash
./gradlew testDebugUnitTest
```

- `assistant/agent/EventQueriesTest`: מיון (אירועי כל-היום קודם, הסרת כפילויות), סינון לפי יום (כולל אירועים של כמה ימים ואירוע שנגמר בחצות), הבא בתור, עכשיו וחיפוש.
- `assistant/agent/QuestionParserTest`: זיהוי שאלות בעברית, כולל ניקוד וסימני פיסוק.
- `assistant/agent/AssistantAgentTest`: תשובות ותקציר על נתוני ההדגמה ועל יומן ריק.
- `assistant/api/GoogleEventParserTest`: קריאת JSON של Google, כולל אירועי כל-היום, אירועים מבוטלים ושדות שבורים.
- `assistant/AssistantFlowTest`: מסך "לא מחובר", מצב הדגמה ושאלה, הגדרות (כפתור נפרד לכל חשבון) ופרטיות, ושמסכי ההוצאות עדיין עובדים.
