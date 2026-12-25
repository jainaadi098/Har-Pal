package com.jainaadi098.harpal.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.SoftTeal
import java.util.Locale

/**
 * Reusable SpeechRecognizer microphone button for voice-to-text dictation inside
 * task inputs, note editors, and command boxes. Fails gracefully if RECORD_AUDIO
 * is denied or SpeechRecognizer is unavailable.
 */
@Composable
fun MicDictationButton(
    onResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    languageTag: String = "en-IN",
) {
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!text.isNullOrEmpty()) {
                    onResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        onDispose {
            runCatching {
                recognizer?.stopListening()
                recognizer?.destroy()
            }
        }
    }

    IconButton(
        modifier = modifier,
        onClick = {
            if (recognizer == null) {
                Toast.makeText(context, "Speech recognition unavailable", Toast.LENGTH_SHORT).show()
                return@IconButton
            }
            val hasAudio = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasAudio) {
                Toast.makeText(context, "Allow Microphone permission for dictation", Toast.LENGTH_SHORT).show()
                return@IconButton
            }

            if (isListening) {
                runCatching { recognizer.stopListening() }
                isListening = false
            } else {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag.ifBlank { Locale.getDefault().toLanguageTag() })
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                runCatching {
                    recognizer.startListening(intent)
                    isListening = true
                }.onFailure {
                    isListening = false
                }
            }
        },
    ) {
        Icon(
            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = if (isListening) "Stop dictation" else "Voice dictation",
            tint = if (isListening) CallRed else SoftTeal,
            modifier = Modifier.size(20.dp),
        )
    }
}
