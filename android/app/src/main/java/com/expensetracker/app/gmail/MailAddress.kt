package com.expensetracker.app.gmail

/** A strict-enough check for one e-mail address. A message is never sent to an address that fails it. */
object MailAddress {
    private val pattern = Regex("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$")

    fun isValid(address: String): Boolean = address.length <= 254 && pattern.matches(address.trim())
}
