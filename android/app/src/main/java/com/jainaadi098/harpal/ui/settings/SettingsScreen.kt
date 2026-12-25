package com.jainaadi098.harpal.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.data.model.AppLanguage
import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.remote.ConnectionResult
import com.jainaadi098.harpal.data.remote.GeminiApiService
import com.jainaadi098.harpal.ui.components.BottomNavTab
import com.jainaadi098.harpal.ui.components.HarPalBottomBar
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.CardSurface
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.MidnightBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.SubtleBorder
import com.jainaadi098.harpal.ui.theme.WarmGold
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSaveAssistantName: (String) -> String,
    onUpdateApiKey: (String) -> Unit,
    onUpdateBackendUrl: (String) -> Unit,
    onToggleCallAlerts: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateQuietHours: (start: String, end: String) -> Unit,
    onNavigateHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var assistantNameInput by remember(settings.assistantName) {
        mutableStateOf(settings.assistantName)
    }
    var assistantNameSaved by remember { mutableStateOf(false) }

    var apiKeyInput by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var isTestingKey by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ConnectionResult?>(null) }
    var keySaved by remember { mutableStateOf(false) }

    var backendUrlInput by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var backendSaved by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightBg, DeepSlateBg)))
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Header
        Text(
            text = "Settings",
            color = PrimaryText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Card 1: Assistant Name, Gemini API Key & Backend URL
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, SubtleBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = WarmGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "API & Assistant",
                            color = PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // Custom Assistant Name (editable anytime)
                    Text(
                        text = "Assistant Name",
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    OutlinedTextField(
                        value = assistantNameInput,
                        onValueChange = {
                            assistantNameInput = it
                            assistantNameSaved = false
                        },
                        placeholder = { Text("e.g., Jarvis, Har Pal", color = SecondaryText) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = WarmGold,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent = WarmGold),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            val saved = onSaveAssistantName(assistantNameInput)
                            assistantNameInput = saved
                            assistantNameSaved = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (assistantNameSaved) SoftTeal else SubtleBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CardSurfaceElevated,
                            contentColor = if (assistantNameSaved) SoftTeal else PrimaryText,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        if (assistantNameSaved) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = SoftTeal,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (assistantNameSaved) "Saved: $assistantNameInput" else "Save Assistant Name",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

                    // Gemini API Key
                    Text(
                        text = "Gemini API Key",
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            testResult = null
                            keySaved = false
                        },
                        singleLine = true,
                        visualTransformation = if (showKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showKey) "Hide key" else "Show key",
                                    tint = SecondaryText,
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent = SoftTeal),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isTestingKey = true
                                    testResult = null
                                    testResult = GeminiApiService.testApiKey(apiKeyInput)
                                    isTestingKey = false
                                }
                            },
                            enabled = !isTestingKey,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                when (testResult) {
                                    is ConnectionResult.Success -> SoftTeal
                                    is ConnectionResult.Failure -> CallRed
                                    null -> SubtleBorder
                                },
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardSurfaceElevated,
                                contentColor = PrimaryText,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        ) {
                            when {
                                isTestingKey -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = SoftTeal,
                                )

                                testResult is ConnectionResult.Success -> {
                                    Icon(Icons.Rounded.Check, null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Connected", color = SoftTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }

                                testResult is ConnectionResult.Failure -> {
                                    Icon(Icons.Rounded.Close, null, tint = CallRed, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Failed", color = CallRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }

                                else -> {
                                    Icon(Icons.Rounded.Refresh, null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Test Connection", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onUpdateApiKey(apiKeyInput)
                                keySaved = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CardSurfaceElevated,
                                contentColor = if (keySaved) SoftTeal else PrimaryText,
                            ),
                            border = BorderStroke(1.dp, if (keySaved) SoftTeal else SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        ) {
                            Text(
                                text = if (keySaved) "Updated" else "Update Key",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

                    // Backend URL
                    Text(
                        text = "Backend URL",
                        color = SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = backendUrlInput,
                            onValueChange = {
                                backendUrlInput = it
                                backendSaved = false
                            },
                            placeholder = { Text("https://your-backend.com", color = SecondaryText) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors(accent = SoftTeal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                onUpdateBackendUrl(backendUrlInput)
                                backendSaved = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (backendSaved) SoftTeal else SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardSurfaceElevated,
                                contentColor = if (backendSaved) SoftTeal else PrimaryText,
                            ),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Text(if (backendSaved) "Saved" else "Save", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Card 2: Voice & Alert Preferences
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, SubtleBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = WarmGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Voice & Alert Preferences",
                            color = PrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // Call Alerts Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Call Alerts",
                            color = PrimaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.callAlertsEnabled,
                            onCheckedChange = onToggleCallAlerts,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = SoftTeal,
                                uncheckedThumbColor = SecondaryText,
                                uncheckedTrackColor = CardSurfaceElevated,
                            ),
                        )
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

                    // Language selector (Hinglish / Hindi / English)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Language",
                            color = PrimaryText,
                            fontSize = 14.sp,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SoftTeal.copy(alpha = 0.2f) else CardSurfaceElevated,
                                border = BorderStroke(1.dp, if (selected) SoftTeal else SubtleBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectLanguage(lang) },
                            ) {
                                Text(
                                    text = lang.label,
                                    color = if (selected) SoftTeal else SecondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

                    // Quiet Hours Picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val start = parseTimeOrDefault(settings.quietHoursStart, 23, 0)
                                val end = parseTimeOrDefault(settings.quietHoursEnd, 7, 30)
                                TimePickerDialog(
                                    context,
                                    { _, sH, sM ->
                                        val startStr = String.format(Locale.US, "%02d:%02d", sH, sM)
                                        TimePickerDialog(
                                            context,
                                            { _, eH, eM ->
                                                val endStr = String.format(Locale.US, "%02d:%02d", eH, eM)
                                                onUpdateQuietHours(startStr, endStr)
                                            },
                                            end.hour,
                                            end.minute,
                                            false,
                                        ).show()
                                    },
                                    start.hour,
                                    start.minute,
                                    false,
                                ).show()
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Quiet Hours",
                            color = PrimaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${format12Hour(settings.quietHoursStart)} – ${format12Hour(settings.quietHoursEnd)}",
                            color = SecondaryText,
                            fontSize = 13.sp,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        HarPalBottomBar(
            selectedTab = BottomNavTab.SETTINGS,
            onSelectHome = onNavigateHome,
            onSelectSettings = {},
        )
    }
}

@Composable
private fun fieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = SubtleBorder,
    focusedContainerColor = CardSurfaceElevated,
    unfocusedContainerColor = CardSurfaceElevated,
    focusedTextColor = PrimaryText,
    unfocusedTextColor = PrimaryText,
    cursorColor = accent,
)

private fun parseTimeOrDefault(hhmm: String, defaultH: Int, defaultM: Int): LocalTime =
    runCatching { LocalTime.parse(hhmm) }.getOrElse { LocalTime.of(defaultH, defaultM) }

private fun format12Hour(hhmm: String): String =
    runCatching {
        LocalTime.parse(hhmm).format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))
    }.getOrDefault(hhmm)
