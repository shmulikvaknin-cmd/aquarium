package com.expensetracker.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.ExpenseApplication
import com.expensetracker.app.data.Expense
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.ExpenseInput
import com.expensetracker.app.domain.ExpenseValidator
import com.expensetracker.app.domain.ValidationErrors
import com.expensetracker.app.domain.ValidationResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A short message for the snackbar. [undo] is set after a delete, to offer "ביטול". */
data class UserMessage(val text: String, val isError: Boolean = false, val undo: Expense? = null)

class ExpenseViewModel(private val repository: ExpenseRepository) : ViewModel() {

    private val messageChannel = Channel<UserMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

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

    private suspend fun send(text: String, isError: Boolean = false) {
        messageChannel.send(UserMessage(text, isError))
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                ExpenseViewModel(app.repository)
            }
        }
    }
}
