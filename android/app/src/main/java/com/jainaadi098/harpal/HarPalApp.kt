package com.jainaadi098.harpal

import android.app.Application
import com.jainaadi098.harpal.data.preferences.SecurePreferences
import com.jainaadi098.harpal.data.repository.TaskRepository

class HarPalApp : Application() {
    lateinit var preferences: SecurePreferences
        private set
    lateinit var taskRepository: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = SecurePreferences(this)
        taskRepository = TaskRepository(preferences)
    }
}
