package com.jainaadi098.harpal.ui.call

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.service.CallForegroundService
import com.jainaadi098.harpal.service.CallSessionManager
import com.jainaadi098.harpal.ui.theme.HarPalTheme

/**
 * Full-screen incoming/active call Activity that turns the screen on and appears over
 * the Android lock screen just like a native phone call.
 */
class CallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        setContent {
            HarPalTheme {
                val callState by CallSessionManager.state.collectAsState()

                LaunchedEffect(callState.phase) {
                    if (callState.phase == CallPhase.ENDED || callState.phase == CallPhase.IDLE) {
                        finish()
                    }
                }

                LiveCallScreen(
                    callState = callState,
                    onAnswer = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_ANSWER)
                    },
                    onDecline = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_DECLINE)
                        finish()
                    },
                    onToggleMute = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_TOGGLE_MUTE)
                    },
                    onToggleSpeaker = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_TOGGLE_SPEAKER)
                    },
                    onMarkDone = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_MARK_CURRENT_DONE)
                    },
                    onEndCall = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_END_CALL)
                        finish()
                    },
                )
            }
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguard.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
