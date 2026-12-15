package com.expensetracker.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.ExpenseApplication
import com.expensetracker.app.data.Expense
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.domain.CsvParseResult
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.ExpenseCsv
import com.expensetracker.app.domain.ExpenseInput
import com.expensetracker.app.domain.ExpenseValidator
import com.expensetracker.app.domain.ValidationErrors
import com.expensetracker.app.domain.ImportPlan
import com.expensetracker.app.domain.ValidationResult
import com.expensetracker.app.finance.Budget
import com.expensetracker.app.finance.BudgetRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A short message for the snackbar. [undo] is set after a delete, to offer "ביטול". */
data class UserMessage(val text: String, val isError: Boolean = false, val undo: Expense? = null)

/** A CSV file waiting for the user's confirmation. [selectedDuplicates] holds line numbers to import anyway. */
data class ImportPreview(val plan: ImportPlan, val selectedDuplicates: Set<Int> = emptySet()) {
    val importCount: Int get() = plan.newRows.size + selectedDuplicates.size
}

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val budgetRepository: BudgetRepository? = null,
) : ViewModel() {

    private val messageChannel = Channel<UserMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    /** Monthly budgets the user set (real data, also in demo mode). */
    val budgets: StateFlow<List<Budget>> = (budgetRepository?.budgets ?: kotlinx.coroutines.flow.flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setBudget(category: String, agorot: Long) {
        val repo = budgetRepository ?: return
        viewModelScope.launch {
            runCatching { repo.set(category, agorot) }
                .onSuccess { send("התקציב נשמר.") }
                .onFailure { send("שגיאה: לא ניתן לשמור את התקציב.", isError = true) }
        }
    }

    fun removeBudget(category: String) {
        val repo = budgetRepository ?: return
        viewModelScope.launch { runCatching { repo.remove(category) } }
    }

    /** All expenses, newest first. Null until the first load from the database finishes. */
    val expenses: StateFlow<List<Expense>?> = repository.expenses
        .map { ExpenseCalculations.newestFirst(it) }
        .catch {
            send("שגיאה בטעינת ההוצאות.", isError = true)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    suspend fun loadExpense(id: Long): Expense? = runCatching { repository.getById(id) }.getOrNull()

    /**
     * Validates and saves. Returns the field errors if the input is invalid
     * (nothing is saved), or null if the expense was valid and is being saved.
     */
    fun save(input: ExpenseInput, existingId: Long?): ValidationErrors? {
        val result = ExpenseValidator.validate(input, id = existingId ?: 0)
        if (result is ValidationResult.Invalid) return result.errors

        val expense = (result as ValidationResult.Valid).expense
        viewModelScope.launch {
            runCatching {
                if (existingId == null) repository.add(expense) else repository.update(expense)
            }.onSuccess {
                send(if (existingId == null) "ההוצאה נשמרה." else "ההוצאה עודכנה.")
            }.onFailure {
                send("שגיאה: לא ניתן לשמור את ההוצאה.", isError = true)
            }
        }
        return null
    }

    fun delete(expense: Expense) {
        viewModelScope.launch {
            runCatching { repository.delete(expense) }
                .onSuccess { messageChannel.send(UserMessage("ההוצאה נמחקה.", undo = expense)) }
                .onFailure { send("שגיאה: לא ניתן למחוק את ההוצאה.", isError = true) }
        }
    }

    fun undoDelete(expense: Expense) {
        viewModelScope.launch {
            runCatching { repository.restore(expense) }
                .onSuccess { send("ההוצאה שוחזרה.") }
                .onFailure { send("שגיאה: לא ניתן לשחזר את ההוצאה.", isError = true) }
        }
    }

    private val _importPreview = MutableStateFlow<ImportPreview?>(null)
    val importPreview: StateFlow<ImportPreview?> = _importPreview.asStateFlow()

    /** Writes all expenses as CSV through [write], which saves to the file the user picked. */
    fun exportCsv(write: suspend (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val all = repository.expenses.first()
                write(ExpenseCsv.export(all))
                all.size
            }.onSuccess { count ->
                send("${countText(count)} יוצאו לקובץ.")
            }.onFailure {
                send("שגיאה: לא ניתן לכתוב את הקובץ.", isError = true)
            }
        }
    }

    /** Reads a CSV file through [read] and, if it has expenses, opens the import confirmation. */
    fun startImport(read: suspend () -> String) {
        viewModelScope.launch {
            val text = runCatching { read() }.getOrElse {
                send("שגיאה: לא ניתן לקרוא את הקובץ.", isError = true)
                return@launch
            }
            when (val parsed = ExpenseCsv.parse(text)) {
                CsvParseResult.NotUtf8 ->
                    send("לא ניתן לקרוא את הקובץ. ודא שזה קובץ CSV בקידוד UTF-8.", isError = true)
                CsvParseResult.Empty ->
                    send("הקובץ ריק.", isError = true)
                CsvParseResult.MissingColumns ->
                    send("בקובץ חסרות עמודות. צריך: תאריך, סכום, קטגוריה ותיאור.", isError = true)
                is CsvParseResult.Parsed -> {
                    val plan = ExpenseCsv.plan(parsed, repository.expenses.first())
                    if (plan.newRows.isEmpty() && plan.duplicates.isEmpty()) {
                        send("לא נמצאו בקובץ הוצאות תקינות לייבוא.", isError = true)
                    } else {
                        _importPreview.value = ImportPreview(plan)
                    }
                }
            }
        }
    }

    fun toggleDuplicate(lineNumber: Int) {
        val preview = _importPreview.value ?: return
        val selected = preview.selectedDuplicates
        _importPreview.value = preview.copy(
            selectedDuplicates = if (lineNumber in selected) selected - lineNumber else selected + lineNumber
        )
    }

    fun cancelImport() {
        _importPreview.value = null
    }

    fun confirmImport() {
        val preview = _importPreview.value ?: return
        _importPreview.value = null
        val toImport = preview.plan.newRows.map { it.expense } +
            preview.plan.duplicates.filter { it.lineNumber in preview.selectedDuplicates }.map { it.expense }
        if (toImport.isEmpty()) return
        viewModelScope.launch {
            runCatching { repository.addAll(toImport) }
                .onSuccess { send("${countText(toImport.size)} יובאו בהצלחה.") }
                .onFailure { send("שגיאה: הייבוא נכשל. לא נשמרה אף הוצאה.", isError = true) }
        }
    }

    fun showMessage(text: String) {
        viewModelScope.launch { send(text) }
    }

    private fun countText(n: Int) = if (n == 1) "הוצאה אחת" else "$n הוצאות"

    private suspend fun send(text: String, isError: Boolean = false) {
        messageChannel.send(UserMessage(text, isError))
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                ExpenseViewModel(app.repository, app.budgets)
            }
        }
    }
}
