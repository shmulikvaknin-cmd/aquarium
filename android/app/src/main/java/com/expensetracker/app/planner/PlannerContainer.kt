package com.expensetracker.app.planner

import android.content.Context
import androidx.core.content.edit
import com.expensetracker.app.assistant.data.DemoModeSetting
import com.expensetracker.app.planner.data.PlannerDao
import com.expensetracker.app.planner.data.DemoPlannerData
import com.expensetracker.app.planner.data.DigestSettingsStore
import com.expensetracker.app.planner.data.PlannerRepository
import com.expensetracker.app.planner.data.RoomPlannerStore
import com.expensetracker.app.planner.notify.AndroidReminderScheduler
import com.expensetracker.app.planner.waiting.WaitingDao
import com.expensetracker.app.planner.waiting.WaitingRepository
import java.time.ZoneId

/**
 * Creates the tasks-and-lists parts once for the whole app. Their tables are in the app's one database file,
 * but this side gets only its own DAOs and never sees the expenses' tables.
 */
class PlannerContainer(context: Context, plannerDao: PlannerDao, waitingDao: WaitingDao, demoMode: DemoModeSetting) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** "ממתין לתשובה" (stage 4). */
    val waiting = WaitingRepository(
        dao = waitingDao,
        demoMode = demoMode.enabled,
        demoItems = { DemoPlannerData.waiting(System.currentTimeMillis(), ZoneId.systemDefault()) },
    )

    val repository = PlannerRepository(
        realStore = RoomPlannerStore(plannerDao),
        scheduler = AndroidReminderScheduler(context),
        demoMode = demoMode.enabled,
        demoStoreFactory = { DemoPlannerData.create(System.currentTimeMillis(), ZoneId.systemDefault()) },
        defaultListsCreated = { prefs.getBoolean(KEY_DEFAULT_LISTS, false) },
        setDefaultListsCreated = { value -> prefs.edit { putBoolean(KEY_DEFAULT_LISTS, value) } },
        waiting = waiting,
    )

    val digestSettings = DigestSettingsStore(context)

    private companion object {
        const val PREFS = "planner_settings"
        const val KEY_DEFAULT_LISTS = "default_lists_created"
    }
}
