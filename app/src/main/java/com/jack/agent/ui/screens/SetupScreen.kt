package com.jack.agent.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jack.agent.accessibility.IntentLauncher
import com.jack.agent.ui.JackViewModel
import com.jack.agent.ui.theme.JackBackground
import com.jack.agent.ui.theme.JackBorder
import com.jack.agent.ui.theme.JackCyan
import com.jack.agent.ui.theme.JackSuccess
import com.jack.agent.ui.theme.JackSurface
import com.jack.agent.ui.theme.JackTextMuted
import com.jack.agent.ui.theme.JackTextPrimary

@Composable
fun SetupScreen(viewModel: JackViewModel) {
    val context = LocalContext.current
    val connected by viewModel.accessibilityConnected.collectAsState()
    val savedUrl by viewModel.backendUrl.collectAsState()
    val backendStatus by viewModel.backendStatus.collectAsState()
    var urlDraft by remember(savedUrl) { mutableStateOf(savedUrl) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JackBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Device Setup",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = JackTextPrimary
        )
        Text(
            text = "Guided setup for Samsung One UI (Android 15 & 16).",
            style = MaterialTheme.typography.bodySmall,
            color = JackTextMuted
        )

        SetupCard(
            title = "1. Accessibility Service",
            description = if (connected) "Connected. JACK can read non-protected screen nodes."
            else "Open Settings -> Accessibility -> Installed apps -> JACK Phone Control Engine -> Turn On.",
            accentColor = if (connected) JackSuccess else JackCyan
        ) {
            Button(
                onClick = { IntentLauncher.openAccessibilitySettings(context) },
                colors = ButtonDefaults.buttonColors(containerColor = JackCyan, contentColor = Color(0xFF061318))
            ) {
                Text("Open Accessibility Settings")
            }
        }

        SetupCard(
            title = "2. Microphone & Notifications",
            description = "Needed for tap-to-talk EN/SW voice commands and task status notifications.",
            accentColor = JackCyan
        ) {
            OutlinedButton(onClick = {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
                )
            }) {
                Text("Request Permissions", color = JackCyan)
            }
        }

        SetupCard(
            title = "3. Samsung Battery Optimization",
            description = "On Samsung devices, set JACK to Unrestricted battery so One UI does not kill active tasks mid-run.",
            accentColor = JackCyan
        ) {
            OutlinedButton(onClick = { IntentLauncher.openBatteryOptimizationSettings(context) }) {
                Text("Open Battery Settings", color = JackCyan)
            }
        }

        SetupCard(
            title = "4. Secure Backend URL (No API Key on Phone)",
            description = "Status: $backendStatus. The Gemini API key stays strictly on your HTTPS backend.",
            accentColor = JackCyan
        ) {
            OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JackCyan,
                    unfocusedBorderColor = JackBorder,
                    focusedTextColor = JackTextPrimary,
                    unfocusedTextColor = JackTextPrimary
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { viewModel.updateBackendUrl(urlDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = JackCyan, contentColor = Color(0xFF061318))
                ) {
                    Text("Save URL")
                }
                OutlinedButton(onClick = { viewModel.testBackendConnection() }) {
                    Text("Test Health", color = JackCyan)
                }
            }
        }

        SetupCard(
            title = "Platform Restrictions (Honest Limits)",
            description = "• Protected apps (banking, M-Pesa, wallets, password managers, CAPTCHAs) are blocked.\n• Android forbids hidden always-on background microphone listening.\n• Real device verification on your Samsung phone is still required before trusting multi-step actions.",
            accentColor = JackTextMuted
        ) {}
    }
}

@Composable
private fun SetupCard(
    title: String,
    description: String,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(JackSurface)
            .border(1.dp, JackBorder, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(text = title, color = accentColor, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = description, color = JackTextMuted, style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}
