# מעקב הוצאות ודשבורד פיננסי: הרצה, בדיקה ופריסה

המסמך הזה עוסק רק במעקב ההוצאות האישי. אין כאן שום קשר לועד הבית (ריפו נפרד, `vaad-habayit`) או לפרויקטים אחרים: אין קוד משותף, אין נתונים משותפים ואין קבצים משותפים.

## שלוש הגרסאות

| גרסה | איפה | איפה הנתונים | עצמאית? |
|---|---|---|---|
| **Android (ראשית)** | `android/` | מסד נתונים בטלפון (Room) | בקוד כן. היא באותה אפליקציה ובאותו קובץ מסד נתונים עם העוזר האישי, ראו בהמשך |
| רשת (גיבוי) | `expenses/` | `localStorage`, מפתח `expenses-v1` | כן. קובץ אחד, בלי קוד חיצוני |
| Python (גיבוי) | `tools/expenses-cli/` | `expenses.json` בתיקיית ההרצה | כן. ספריות של Python בלבד |

הנתונים לא מסתנכרנים בין הגרסאות. מעבירים אותם בקובצי CSV.

### הקבצים של מעקב ההוצאות ב-Android

| תפקיד | קבצים |
|---|---|
| נתונים ומיגרציות | `data/` (`Expense`, `ExpenseDao`, `ExpenseDatabase`, `DatabaseMigrations`), `app/schemas/` |
| חישובים, ולידציה, CSV | `domain/` (`Money`, `ExpenseValidator`, `ExpenseCsv`, `ExpenseCalculations`) |
| תקציבים | `finance/` (`Budget`, `BudgetCheck`, `BudgetScreen`, `FinanceExport`) |
| מסכים | `ui/screens/` (`ExpensesScreen`, `SummaryScreen`, `EditExpenseScreen`, `DashboardScreen`), `ui/components/` (`CategoryStyle`, `ExpenseRow`, `ImportDialog`) |

**קטגוריות:** טקסט חופשי בכל שלוש הגרסאות. ב-Android, הסמל והצבע נקבעים לפי מילים בשם (`CategoryStyle.kt`). תקציב מושווה לקטגוריה בלי הבדל בין אותיות גדולות לקטנות.

## מבנה ה-CSV (זהה בשלוש הגרסאות)

- קידוד UTF-8 עם BOM, כדי שאקסל יציג עברית.
- עמודות בייצוא: `מספר, תאריך, סכום, קטגוריה, תיאור`.
- בייבוא מתקבלות גם כותרות באנגלית (`date, amount, category, description`), בכל סדר. העמודה `מספר` לא נקראת.
- מפריד: פסיק. אם בשורה הראשונה אין פסיק ויש נקודה-פסיק, המפריד הוא נקודה-פסיק (אקסל בחלק מהשפות שומר כך).
- **קובץ שלא בקידוד UTF-8** (למשל Windows-1255 מאקסל ישן) **נדחה** עם הודעה, ולא מיובא עם עברית משובשת. באקסל שומרים כ-"CSV UTF-8".
- שורות לא תקינות (סכום, תאריך, קטגוריה או תיאור) מדולגות ומוצגות לפי מספר שורה.
- כפולות (אותם תאריך, סכום, קטגוריה ותיאור) מוצגות לפני הייבוא, והמשתמש בוחר אם לייבא אותן.
- הייבוא רק מוסיף. הוא אף פעם לא מוחק ולא משנה הוצאות קיימות.

## הרצה

```bash
# רשת: מתיקיית הריפו, ואז http://localhost:8000/expenses/
python3 -m http.server 8000

# Python
python3 tools/expenses-cli/expenses.py

# Android (צריך Android SDK ו-JDK 17)
cd android && ./gradlew assembleDebug
```

## בדיקות

```bash
# Android: כל בדיקות היחידה
cd android && ./gradlew testDebugUnitTest

# רק הבדיקות של ההוצאות והתקציב
./gradlew testDebugUnitTest --tests 'com.expensetracker.app.domain.*' \
  --tests 'com.expensetracker.app.finance.*' \
  --tests 'com.expensetracker.app.ArchitectureTest' \
  --tests 'com.expensetracker.app.planner.ExpenseQuestionsTest' \
  --tests 'com.expensetracker.app.planner.DatabaseMigrationTest'
```

הבדיקות רצות גם ב-GitHub Actions בכל PR שנוגע ב-`android/`.

לגרסאות הרשת וה-Python אין בדיקות אוטומטיות. בודקים ידנית: ייבוא של קובץ CSV מכל גרסה לשתי האחרות, וייבוא של קובץ עם נקודה-פסיק, קובץ ב-Windows-1255, שורות כפולות ושורות לא תקינות.

## פריסה

- **רשת:** GitHub Pages מ-`main`. אחרי כל שינוי ב-`expenses/` מעלים את המספר ב-`CACHE_NAME` שב-`expenses/sw.js`, אחרת הטלפון ימשיך להציג את הגרסה הישנה.
- **Android:** בונים APK ומתקינים. **אסור לשנות את `applicationId`** (`com.expensetracker.app`), ואסור למחוק את `app/schemas/`. שני השינויים גורמים לאובדן הנתונים בטלפון.
- **Python:** אין פריסה. מעתיקים את `expenses.py`.

## גיבוי לפני כל שינוי

- **הקוד:** ענף הגיבוי `backup/finance-pre-cleanup-2026-12-15` שומר את המצב שלפני הסידור של 15.12.2026.
- **הנתונים:** ייצוא CSV מכל גרסה שבשימוש, לפני כל עדכון. ב-Python גם העתקה של `expenses.json`.

## ההפרדה מהעוזר האישי ב-Android

מעקב ההוצאות והעוזר האישי (`planner/`, `assistant/`, `gmail/`) נמצאים באותה אפליקציה. **בקוד הם מופרדים** (מאז 15.12.2026):

| צד | תיקיות | מה מותר לו |
|---|---|---|
| הוצאות | `data/`, `domain/`, `finance/`, מסכי ההוצאות ב-`ui/` | לא מייבא שום קוד של העוזר |
| עוזר | `planner/`, `assistant/`, `gmail/` | לא מייבא שום קוד של ההוצאות. קורא הוצאות רק דרך `bridge/` |
| גשר | `bridge/FinanceBridge.kt` | טיפוסים פשוטים לקריאה בלבד: `SpendingRecord`, `FinanceSnapshot`, `Shekels`. לא תלוי באף צד |
| מעטפת | `ExpenseApplication`, `MainActivity`, `ui/ExpenseTrackerApp.kt`, `DashboardScreen`, `SettingsScreen`, `ExpenseDatabase` | מחברת בין הצדדים: ניווט, מסך הבית המשותף ומסד הנתונים |
| עיצוב משותף | `ui/theme/`, `AppIcons`, `DateFormats`, `EmptyState` | לא תלוי באף צד |

- **מה העוזר מקבל מההוצאות:** רשימת הוצאות לקריאה בלבד ותשובה מוכנה לשאלה "מה מצב התקציב?". הוא לא יכול לשנות הוצאה או תקציב.
- **תזכורות לחשבונות** הן משימות של העוזר (`planner/logic/BillReminders.kt`). מסך התקציב לא מכיר אותן: המעטפת מציירת אותן בתוך המסך.
- **התקציבים** מנוהלים ב-`ExpenseViewModel` (צד ההוצאות), לא ב-ViewModel של העוזר.
- **הבדיקה `ArchitectureTest`** נכשלת אם קובץ באחד הצדדים מייבא קוד מהצד השני, ואם נוסף קובץ שלא שויך לאף צד.
- **מה לא השתנה:** קובץ מסד הנתונים (`expenses.db`), הטבלאות, גרסת הסכמה (5), `applicationId` והנתונים בטלפון. הטבלאות של שני הצדדים נשארו באותו קובץ.

הפרדה מלאה לשתי אפליקציות (אפשרות ג ב-`docs/PROJECT_MAP.md`) עדיין לא בוצעה. היא דורשת העברת נתונים בטלפון.
