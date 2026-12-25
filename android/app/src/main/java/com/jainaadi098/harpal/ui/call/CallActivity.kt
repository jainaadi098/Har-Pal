package com.jainaadi098.harpal.ui.call

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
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
 * the Android lock screen just like a native phone call. Keeps the post-call summary &
 * transcript open briefly after ending so the user can copy or save it.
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
                    if (callState.phase == CallPhase.IDLE) {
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
                    onSelectAudioRoute = { route ->
                        CallForegroundService.setAudioRoute(this, route)
                    },
                    onMarkDone = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_MARK_CURRENT_DONE)
                    },
                    onEndCall = {
                        CallForegroundService.sendAction(this, CallForegroundService.ACTION_END_CALL)
                    },
                    onCopyTranscript = {
                        copyTranscriptToClipboard()
                    },
                    onSaveTranscript = {
                        shareAndSaveTranscript()
                    },
                    onDismissEnded = {
                        CallSessionManager.reset()
                        finish()
                    },
                )
            }
        }
    }

    private fun copyTranscriptToClipboard() {
        val text = CallSessionManager.formatTranscriptForExport()
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Har Pal Transcript", text))
        Toast.makeText(this, "Transcript copied", Toast.LENGTH_SHORT).show()
    }

    private fun shareAndSaveTranscript() {
        val text = CallSessionManager.formatTranscriptForExport()
        // Save a copy inside app files directory
        runCatching {
            val fileName = "harpal_transcript_${System.currentTimeMillis()}.txt"
            openFileOutput(fileName, Context.MODE_PRIVATE).use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Har Pal Call Transcript")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(shareIntent, "Save / Share Transcript"))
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
