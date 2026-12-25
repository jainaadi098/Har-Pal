package com.jainaadi098.harpal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jainaadi098.harpal.service.CallAlarmScheduler
import com.jainaadi098.harpal.service.CallForegroundService
import com.jainaadi098.harpal.ui.home.HomeScreen
import com.jainaadi098.harpal.ui.settings.SettingsScreen
import com.jainaadi098.harpal.ui.setup.SetupScreen
import com.jainaadi098.harpal.ui.theme.HarPalTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* permissions handled gracefully at call time */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestEssentialPermissions()

        val app = application as HarPalApp
        val prefs = app.preferences
        val repo = app.taskRepository

        setContent {
            HarPalTheme {
                val navController = rememberNavController()
                val settings by prefs.settings.collectAsState()
                val tasks by repo.tasks.collectAsState()
                val isOnline by repo.isOnline.collectAsState()
                val scope = rememberCoroutineScope()

                LaunchedEffect(settings.isSetupComplete) {
                    if (settings.isSetupComplete) {
                        repo.refreshTasks()
                        if (settings.callAlertsEnabled) {
                            CallAlarmScheduler.scheduleUpcomingDeadlines(this@MainActivity, repo.tasks.value)
                        }
                    }
                }

                val startRoute = if (settings.isSetupComplete) ROUTE_HOME else ROUTE_SETUP

                NavHost(
                    navController = navController,
                    startDestination = startRoute,
                ) {
                    composable(ROUTE_SETUP) {
                        SetupScreen(
                            initialAssistantName = settings.assistantName,
                            initialApiKey = settings.geminiApiKey,
                            onSaveAssistantName = { rawName ->
                                val saved = prefs.saveAssistantName(rawName)
                                scope.launch { repo.syncAssistantSettings() }
                                saved
                            },
                            onCompleteSetup = { apiKey, assistantName ->
                                prefs.completeSetup(apiKey, assistantName)
                                scope.launch {
                                    repo.syncAssistantSettings()
                                    repo.refreshTasks()
                                }
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_SETUP) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(ROUTE_HOME) {
                        HomeScreen(
                            tasks = tasks,
                            isOnline = isOnline,
                            onToggleTaskDone = { taskId ->
                                scope.launch { repo.toggleTaskCompleted(taskId) }
                            },
                            onCallClick = {
                                ensureAudioPermissionAndCall(repo.nextPendingDeadline()?.id, repo.nextPendingDeadline()?.title)
                            },
                            onNavigateSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onSaveAssistantName = { rawName ->
                                val saved = prefs.saveAssistantName(rawName)
                                scope.launch { repo.syncAssistantSettings() }
                                saved
                            },
                            onUpdateApiKey = { newKey ->
                                prefs.saveGeminiApiKey(newKey)
                            },
                            onUpdateBackendUrl = { newUrl ->
                                prefs.saveBackendUrl(newUrl)
                                scope.launch { repo.refreshTasks() }
                            },
                            onToggleCallAlerts = { enabled ->
                                prefs.saveCallAlertsEnabled(enabled)
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onSelectLanguage = { language ->
                                prefs.saveLanguage(language)
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onUpdateQuietHours = { start, end ->
                                prefs.saveQuietHours(start, end)
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onNavigateHome = {
                                navController.popBackStack(ROUTE_HOME, inclusive = false)
                            },
                        )
                    }
                }
            }
        }
    }

    private fun ensureAudioPermissionAndCall(taskId: String?, taskTitle: String?) {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
        CallForegroundService.startDirectCall(this, taskId, taskTitle)
    }

    private fun requestEssentialPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    companion object {
        const val ROUTE_SETUP = "setup"
        const val ROUTE_HOME = "home"
        const val ROUTE_SETTINGS = "settings"
    }
}
