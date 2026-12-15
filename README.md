# aquarium

כלים אישיים קטנים בעברית. כל כלי עומד בפני עצמו, והנתונים נשמרים רק אצלך (בדפדפן, בטלפון או בקובץ במחשב). שום נתון לא נשמר ב-GitHub.

> ועד הבית **לא** כאן. היא בריפו נפרד, `vaad-habayit`, עם קוד ונתונים משלה.

## מה יש

| כלי | איפה | סוג | הוראות |
|---|---|---|---|
| אקווריום מנג׳ר: משימות שבועיות, היסטוריה והערות | [`index.html`](index.html) | אפליקציית רשת | |
| מעקב הרגלים, עם סוכן AI (מפתח API משלך, Gemini או Anthropic) | [`habits/`](habits/) | אפליקציית רשת | [`vendor/README.md`](habits/vendor/README.md) (ספריות) |
| מעקב הוצאות (גיבוי) | [`expenses/`](expenses/) | אפליקציית רשת | [`docs/expenses-web.md`](docs/expenses-web.md) |
| מעקב הוצאות (גיבוי) | [`tools/expenses-cli/`](tools/expenses-cli/) | Python לשורת הפקודה | [`README`](tools/expenses-cli/README.md) |
| עוזר אישי ומעקב הוצאות (**הגרסה הראשית**) | [`android/`](android/) | אפליקציית Android | [`README`](android/README.md) |

יש קישורים בין אפליקציות הרשת בתפריטים שלהן, ואפשר להוסיף כל אחת מהן למסך הבית בטלפון. **מעקב ההוצאות:** הגרסה הראשית היא אפליקציית ה-Android. גרסת הרשת וגרסת ה-Python נשארות לגיבוי. ההוצאות לא מסתנכרנות ביניהן, אבל קובצי ה-CSV של שלושתן באותו מבנה, כך שאפשר להעביר הוצאות בייצוא וייבוא.

## הרצה מקומית

**אפליקציות הרשת:** מתיקיית הריפו:

```bash
python3 -m http.server 8000
```

ופותחים `http://localhost:8000` (אקווריום), `/habits/` או `/expenses/`. נתונים בכתובת מקומית נשמרים בנפרד מהאתר המפורסם.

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

## פריסה

**אפליקציות הרשת:** GitHub Pages מהענף `main`. כל מיזוג ל-`main` מתפרסם אוטומטית.
אחרי שינוי בקבצים של האקווריום, `habits/` או `expenses/` מעלים את מספר הגרסה בשם המטמון ב-`sw.js`, כדי שהטלפון יקבל את העדכון. כל `sw.js` מוחק רק מטמונים שלו, כי כל האפליקציות באותו דומיין חולקות את אותו אחסון.

**בדיקות:** כל PR שנוגע ב-`android/` מריץ את בדיקות היחידה ב-GitHub Actions ([`android-tests.yml`](.github/workflows/android-tests.yml)).

**Android:** בונים APK (`assembleDebug` או `assembleRelease`) ומתקינים בטלפון. אסור לשנות את `applicationId`, כי שינוי כזה יוצר אפליקציה חדשה בלי הנתונים הקיימים.

## גיבוי

- אפליקציות הרשת: ייצוא מתוך האפליקציה. ניקוי נתוני הדפדפן מוחק הכול.
- Python: העתקה של `expenses.json`, או ייצוא ל-CSV.

## מסמכים נוספים

- [`docs/finance-dashboard.md`](docs/finance-dashboard.md): מעקב ההוצאות והדשבורד הפיננסי: הרצה, בדיקות, פריסה ומבנה ה-CSV.
- [`docs/PROJECT_MAP.md`](docs/PROJECT_MAP.md): מיפוי הפרויקט ותוכנית הסדר.
