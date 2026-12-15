import csv
import json
from datetime import date, datetime
from decimal import Decimal, InvalidOperation
from pathlib import Path


FILE_NAME = Path("expenses.json")
CSV_FILE_NAME = "expenses.csv"


def load_expenses():
    """טוענת את ההוצאות מהקובץ, אם הוא קיים."""
    if not FILE_NAME.exists():
        return []

    try:
        with FILE_NAME.open("r", encoding="utf-8") as file:
            expenses = json.load(file)

        if isinstance(expenses, list):
            return expenses

        print("אזהרה: מבנה קובץ ההוצאות אינו תקין. מתחילים רשימה חדשה.")
        return []

    except (OSError, json.JSONDecodeError):
        print("אזהרה: לא ניתן לקרוא את קובץ ההוצאות. מתחילים רשימה חדשה.")
        return []


def save_expenses(expenses):
    """שומרת את ההוצאות בקובץ."""
    try:
        with FILE_NAME.open("w", encoding="utf-8") as file:
            json.dump(expenses, file, ensure_ascii=False, indent=2)

        return True

    except OSError:
        print("שגיאה: לא ניתן לשמור את קובץ ההוצאות.")
        return False


def format_money(amount):
    """מציגה סכום עם שתי ספרות אחרי הנקודה."""
    return f"{Decimal(str(amount)):.2f} ש״ח"


def get_next_id(expenses):
    """מייצרת מזהה חדש להוצאה."""
    existing_ids = [
        expense.get("id", 0)
        for expense in expenses
        if isinstance(expense.get("id", 0), int)
    ]

    return max(existing_ids, default=0) + 1


def parse_amount(text, show_errors=True):
    """בודקת סכום שהוזן. מחזירה Decimal, או None אם הסכום אינו תקין."""
    try:
        amount = Decimal(text.strip().replace(",", "."))
    except InvalidOperation:
        if show_errors:
            print("הסכום אינו תקין. לדוגמה: 25 או 25.50.")
        return None

    if not amount.is_finite() or amount <= 0:
        if show_errors:
            print("נא להזין סכום חיובי.")
        return None

    if amount != amount.quantize(Decimal("0.01")):
        if show_errors:
            print("נא להזין עד שתי ספרות אחרי הנקודה.")
        return None

    return amount


def add_expense(expenses):
    """מקבלת פרטים על הוצאה חדשה ומוסיפה אותה."""
    print("\n--- הוספת הוצאה ---")

    amount = None
    while amount is None:
        amount = parse_amount(input("סכום בש״ח: "))

    category = input("קטגוריה, למשל אוכל או תחבורה: ").strip()
    while not category:
        print("הקטגוריה לא יכולה להיות ריקה.")
        category = input("קטגוריה: ").strip()

    description = input("תיאור ההוצאה: ").strip()
    while not description:
        print("התיאור לא יכול להיות ריק.")
        description = input("תיאור: ").strip()

    today = date.today().isoformat()
    while True:
        date_text = input(f"תאריך בפורמט YYYY-MM-DD, או Enter לתאריך היום ({today}): ").strip()

        if not date_text:
            date_text = today
            break

        try:
            date.fromisoformat(date_text)
            break
        except ValueError:
            print("התאריך אינו תקין. נסה שוב, או Enter לתאריך היום.")

    expense = {
        "id": get_next_id(expenses),
        "amount": format(amount, ".2f"),
        "category": category,
        "description": description,
        "date": date_text,
    }

    expenses.append(expense)
    save_expenses(expenses)

    print("ההוצאה נשמרה בהצלחה.")


def amount_of(expense):
    """מחזירה את סכום ההוצאה כ-Decimal (0 אם הסכום חסר או פגום)."""
    try:
        return Decimal(str(expense.get("amount", "0")))
    except InvalidOperation:
        return Decimal("0")


def show_expenses(expenses, expenses_to_show=None, sort_by="date", descending=True):
    """מציגה רשימת הוצאות, ממוינת לפי תאריך (ברירת מחדל) או לפי סכום."""
    if expenses_to_show is None:
        expenses_to_show = expenses

    if not expenses_to_show:
        print("\nאין הוצאות להצגה.")
        return

    if sort_by == "amount":
        sort_key = amount_of
    else:
        sort_key = lambda item: item.get("date", "")

    print("\n--- רשימת הוצאות ---")

    for expense in sorted(expenses_to_show, key=sort_key, reverse=descending):
        print(
            f"מספר: {expense.get('id', '?')} | "
            f"תאריך: {expense.get('date', 'לא ידוע')} | "
            f"סכום: {format_money(expense.get('amount', '0'))} | "
            f"קטגוריה: {expense.get('category', 'לא ידועה')} | "
            f"תיאור: {expense.get('description', '')}"
        )


def show_sorted(expenses, expenses_to_show=None):
    """שואלת איך למיין ומציגה את ההוצאות. משמשת גם את הצגת הרשימה וגם את החיפוש."""
    answer = input(
        "מיון: Enter = לפי תאריך, ס = לפי סכום מהגבוה לנמוך, נ = לפי סכום מהנמוך לגבוה: "
    ).strip().casefold()

    if answer in ("ס", "סכום"):
        show_expenses(expenses, expenses_to_show, sort_by="amount", descending=True)
    elif answer in ("נ", "נמוך"):
        show_expenses(expenses, expenses_to_show, sort_by="amount", descending=False)
    else:
        show_expenses(expenses, expenses_to_show)


def category_totals(expenses):
    """מחזירה רשימת (קטגוריה, סכום), ממוינת לפי שם הקטגוריה."""
    totals = {}
    for expense in expenses:
        category = expense.get("category", "ללא קטגוריה")
        totals[category] = totals.get(category, Decimal("0.00")) + amount_of(expense)
    return sorted(totals.items())


def ask_category_order(categories):
    """שואלת איך למיין את הקטגוריות וממיינת את הרשימה במקום."""
    if len(categories) < 2:
        return

    answer = input(
        "מיון הקטגוריות: Enter = לפי שם, ס = לפי סכום מהגבוה לנמוך, "
        "נ = לפי סכום מהנמוך לגבוה: "
    ).strip().casefold()

    if answer in ("ס", "סכום"):
        categories.sort(key=lambda item: item[1], reverse=True)
    elif answer in ("נ", "נמוך"):
        categories.sort(key=lambda item: item[1])


def print_categories(categories):
    print("\nסיכום לפי קטגוריה:")
    for category, amount in categories:
        print(f"{category}: {format_money(amount)}")


def show_summary(expenses):
    """מציגה את סך כל ההוצאות ואת הסכום בכל קטגוריה."""
    if not expenses:
        print("\nעדיין אין הוצאות לסיכום.")
        return

    total = sum((amount_of(expense) for expense in expenses), Decimal("0.00"))
    categories = category_totals(expenses)
    ask_category_order(categories)

    print("\n--- סיכום כללי ---")
    print(f"סך כל ההוצאות: {format_money(total)}")
    print_categories(categories)


def show_monthly_summary(expenses):
    """מציגה סיכום הוצאות עבור חודש מסוים, כולל פירוט לפי קטגוריה."""
    month = input("הזן חודש בפורמט YYYY-MM, למשל 2026-04: ").strip()

    try:
        datetime.strptime(month, "%Y-%m")
    except ValueError:
        print("פורמט החודש אינו תקין.")
        return

    monthly_expenses = [
        expense
        for expense in expenses
        if expense.get("date", "").startswith(month)
    ]

    if not monthly_expenses:
        print(f"לא נמצאו הוצאות לחודש {month}.")
        return

    total = sum((amount_of(expense) for expense in monthly_expenses), Decimal("0.00"))
    categories = category_totals(monthly_expenses)

    # שאלת מיון אחת לפירוט הקטגוריות ולרשימת ההוצאות יחד
    sort_by = "date"
    descending = True
    if len(monthly_expenses) > 1:
        answer = input(
            "מיון: Enter = קטגוריות לפי שם והוצאות לפי תאריך, "
            "ס = לפי סכום מהגבוה לנמוך, נ = לפי סכום מהנמוך לגבוה: "
        ).strip().casefold()

        if answer in ("ס", "סכום"):
            sort_by = "amount"
        elif answer in ("נ", "נמוך"):
            sort_by = "amount"
            descending = False

    if sort_by == "amount":
        categories.sort(key=lambda item: item[1], reverse=descending)

    print(f"\n--- סיכום לחודש {month} ---")
    print(f"מספר ההוצאות: {len(monthly_expenses)}")
    print(f"סך ההוצאות: {format_money(total)}")
    print_categories(categories)

    print(f"\nההוצאות של חודש {month}:")
    show_expenses(expenses, monthly_expenses, sort_by=sort_by, descending=descending)


def search_expenses(expenses):
    """מחפשת הוצאות לפי תיאור או קטגוריה."""
    search_text = input("מה לחפש? ").strip().casefold()

    if not search_text:
        print("יש להזין מילת חיפוש.")
        return

    results = [
        expense
        for expense in expenses
        if search_text in expense.get("description", "").casefold()
        or search_text in expense.get("category", "").casefold()
    ]

    if len(results) > 1:
        print(f"נמצאו {len(results)} הוצאות.")
        show_sorted(expenses, results)
    else:
        show_expenses(expenses, results)


def delete_expense(expenses):
    """מוחקת הוצאה לפי מספר ההוצאה."""
    if not expenses:
        print("\nאין הוצאות למחיקה.")
        return

    show_expenses(expenses)

    try:
        expense_id = int(input("\nהזן את מספר ההוצאה למחיקה: "))
    except ValueError:
        print("יש להזין מספר תקין.")
        return

    for expense in expenses:
        if expense.get("id") == expense_id:
            print(
                f"\nלמחוק את ההוצאה: {expense.get('description', '')} | "
                f"{format_money(expense.get('amount', '0'))} | "
                f"{expense.get('date', 'לא ידוע')}?"
            )
            answer = input("הקלד כ (כן) לאישור, או Enter לביטול: ").strip().casefold()

            if answer not in ("כ", "כן", "y", "yes"):
                print("המחיקה בוטלה.")
                return

            expenses.remove(expense)
            save_expenses(expenses)
            print("ההוצאה נמחקה.")
            return

    print("לא נמצאה הוצאה עם המספר הזה.")


def edit_expense(expenses):
    """עורכת הוצאה קיימת. Enter בשדה משאיר את הערך הנוכחי."""
    if not expenses:
        print("\nאין הוצאות לעריכה.")
        return

    show_expenses(expenses)

    try:
        expense_id = int(input("\nהזן את מספר ההוצאה לעריכה: "))
    except ValueError:
        print("יש להזין מספר תקין.")
        return

    expense = next((item for item in expenses if item.get("id") == expense_id), None)
    if expense is None:
        print("לא נמצאה הוצאה עם המספר הזה.")
        return

    print("\n--- עריכת הוצאה (Enter משאיר את הערך הנוכחי) ---")

    while True:
        current = expense.get("amount", "0")
        raw_amount = input(f"סכום [{current}]: ").strip()
        if not raw_amount:
            break
        amount = parse_amount(raw_amount)
        if amount is not None:
            expense["amount"] = format(amount, ".2f")
            break

    category = input(f"קטגוריה [{expense.get('category', '')}]: ").strip()
    if category:
        expense["category"] = category

    description = input(f"תיאור [{expense.get('description', '')}]: ").strip()
    if description:
        expense["description"] = description

    while True:
        date_text = input(f"תאריך YYYY-MM-DD [{expense.get('date', '')}]: ").strip()
        if not date_text:
            break
        try:
            date.fromisoformat(date_text)
            expense["date"] = date_text
            break
        except ValueError:
            print("התאריך אינו תקין. נסה שוב, או Enter להשאיר את הקיים.")

    save_expenses(expenses)
    print("ההוצאה עודכנה.")


def export_to_csv(expenses):
    """מייצאת את כל ההוצאות לקובץ CSV שאפשר לפתוח באקסל."""
    if not expenses:
        print("\nאין הוצאות לייצוא.")
        return

    file_name = input(f"שם הקובץ, או Enter עבור {CSV_FILE_NAME}: ").strip()
    if not file_name:
        file_name = CSV_FILE_NAME
    if not file_name.lower().endswith(".csv"):
        file_name += ".csv"

    if Path(file_name).exists():
        answer = input(
            f"הקובץ {file_name} כבר קיים. לדרוס אותו? הקלד כ (כן) לאישור, או Enter לביטול: "
        ).strip().casefold()

        if answer not in ("כ", "כן", "y", "yes"):
            print("הייצוא בוטל.")
            return

    fields = ["id", "date", "amount", "category", "description"]
    headers = ["מספר", "תאריך", "סכום", "קטגוריה", "תיאור"]

    try:
        # utf-8-sig כדי שאקסל יציג עברית נכון
        with open(file_name, "w", encoding="utf-8-sig", newline="") as file:
            writer = csv.writer(file)
            writer.writerow(headers)
            for expense in sorted(expenses, key=lambda item: item.get("date", "")):
                writer.writerow([expense.get(field, "") for field in fields])
    except OSError:
        print("שגיאה: לא ניתן לכתוב את קובץ ה-CSV.")
        return

    print(f"{len(expenses)} הוצאות יוצאו לקובץ {file_name}.")


def import_from_csv(expenses):
    """מייבאת הוצאות מקובץ CSV (באותו מבנה של קובץ הייצוא)."""
    file_name = input(f"שם הקובץ לייבוא, או Enter עבור {CSV_FILE_NAME}: ").strip()
    if not file_name:
        file_name = CSV_FILE_NAME

    # מקבלים כותרות בעברית (כמו בייצוא) או באנגלית
    header_names = {
        "תאריך": "date", "date": "date",
        "סכום": "amount", "amount": "amount",
        "קטגוריה": "category", "category": "category",
        "תיאור": "description", "description": "description",
    }

    try:
        with open(file_name, "r", encoding="utf-8-sig", newline="") as file:
            text = file.read()
        # כמו באפליקציית ה-Android: אם בשורה הראשונה אין פסיק אבל יש נקודה-פסיק, זה המפריד
        first_line = text.split("\n", 1)[0]
        delimiter = ";" if "," not in first_line and ";" in first_line else ","
        rows = list(csv.DictReader(text.splitlines(keepends=True), delimiter=delimiter))
    except FileNotFoundError:
        print(f"הקובץ {file_name} לא נמצא.")
        return
    except (OSError, UnicodeDecodeError, csv.Error):
        print("שגיאה: לא ניתן לקרוא את הקובץ. ודא שזה קובץ CSV בקידוד UTF-8.")
        return

    existing = {
        (e.get("date"), e.get("amount"), e.get("category"), e.get("description"))
        for e in expenses
    }
    new_expenses = []
    duplicate_expenses = []
    duplicate_rows = []
    bad_rows = []

    for line_number, row in enumerate(rows, start=2):  # שורה 1 היא הכותרות
        values = {}
        for key, value in row.items():
            field = header_names.get((key or "").strip().casefold())
            if field:
                values[field] = (value or "").strip()

        amount = parse_amount(values.get("amount", ""), show_errors=False)
        category = values.get("category", "")
        description = values.get("description", "")
        date_text = values.get("date", "")

        try:
            date.fromisoformat(date_text)
            valid_date = True
        except ValueError:
            valid_date = False

        if amount is None or not category or not description or not valid_date:
            bad_rows.append(line_number)
            continue

        key = (date_text, format(amount, ".2f"), category, description)
        expense = {
            "amount": key[1],
            "category": category,
            "description": description,
            "date": date_text,
        }

        if key in existing:
            duplicate_expenses.append(expense)
            duplicate_rows.append(line_number)
        else:
            existing.add(key)
            new_expenses.append(expense)

    print(f"\nנמצאו {len(rows)} שורות בקובץ:")
    print(f"  חדשות לייבוא: {len(new_expenses)}")
    if duplicate_rows:
        print(
            f"  כפולות (כבר קיימות): {len(duplicate_rows)} — "
            f"שורות {', '.join(map(str, duplicate_rows))}"
        )
    if bad_rows:
        print(f"  לא תקינות (ידולגו): {len(bad_rows)} — שורות {', '.join(map(str, bad_rows))}")

    to_import = list(new_expenses)

    if duplicate_expenses:
        print(f"\nמה לעשות עם {len(duplicate_expenses)} ההוצאות הכפולות?")
        answer = input(
            "כ = לייבא את כולן, ב = לבחור אחת אחת, Enter = לדלג על כולן: "
        ).strip().casefold()

        if answer in ("כ", "כן", "y", "yes"):
            to_import += duplicate_expenses
        elif answer in ("ב", "בחר", "s", "select"):
            for line_number, expense in zip(duplicate_rows, duplicate_expenses):
                choice = input(
                    f"שורה {line_number}: {expense['date']} | "
                    f"{format_money(expense['amount'])} | {expense['category']} | "
                    f"{expense['description']} — לייבא? כ (כן) / Enter לדלג: "
                ).strip().casefold()

                if choice in ("כ", "כן", "y", "yes"):
                    to_import.append(expense)

    if not to_import:
        print("אין הוצאות לייבוא.")
        return

    answer = input(
        f"לייבא {len(to_import)} הוצאות? הקלד כ (כן) לאישור, או Enter לביטול: "
    ).strip().casefold()
    if answer not in ("כ", "כן", "y", "yes"):
        print("הייבוא בוטל.")
        return

    for expense in to_import:
        expenses.append({"id": get_next_id(expenses), **expense})

    save_expenses(expenses)
    print(f"{len(to_import)} הוצאות יובאו בהצלחה.")


def show_menu():
    """מציגה את התפריט הראשי."""
    print(
        "\n"
        "====== מעקב הוצאות אישי ======\n"
        "(כלי גיבוי. הגרסה הראשית: אפליקציית ה-Android)\n"
        "1. הוספת הוצאה\n"
        "2. הצגת כל ההוצאות\n"
        "3. סיכום כללי ולפי קטגוריה\n"
        "4. סיכום לפי חודש\n"
        "5. חיפוש הוצאה\n"
        "6. מחיקת הוצאה\n"
        "7. עריכת הוצאה\n"
        "8. ייצוא לקובץ CSV\n"
        "9. ייבוא מקובץ CSV\n"
        "0. יציאה\n"
    )


def main():
    expenses = load_expenses()

    while True:
        show_menu()
        choice = input("בחר פעולה: ").strip()

        if choice == "1":
            add_expense(expenses)
        elif choice == "2":
            if expenses:
                show_sorted(expenses)
            else:
                show_expenses(expenses)
        elif choice == "3":
            show_summary(expenses)
        elif choice == "4":
            show_monthly_summary(expenses)
        elif choice == "5":
            search_expenses(expenses)
        elif choice == "6":
            delete_expense(expenses)
        elif choice == "7":
            edit_expense(expenses)
        elif choice == "8":
            export_to_csv(expenses)
        elif choice == "9":
            import_from_csv(expenses)
        elif choice == "0":
            print("הנתונים נשמרו. להתראות!")
            break
        else:
            print("בחירה לא תקינה. נא לבחור מספר מהתפריט.")


if __name__ == "__main__":
    main()
