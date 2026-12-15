# aquarium

כלים אישיים קטנים בעברית. כל כלי עומד בפני עצמו, והנתונים נשמרים רק אצלך (בדפדפן, בטלפון או בקובץ במחשב). שום נתון לא נשמר ב-GitHub.

> ועד הבית **לא** כאן. היא בריפו נפרד, `vaad-habayit`, עם קוד ונתונים משלה.

## מה יש

| כלי | תיקייה | סוג |
|---|---|---|
| אקווריום מנג׳ר | `index.html` | אפליקציית רשת |
| מעקב הרגלים (עם סוכן AI) | `habits/` | אפליקציית רשת |
| מעקב הוצאות | `expenses/` | אפליקציית רשת |
| מעקב הוצאות | `tools/expenses-cli/` | Python לשורת הפקודה |
| עוזר אישי ומעקב הוצאות | `android/` | אפליקציית Android |

## הרצה מקומית

**אפליקציות הרשת:** מתיקיית הריפו:

```bash
python3 -m http.server 8000
```

ופותחים `http://localhost:8000` (אקווריום), `/habits/` או `/expenses/`.

**Python:**

```bash
python3 tools/expenses-cli/expenses.py
```

**Android:**

```bash
cd android
./gradlew testDebugUnitTest   # בדיקות
./gradlew assembleDebug       # APK בתיקייה app/build/outputs/apk/debug/
```

פרטים נוספים ב-[`android/README.md`](android/README.md).

## פריסה

**אפליקציות הרשת:** GitHub Pages מהענף `main`. כל מיזוג ל-`main` מתפרסם אוטומטית.
אחרי שינוי בקבצים של `habits/` או `expenses/` מעלים את מספר הגרסה בשם המטמון ב-`sw.js`, כדי שהטלפון יקבל את העדכון.

**Android:** בונים APK (`assembleDebug` או `assembleRelease`) ומתקינים בטלפון. אסור לשנות את `applicationId`, כי שינוי כזה יוצר אפליקציה חדשה בלי הנתונים הקיימים.

## גיבוי

- אפליקציות הרשת: ייצוא ל-CSV או ל-JSON מתוך האפליקציה. ניקוי נתוני הדפדפן מוחק הכול.
- Python: העתקה של `expenses.json`.
