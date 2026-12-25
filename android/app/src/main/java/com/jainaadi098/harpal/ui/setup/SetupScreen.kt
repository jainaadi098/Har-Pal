package com.jainaadi098.harpal.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.R
import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.remote.ConnectionResult
import com.jainaadi098.harpal.data.remote.GeminiApiService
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

@Composable
fun SetupScreen(
    initialAssistantName: String,
    initialApiKey: String,
    onSaveAssistantName: (String) -> String,
    onCompleteSetup: (apiKey: String, assistantName: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var assistantNameInput by remember {
        mutableStateOf(
            if (initialAssistantName == AppSettings.DEFAULT_ASSISTANT_NAME) "" else initialAssistantName
        )
    }
    var assistantSavedBadge by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ConnectionResult?>(null) }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(MidnightBg, DeepSlateBg, MidnightBg)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Centered neon infinity-clock Har Pal logo
            Image(
                painter = painterResource(id = R.drawable.har_pal_logo),
                contentDescription = "Har Pal",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape),
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Har Pal",
                color = PrimaryText,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Har waqt aapke saath",
                color = WarmGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(30.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = CardSurface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, SubtleBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Custom Assistant Name input (per-user caller name)
                    Text(
                        text = "Assistant Name",
                        color = PrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )

                    OutlinedTextField(
                        value = assistantNameInput,
                        onValueChange = {
                            assistantNameInput = it
                            assistantSavedBadge = false
                        },
                        placeholder = {
                            Text("e.g., Jarvis, Har Pal", color = SecondaryText)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WarmGold,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = CardSurfaceElevated,
                            unfocusedContainerColor = CardSurfaceElevated,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText,
                            cursorColor = WarmGold,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                        onClick = {
                            val saved = onSaveAssistantName(assistantNameInput)
                            assistantNameInput = saved
                            assistantSavedBadge = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (assistantSavedBadge) SoftTeal else SubtleBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CardSurfaceElevated.copy(alpha = 0.8f),
                            contentColor = if (assistantSavedBadge) SoftTeal else PrimaryText,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        if (assistantSavedBadge) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = SoftTeal,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "Save Assistant Name",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }

                    // Gemini API Key field
                    Text(
                        text = "Gemini API Key",
                        color = PrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            testResult = null
                        },
                        placeholder = {
                            Text("AIza...", color = SecondaryText)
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
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SoftTeal,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = CardSurfaceElevated,
                            unfocusedContainerColor = CardSurfaceElevated,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText,
                            cursorColor = SoftTeal,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Test Connection button
                    Button(
                        onClick = {
                            scope.launch {
                                isTesting = true
                                testResult = null
                                testResult = GeminiApiService.testApiKey(apiKey)
                                isTesting = false
                            }
                        },
                        enabled = !isTesting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardSurfaceElevated,
                            contentColor = PrimaryText,
                        ),
                        border = BorderStroke(
                            1.dp,
                            when (testResult) {
                                is ConnectionResult.Success -> SoftTeal
                                is ConnectionResult.Failure -> CallRed
                                null -> SubtleBorder
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        when {
                            isTesting -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = SoftTeal,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing...")
                            }

                            testResult is ConnectionResult.Success -> {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = SoftTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connected", color = SoftTeal, fontWeight = FontWeight.SemiBold)
                            }

                            testResult is ConnectionResult.Failure -> {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = CallRed,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = (testResult as ConnectionResult.Failure).reason,
                                    color = CallRed,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = SoftTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Test Connection", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = {
                    val resolvedName = AppSettings.resolveAssistantName(assistantNameInput)
                    onCompleteSetup(apiKey, resolvedName)
                },
                enabled = apiKey.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardSurfaceElevated,
                    contentColor = PrimaryText,
                    disabledContainerColor = CardSurface.copy(alpha = 0.5f),
                    disabledContentColor = SecondaryText.copy(alpha = 0.5f),
                ),
                border = BorderStroke(
                    1.dp,
                    if (apiKey.isNotBlank()) WarmGold.copy(alpha = 0.7f) else SubtleBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Save & Continue",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Unspecified,
                    )
                }
            }
        }
    }
}
