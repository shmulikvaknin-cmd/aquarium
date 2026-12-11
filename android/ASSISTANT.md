# עוזר אישי: יומן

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
| חיבור Microsoft Outlook Calendar (שלב 2) | הקוד ממומש עם MSAL ונבנה בהצלחה. **החיבור עצמו לא נבדק מול Microsoft**, כי הוא דורש רישום אפליקציה ב-Microsoft Entra וטלפון אמיתי. בלי הרישום, הכפתור מושבת ומוצג "לא מוגדר בגרסה זו" |
| שני היומנים יחד | האירועים מתמזגים. אם יומן אחד נכשל, השני עדיין מוצג, עם הודעה על היומן שלא נקרא |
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
│   ├── MicrosoftAuthService.kt   MSAL: התחברות, אסימון שקט, התנתקות
│   └── SecureStore.kt            אחסון מוצפן ב-Android Keystore (AES-GCM)
├── api/                          חיבורי API
│   ├── HttpGet.kt                בקשת GET משותפת (בלי הפניות, כדי שהטוקן לא יישלח לכתובת אחרת)
│   ├── GoogleCalendarApi.kt      קריאות GET בלבד ל-Google Calendar API v3
│   ├── GoogleEventParser.kt      קריאת ה-JSON של Google
│   ├── MicrosoftCalendarApi.kt   קריאות GET בלבד ל-Microsoft Graph (/me/calendarView)
│   └── MicrosoftEventParser.kt   קריאת ה-JSON של Microsoft Graph
├── data/
│   ├── AssistantRepository.kt    בוחר מקורות (הדגמה / Google / Microsoft), ממזג ומתרגם שגיאות למצבי מסך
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
| `INTERNET` | לקריאת היומן מ-Google Calendar API ומ-Microsoft Graph | לא, הרשאה רגילה שניתנת בהתקנה |
| `ACCESS_NETWORK_STATE` | כדי להציג "אין חיבור לאינטרנט" במקום שגיאה כללית | לא, הרשאה רגילה |

ב-APK מופיעה גם `com.expensetracker.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. ספריית AndroidX מוסיפה אותה לשימוש פנימי של האפליקציה, והיא לא נותנת גישה לשום נתון.

האפליקציה **לא** מבקשת `READ_CALENDAR` ולא קוראת את היומנים שמסונכרנים בטלפון. ספריית MSAL מוסיפה הרשאת `NFC` (למפתחות אבטחה פיזיים). היא לא נחוצה כאן, ולכן הוסרה במניפסט (`tools:node="remove"`).

MSAL מוסיפה למניפסט גם רשימת `<queries>` של אפליקציות Microsoft (כמו Microsoft Authenticator ו-Company Portal). זו לא הרשאה: היא מאפשרת ל-MSAL לבדוק אם אחת מהן מותקנת, ואם כן, להתחבר דרכה.

**הרשאות OAuth של Google**: רק אחת.

| Scope | למה |
|---|---|
| `https://www.googleapis.com/auth/calendar.events.readonly` | קריאת אירועים. אין יצירה, שינוי או מחיקה |

**הרשאות של Microsoft (Microsoft Graph)**: רק אחת, בשם המשתמש המחובר (delegated).

| הרשאה | למה |
|---|---|
| `Calendars.Read` | קריאת אירועים מהיומן. אין יצירה, שינוי או מחיקה |

MSAL מוסיפה אוטומטית את `openid`, `profile` ו-`offline_access`. אלה ההרשאות הרגילות של כל התחברות: זיהוי החשבון וחידוש הגישה בלי להתחבר שוב. לא מתבקשות הרשאות Application (הרשאות מנהל), Mail, OneDrive, Teams או אנשי קשר. מהבקשה ל-Graph חוזרים רק השדות `id, subject, start, end, location, isAllDay, isCancelled`.

לא מתבקשות הרשאות Gmail, Drive, אנשי קשר או כתיבה ליומן. בבקשה ל-API מתבקשים רק השדות `id, status, summary, location, start, end`, בלי משתתפים, תיאורים או קבצים מצורפים. נקרא רק היומן הראשי (`primary`), מתחילת היום ועד 7 ימים קדימה.

## אבטחה ופרטיות

- **סיסמה:** ההתחברות נעשית במסך של Google עצמה (שירותי Google Play). האפליקציה לא רואה את הסיסמה.
- **אין client secret:** Google מזהה את האפליקציה לפי שם החבילה וטביעת האצבע (SHA-1) של מפתח החתימה. אין בקוד מזהה לקוח, סוד או מפתח API.
- **טוקנים:** אסימון הגישה קצר-מועד ונשמר רק בזיכרון. שירותי Google Play מחדשים אותו, והוא לא נכתב לקובץ. אם Google דוחה אותו (401), הוא נמחק (`clearToken`), ונעשה ניסיון אחד לקבל אסימון חדש.
- **מה נשמר בטלפון:** שמות החשבונות שחוברו, מוצפנים ב-AES-GCM עם מפתח ב-Android Keystore (`SecureStore`), והגדרות פשוטות: "מחובר" ו"מצב הדגמה". אסימוני Microsoft נשמרים במטמון של MSAL, שמצפינה אותם בעצמה עם מפתח ב-Android Keystore. קובץ ההגדרות של MSAL (`msal_config.json`) נכתב ל-`noBackupFilesDir`. כל ה-SharedPreferences מוחרגים מגיבוי Android (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`), כי אי אפשר לשחזר את מפתחות ה-Keystore בטלפון אחר. מעקב ההוצאות לא משתמש ב-SharedPreferences, ומסד הנתונים שלו ממשיך להיכלל בגיבוי כמו קודם.
- **ניתוק Microsoft:** הכפתור מוחק מהטלפון את החשבון ואת האסימונים (`signOut`). ל-Microsoft אין API שמאפשר לאפליקציה לבטל בעצמה את ההסכמה של המשתמש. לכן אחרי הניתוק מוצג איפה מבטלים אותה: בחשבון אישי ב-account.live.com/consent/Manage, ובחשבון עבודה ב-myapps.microsoft.com.
- **ניתוק Google:** כפתור "ניתוק Google" מבקש מ-Google לבטל את הגישה (`revokeAccess`). אם זה לא מצליח, נשלחת בקשה ל-`https://oauth2.googleapis.com/revoke`. אחר כך פרטי החשבון נמחקים מהטלפון. אם Google לא מאשר את הביטול, מוצגת הודעה עם הדרך לבטל ידנית ב-myaccount.google.com/permissions.
- **הטוקן לא יוצא החוצה:** בקשות ה-GET לא עוקבות אחרי הפניות (redirects). גם הדף הבא בתשובה של Graph נטען רק אם הכתובת שלו מתחילה ב-`https://graph.microsoft.com/`.
- **יומנים:** בקוד העוזר אין שום קריאה ל-`Log`. ב-MSAL כבויים גם הרישום ל-logcat וגם רישום מידע אישי (PII). הודעות השגיאה לא כוללות טוקנים או תוכן של אירועים.
- **AI:** אין. התשובות מחושבות בטלפון. אם תתווסף אפשרות כזו בעתיד, היא תהיה כבויה כברירת מחדל. לפני כל שליחה יוצג בדיוק מה יישלח, עם כפתור ביטול. מפתח המודל יהיה בשרת ביניים שלך, אף פעם לא ב-APK.
- **כתיבה לחשבון:** אין. האפליקציה עושה רק בקשות GET ליומן.

## גרסת בדיקה נפרדת (debug)

גרסת ה-debug נבנית עם שם החבילה `com.expensetracker.app.debug` ובשם **"עוזר אישי (בדיקה)"**. היא מותקנת כאפליקציה נפרדת ליד מעקב ההוצאות הקבוע (`com.expensetracker.app`) ולא מחליפה אותו, כך שבדיקות לא נוגעות בהוצאות השמורות. לכן ב-Google וב-Microsoft רושמים את שם החבילה המתאים לכל גרסה.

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
5. **לקוחות OAuth:** ‏**Clients → Create client → Android**. לכל גרסה שם חבילה משלה:

   | גרסה | Package name | SHA-1 |
   |---|---|---|
   | debug (בדיקה) | `com.expensetracker.app.debug` | ה-SHA1 של `debug` מהשלב הקודם |
   | release (קבועה) | `com.expensetracker.app` | ה-SHA1 של `release` |

   יוצרים לקוח נפרד לכל שורה בטבלה. לא יוצרים לקוח מסוג Web ולא מורידים קובץ client secret, כי הם לא נחוצים.
6. בונים ומתקינים. באפליקציה: **עוזר → ⚙ → חיבור Google**. Google יציג בחירת חשבון ומסך הסכמה. במצב Testing יופיע גם מסך "Google hasn't verified this app". זה צפוי באפליקציה פרטית שלא עברה אימות, וממשיכים דרך **Continue**.

**חשוב:** מפתח ה-debug שונה בכל מחשב. אם בונים במחשב אחר, צריך להוסיף את ה-SHA-1 שלו כלקוח Android נוסף. אחרת יופיע "האפליקציה עדיין לא רשומה ב-Google Cloud" (שגיאה `DEVELOPER_ERROR`).

### מגבלות ידועות (Google)

- **חשבון Gmail פרטי:** נתמך במצב Testing, אחרי שהוספת אותו כ-Test user (עד 100 משתמשי בדיקה).
- **חשבון Google Workspace** (עבודה או לימודים): תלוי במנהל הארגון. הוא יכול לחסום אפליקציות צד שלישי או את Calendar API. במקרה כזה Google מחזיר שגיאה, והאפליקציה מציגה הודעה שמזכירה את האפשרות הזו. זה לא נבדק.
- `calendar.events.readonly` מסווג אצל Google כ-scope רגיש. כדי לפרסם את האפליקציה לציבור (Production) צריך לעבור אימות של Google. לשימוש אישי במצב Testing זה לא נדרש.
- צריך שירותי Google Play בטלפון. בטלפונים בלי שירותי Google, החיבור לא יעבוד.
- נקרא רק היומן הראשי. יומנים משותפים או נוספים דורשים scope נוסף (`calendar.calendarlist.readonly`) ויתווספו רק אם תבקש.

## הגדרה ידנית: Microsoft Outlook Calendar (שלב 2)

גם את זה עושים פעם אחת. אין client secret ואין סיסמה. מזהה האפליקציה (client ID) הוא מזהה ציבורי ולא סוד. בכל זאת, הוא נשמר ב-`local.properties`, שלא נכנס ל-git, ולא בקוד.

1. **טביעת החתימה (Signature hash).** Microsoft צריכה את ה-SHA-1 של מפתח החתימה בקידוד Base64. זה ערך באורך 28 תווים, שמסתיים ב-`=`. מריצים את הפקודה במחשב שבו בונים:
   ```bash
   # מפתח debug (הסיסמה android היא ברירת המחדל הציבורית של Android, לא סוד)
   keytool -exportcert -alias androiddebugkey -keystore ~/.android/debug.keystore -storepass android | openssl sha1 -binary | openssl base64
   # מפתח release: keytool יבקש את הסיסמה במסוף. לא כותבים אותה בשום מקום אחר
   keytool -exportcert -alias <השם-מ-keystore.properties> -keystore expense-tracker-release.jks | openssl sha1 -binary | openssl base64
   ```
2. **רישום האפליקציה:** ב-[Microsoft Entra admin center](https://entra.microsoft.com/), ‏**Applications → App registrations → New registration**:
   - Name: למשל "Personal Assistant".
   - Supported account types: **Accounts in any organizational directory and personal Microsoft accounts**. כך אפשר לחבר גם חשבון אישי (Outlook.com) וגם חשבון עבודה או לימודים.
   - משאירים את Redirect URI ריק בשלב הזה.

   כדי לרשום אפליקציה צריך להיכנס לפורטל עם חשבון Microsoft. בחשבון אישי Microsoft יוצרת ספרייה (tenant) אישית. אם הפורטל לא מאפשר את זה בחשבון שלך, אפשר להשתמש בחשבון Microsoft 365 Developer או Azure חינמי.
3. **פלטפורמת Android:** ‏**Authentication → Add a platform → Android**:
   - Package name: `com.expensetracker.app.debug` לגרסת הבדיקה.
   - Signature hash: ה-hash של מפתח ה-debug מהשלב הראשון.

   Entra תיצור Redirect URI בצורה `msauth://com.expensetracker.app.debug/<hash>`. לגרסת release מוסיפים פלטפורמת Android נוספת עם Package name `com.expensetracker.app` וה-hash של מפתח ה-release.
4. **הרשאות:** ‏**API permissions → Add a permission → Microsoft Graph → Delegated permissions** ובוחרים **`Calendars.Read`**.
   - אפשר להשאיר את `User.Read`, שנוסף כברירת מחדל, או להסיר אותו. האפליקציה לא משתמשת בו.
   - לא מוסיפים הרשאות Application ולא לוחצים "Grant admin consent". המשתמש מאשר בעצמו בזמן ההתחברות.
   - לא יוצרים Client secret או Certificate.
5. **מזינים את הערכים ב-`android/local.properties`** (הקובץ לא נשמר ב-git):
   ```properties
   msal.clientId=<Application (client) ID מדף Overview>
   msal.signatureHash.debug=<ה-hash של מפתח ה-debug>
   msal.signatureHash.release=<ה-hash של מפתח ה-release, אם יש>
   ```
   הבנייה בודקת את הפורמט: מזהה הלקוח חייב להיות GUID, וה-hash חייב להיות 28 תווים ב-Base64. ערך לא תקין עוצר את הבנייה עם הודעה ברורה.
6. בונים ומתקינים. באפליקציה: **עוזר → ⚙ → חיבור Microsoft**. נפתח דף ההתחברות של Microsoft, בדפדפן או ב-Microsoft Authenticator אם הוא מותקן. בדף הזה מאשרים את ההרשאה "Read your calendars".

**חשוב:** כמו ב-Google, מפתח ה-debug שונה בכל מחשב. אם בונים במחשב אחר, צריך להוסיף את ה-hash שלו כפלטפורמת Android נוספת ולעדכן את `local.properties` באותו מחשב.

### מגבלות ידועות (Microsoft)

- **חשבון אישי** (Outlook.com, Hotmail, Live): נתמך ב-Microsoft Graph לקריאת יומן. לא נבדק בפועל.
- **חשבון עבודה או לימודים (Microsoft 365):** `Calendars.Read` היא הרשאה שמשתמש יכול בדרך כלל לאשר בעצמו. ארגון יכול לחסום הסכמת משתמשים או לדרוש אישור מנהל. במקרה כזה מוצגת הודעה שמסבירה את זה, והאפליקציה לא מבקשת הרשאות מנהל.
- **Exchange מקומי (on-premises)** בלי Exchange Online לא נגיש דרך Microsoft Graph.
- נקרא רק היומן הראשי (`/me/calendarView`). יומנים משותפים או יומנים של אחרים לא נקראים.
- **בנייה:** MSAL תלויה בספרייה `display-mask` שנמצאת רק במאגר של Microsoft (`pkgs.dev.azure.com`), ולא ב-Maven Central. המאגר מוגדר ב-`settings.gradle.kts` ומוגבל לקבוצה `com.microsoft.device.display` בלבד, כדי ששום ספרייה אחרת לא תורד ממנו.

## בדיקות

```bash
./gradlew testDebugUnitTest
```

- `assistant/agent/EventQueriesTest`: מיון (אירועי כל-היום קודם, הסרת כפילויות), סינון לפי יום (כולל אירועים של כמה ימים ואירוע שנגמר בחצות), הבא בתור, עכשיו וחיפוש.
- `assistant/agent/QuestionParserTest`: זיהוי שאלות בעברית, כולל ניקוד וסימני פיסוק.
- `assistant/agent/AssistantAgentTest`: תשובות ותקציר על נתוני ההדגמה ועל יומן ריק.
- `assistant/api/GoogleEventParserTest`: קריאת JSON של Google, כולל אירועי כל-היום, אירועים מבוטלים ושדות שבורים.
- `assistant/api/MicrosoftEventParserTest`: קריאת JSON של Microsoft Graph, ובדיקה שהדף הבא נטען רק מ-graph.microsoft.com.
- `assistant/data/CombineSourcesTest`: מיזוג Google ו-Microsoft, יומן אחד שנכשל בזמן שהשני עובד, ובחירת המצב כשהכול נכשל.
- `assistant/AssistantFlowTest`: מסך "לא מחובר", מצב הדגמה ושאלה, הגדרות (כפתור נפרד לכל חשבון; Microsoft מוצג "לא מוגדר" כשאין רישום) ופרטיות, ושמסכי ההוצאות עדיין עובדים.

---

# שלב 1 של העוזר היומי: פקודות, משימות, תזכורות ורשימות

כל מה שבשלב הזה נשמר **רק בטלפון**, במסד הנתונים של האפליקציה (Room). שום דבר לא נשלח לשרת או לשירות AI.

## מה נוסף

| תכונה | מצב |
|---|---|
| שדה פקודות בעברית ("תזכיר לי מחר בתשע לשלוח חשבונית", "הוסף חלב לרשימת הקניות", "כמה הוצאתי השבוע על אוכל?") | עובד ונבדק בבדיקות. הזיהוי לפי כללים קבועים, בלי AI |
| שאלת הבהרה כשהפקודה לא ברורה (בוקר או ערב, איזו שעה, איזו רשימה, איזו תקופה) | עובד ונבדק |
| כרטיס "זה מה שהבנתי. לשמור?" לפני כל שמירה, עם אישור / עריכה / ביטול | עובד ונבדק |
| משימות ותזכורות: יצירה, עריכה, השלמה, מחיקה; תאריך ושעה, חשיבות, קטגוריה, הערות, טלפון, כתובת, חזרה (יומית/שבועית/חודשית) | עובד ונבדק |
| "הזכר שוב עד שאסמן בוצע" | עובד ונבדק בלוגיקה |
| התראות Android במועד, עם "בוצע" ו"עוד 10 דקות" | ממומש ונבנה. **לא נבדק בטלפון אמיתי** |
| תזמון מחדש אחרי הפעלה מחדש של הטלפון או שינוי שעון | ממומש. **לא נבדק בטלפון אמיתי** |
| רשימות (קניות, סידורים, עבודה, שיחות ורשימות שלך): הוספה, עריכה, סימון, חיפוש, סינון | עובד ונבדק |
| שאלות על ההוצאות מתוך הנתונים המקומיים | עובד ונבדק |
| מחיקת כל נתוני העוזר (לא נוגע בהוצאות) | עובד ונבדק |
| מצב הדגמה עם משימות ורשימות לדוגמה, בלי התראות אמיתיות | עובד ונבדק |

## מבנה הקוד

```
app/src/main/java/com/expensetracker/app/planner/
├── model/PlannerModels.kt      טבלאות: tasks, personal_lists, list_items
├── data/                       שמירת נתונים (Room, זיכרון למצב הדגמה, נתוני דוגמה, Repository)
├── logic/                      Kotlin טהור: חוקי תזכורות, חיפוש, סיכומי הוצאות, ניסוח
├── command/                    הבנת פקודות בעברית והחלטה: תשובה / אישור / שאלת הבהרה
├── notify/                     התראות, AlarmManager, receivers, הרשאות
└── ui/                         מסכים: פקודות, משימות, עריכת משימה, רשימות
```

מסד הנתונים עלה מגרסה 1 לגרסה 2 עם שדרוג (`DatabaseMigrations.kt`) שרק **מוסיף** טבלאות. טבלת ההוצאות לא משתנה, ויש בדיקה שמוודאת שההוצאות נשמרות בשדרוג.

## הרשאות שנוספו

| הרשאה | למה | מתי |
|---|---|---|
| `POST_NOTIFICATIONS` | להציג תזכורות | מתבקשת רק אחרי שמירת תזכורת ראשונה עם שעה, אחרי הסבר. בלי ההרשאה התזכורות נשמרות ומוצגות באפליקציה |
| `SCHEDULE_EXACT_ALARM` | שהתזכורת תופיע בדיוק בזמן | אם כבויה, התזכורת עלולה להתעכב בכמה דקות; בהגדרות יש כפתור שפותח את ההגדרה |
| `RECEIVE_BOOT_COMPLETED` | לתזמן מחדש תזכורות אחרי הפעלה מחדש | הרשאה רגילה, בלי חלון |

לא נוספו מיקום, אנשי קשר או טלפון. לחיצה על מספר טלפון פותחת את החייגן, ולחיצה על כתובת פותחת מפות, בלי הרשאה.

התראה על מסך נעול מציגה רק "תזכורת", בלי התוכן. תוכן התזכורות לא נכתב ליומני האפליקציה.

## בדיקות שנוספו

- `planner/ReminderRulesTest`: חזרה, "עד שבוצע", דחייה, תזכורת שהוחמצה, השלמה של משימה חוזרת.
- `planner/CommandAgentTest`: פקודות בעברית, תאריכים ושעות, שאלות הבהרה.
- `planner/PlannerSearchTest`: חיפוש וסינון במשימות וברשימות.
- `planner/ExpenseQuestionsTest`: סיכומי הוצאות לפי תקופה וקטגוריה.
- `planner/DatabaseMigrationTest`: שדרוג מסד הנתונים בלי לאבד הוצאות.
- `planner/PlannerRepositoryTest`, `planner/PlannerFlowTest`: שמירה, התראות (מדומות) ומסכים.

---

# שלבים 2–5: תקציר, מצבי יום, חיפוש, תקציב, ממתין לתשובה, Gmail

גם כאן הכול מחושב **בטלפון**. שום דבר לא נשלח לשירות AI. לא נוספו הרשאות Android חדשות.

## מה נוסף

| שלב | תכונה | מצב |
|---|---|---|
| 2 | תקציר בוקר (משימות להיום, באיחור, הבאה בתור, תזכורות קרובות, מספר אירועי יומן) | עובד ונבדק בבדיקות |
| 2 | סקירת ערב (מה הושלם היום, מה פתוח, מה מחר) | עובד ונבדק |
| 2 | התראות תקציר בוקר וערב, כל אחת עם שעה לבחירה, כבויות כברירת מחדל | ממומש ונבדק בבדיקות מדומות. **לא נבדק בטלפון** |
| 2 | מצבי יום: הכול / יום עבודה / סידורים / סגירת יום. מסננים תצוגה בלבד | עובד ונבדק |
| 2 | חיפוש אחד במשימות, ברשימות, בממתין, בהוצאות, ביומן וב-Gmail, עם המקור של כל תוצאה | עובד ונבדק. יומן ו-Gmail רק אם חוברו ונטענו |
| 3 | תקציב חודשי כולל ולפי קטגוריה, עם "קרוב לתקציב" (80%) ו"חריגה" | עובד ונבדק |
| 3 | כרטיס חריגה במסך הראשי ותשובה לשאלה "איך אני עומד בתקציב?" | עובד ונבדק |
| 3 | תזכורת לחשבון קבוע (חודשית, קטגוריה "חשבונות"). בלי תשלומים ובלי בנק | עובד ונבדק |
| 4 | רשימת "ממתין לתשובה": ממי, על מה, מתי לבדוק, דחייה, סימון כהתקבל, הפיכה לתזכורת | עובד ונבדק |
| 4 | פקודה "אני מחכה לתשובה מדני על ההצעה" | עובד ונבדק |
| 5 | הצעות למשימות מתוך Gmail, בזיהוי מקומי של בקשות, תשלומים ותאריכים | עובד ונבדק **במצב הדגמה בלבד**. חיבור Gmail אמיתי לא נבדק |

מסד הנתונים עלה לגרסה 4 עם שדרוגים שרק **מוסיפים** טבלאות: `budgets` (3) ו-`waiting_items` (4).

## מבנה הקוד

```
app/src/main/java/com/expensetracker/app/
├── planner/logic/DailyDigest.kt, DayModes.kt, PersonalSearch.kt   לוגיקה טהורה
├── planner/data/DigestSettings.kt                                  הגדרות התקציר (SharedPreferences)
├── planner/notify/DigestNotifier.kt                                התראות התקציר (AlarmManager לא מדויק)
├── planner/waiting/                                                טבלת ממתין, Repository וחוקים
├── finance/                                                        תקציב: טבלה, חישוב, מסך
└── gmail/                                                          Gmail: API (GET בלבד), פענוח, זיהוי, מסך
```

## Gmail: איך זה עובד

- החיבור נפרד מהיומן, בכפתור "חיבור Gmail" בהגדרות או במסך ההצעות.
- הרשאה אחת: `https://www.googleapis.com/auth/gmail.readonly`. אין שליחה, מחיקה, תיוג או שינוי.
- הסריקה רצה רק כשלוחצים "סריקת ההודעות": עד 25 הודעות מ-7 הימים האחרונים בתיבת הדואר הנכנס, בלי קידומי מכירות ורשתות חברתיות.
- נקראים רק שולח, נושא, תאריך ו-snippet (תקציר קצר ש-Gmail מספק). גוף ההודעה המלא לא נקרא.
- ההודעות נשמרות בזיכרון בלבד ונעלמות כשהאפליקציה נסגרת.
- הזיהוי מקומי, לפי מילות מפתח (בקשה, תשלום, מועד, אישור) ותבניות תאריך. הוא פחות חכם מ-AI ועלול לפספס או להציע הצעות לא רלוונטיות.
- משימה נוצרת רק אחרי שלוחצים "יצירת משימה", בודקים את הטיוטה ושומרים.

### הגדרה ידנית: Gmail

באותו פרויקט Google Cloud של היומן:

1. מפעילים את **Gmail API**: `console.cloud.google.com/apis/library/gmail.googleapis.com` ← **Enable**.
2. ב-**Data Access** (`console.cloud.google.com/auth/scopes`) ← **Add or remove scopes** ← מוסיפים ידנית `https://www.googleapis.com/auth/gmail.readonly` ← **Update** ← **Save**.
3. לא צריך לקוח OAuth חדש. הלקוח מסוג Android הקיים (שם החבילה וה-SHA-1) מכסה גם את Gmail.

### מגבלות ידועות (Gmail)

- `gmail.readonly` היא הרשאה "מוגבלת" אצל Google. במצב **Testing** היא עובדת למשתמשי הבדיקה, עם מסך "Google hasn't verified this app". פרסום לציבור ידרוש בדיקת אבטחה של Google.
- במצב Testing ייתכן ש-Google תבקש להתחבר מחדש מדי כמה ימים.
- בחשבון Google Workspace, מנהל הארגון יכול לחסום את הגישה.

## בדיקות שנוספו

- `planner/DailyDigestTest`: תקציר בוקר וערב, שעת ההתראה הבאה, מצבי יום, חיפוש עם מקור.
- `planner/BudgetCheckTest`: רמות תקציב, חריגות, חשבונות קבועים.
- `planner/WaitingTest`: מיון, מועד בדיקה, הפיכה לתזכורת.
- `gmail/MailSuggestionsTest`: זיהוי בקשות ותאריכים, סינון no-reply ופרסומות, פענוח תשובת ה-API.
- `planner/DatabaseMigrationTest`: שדרוג עד גרסה 4 בלי לאבד הוצאות.
- `planner/PlannerFlowTest`: מצבי יום, חיפוש, התראת בוקר, תקציב, ממתין והצעות Gmail במצב הדגמה.

---

# עיצוב מחדש

שינוי בתצוגה בלבד. הלוגיקה, מסד הנתונים, ההרשאות והחיבורים לא השתנו, ולא הוסר אף מסך.

- **צבעים:** כחול לילה כבסיס, מנטה לנגיעות רגועות, אלמוג רק למה שדורש תשומת לב (אישור פעולה, חריגה מתקציב). ערכה בהירה וכהה.
- **ערכת נושא:** בהגדרות אפשר לבחור "לפי הטלפון", "בהיר" או "כהה". הבחירה נשמרת בטלפון (`ui_settings`).
- **ניווט תחתון:** בית · עוזר · הוצאות · הגדרות.
  - **בית** (חדש): ברכה ותאריך, תקציר היום, פעולות מהירות (משימה חדשה, הוצאה חדשה, שאל את העוזר), "הבא בתור" עם האירוע הקרוב ביומן, תזכורות קרובות, חריגות תקציב, הוצאות השבוע והחודש, ופריטים שממתינים לבדיקה.
  - **עוזר:** כמו קודם, עם שדה פקודה בולט בתחתית והצעות לפקודות.
  - **הוצאות:** שלושת המסכים הקיימים (סקירה, רשימה, סיכומים) עוברים ביניהם בכפתור מפוצל למעלה.
  - **הגדרות** (חדש): ערכת נושא, חשבונות ותזכורות, פרטיות, תקציב, ייצוא וייבוא CSV. כל שורה פותחת מסך שכבר קיים.
- **אנימציות קצרות:** סימון משימה כבוצעה, כניסה ויציאה של הוצאות ומשימות ברשימה, וכניסה עדינה של כרטיסי מסך הבית.

קבצים: `ui/theme/Theme.kt`, `ui/screens/DashboardScreen.kt`, `ui/screens/SettingsScreen.kt`, `ui/components/AppIcons.kt`, `ui/ExpenseTrackerApp.kt`, `planner/ui/CommandArea.kt`, `planner/ui/TaskViews.kt`, `assistant/ui/AssistantScreen.kt`, `ui/screens/ExpensesScreen.kt`.
