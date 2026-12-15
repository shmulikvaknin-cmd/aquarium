# ספריות חיצוניות של מעקב ההרגלים

עותקים מקומיים, כדי שהאפליקציה לא תטען קוד מאתרים אחרים. כל האפליקציות ב-GitHub Pages של אותו משתמש חולקות דומיין ואחסון, וקוד חיצוני היה יכול לקרוא את הנתונים של כולן.

| קובץ | מקור | גרסה | רישיון |
|---|---|---|---|
| `chart.umd.js` | חבילת npm `chart.js`, הקובץ `dist/chart.umd.js` | 4.4.4 | MIT |
| `tailwind.css` | נבנה עם חבילת npm `tailwindcss` מהמחלקות ש-`index.html` משתמש בהן | 3.4.19 | MIT |

## בנייה מחדש של `tailwind.css`

צריך לבנות מחדש כשמוסיפים ל-`index.html` מחלקת Tailwind שעוד לא הייתה בשימוש. אחרת היא פשוט לא תעבוד.

```bash
cd habits
printf '@tailwind base;\n@tailwind components;\n@tailwind utilities;\n' > /tmp/tw-in.css
npx tailwindcss@3.4 -i /tmp/tw-in.css -o vendor/tailwind.css --content index.html --minify
```

אחרי כל שינוי בקבצים האלה מעלים את מספר הגרסה ב-`CACHE_NAME` שב-`../sw.js`.
