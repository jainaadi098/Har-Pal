package com.jainaadi098.harpal

import android.app.Application
import com.jainaadi098.harpal.data.local.ActionLogStore
import com.jainaadi098.harpal.data.local.BlocklistStore
import com.jainaadi098.harpal.data.local.FinanceStore
import com.jainaadi098.harpal.data.local.HealthStore
import com.jainaadi098.harpal.data.local.NotesStore
import com.jainaadi098.harpal.data.local.NotificationInboxStore
import com.jainaadi098.harpal.data.local.PriorityContactsStore
import com.jainaadi098.harpal.data.local.RoutinesStore
import com.jainaadi098.harpal.data.local.TimetableStore
import com.jainaadi098.harpal.data.preferences.SecurePreferences
import com.jainaadi098.harpal.data.repository.TaskRepository

class HarPalApp : Application() {
    lateinit var preferences: SecurePreferences
        private set
    lateinit var taskRepository: TaskRepository
        private set
    lateinit var notesStore: NotesStore
        private set
    lateinit var actionLogStore: ActionLogStore
        private set
    lateinit var notificationInboxStore: NotificationInboxStore
        private set
    lateinit var priorityContactsStore: PriorityContactsStore
        private set
    lateinit var blocklistStore: BlocklistStore
        private set
    lateinit var routinesStore: RoutinesStore
        private set
    lateinit var timetableStore: TimetableStore
        private set
    lateinit var financeStore: FinanceStore
        private set
    lateinit var healthStore: HealthStore
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = SecurePreferences(this)
        taskRepository = TaskRepository(preferences)
        notesStore = NotesStore(this)
        actionLogStore = ActionLogStore(this)
        notificationInboxStore = NotificationInboxStore(this)
        priorityContactsStore = PriorityContactsStore(this)
        blocklistStore = BlocklistStore(this)
        routinesStore = RoutinesStore(this)
        timetableStore = TimetableStore(this)
        financeStore = FinanceStore(this)
        healthStore = HealthStore(this)
    }
}
