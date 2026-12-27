package com.jack.agent.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jack.agent.ui.JackViewModel
import com.jack.agent.ui.theme.JackBackground
import com.jack.agent.ui.theme.JackBorder
import com.jack.agent.ui.theme.JackCyan
import com.jack.agent.ui.theme.JackDanger
import com.jack.agent.ui.theme.JackSuccess
import com.jack.agent.ui.theme.JackSurface
import com.jack.agent.ui.theme.JackTextMuted
import com.jack.agent.ui.theme.JackTextPrimary

@Composable
fun HomeScreen(viewModel: JackViewModel, onOpenSetup: () -> Unit) {
    val connected by viewModel.accessibilityConnected.collectAsState()
    val activePackage by viewModel.activePackage.collectAsState()
    val language by viewModel.language.collectAsState()
    val command by viewModel.commandInput.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val banner by viewModel.statusBanner.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val tasks by viewModel.tasks.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JackBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top header & honest phone-engine readiness card
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JACK",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = JackTextPrimary
                    )
                    Text(
                        text = "Android Phone Control Engine",
                        style = MaterialTheme.typography.bodySmall,
                        color = JackTextMuted
                    )
                }
                TextButton(onClick = { viewModel.toggleLanguage() }) {
                    Text(text = language.label, color = JackCyan, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(JackSurface)
                    .border(1.dp, JackBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (connected) JackSuccess else JackDanger,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = if (connected) "Accessibility Active" else "Accessibility Off",
                            color = JackTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (connected && activePackage.isNotBlank()) "Last app: $activePackage"
                            else "Enable in Setup to allow screen actions",
                            style = MaterialTheme.typography.bodySmall,
                            color = JackTextMuted
                        )
                    }
                }
                if (!connected) {
                    TextButton(onClick = onOpenSetup) {
                        Text("Setup", color = JackCyan)
                    }
                }
            }

            if (banner != null || voiceError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(JackSurface)
                        .border(1.dp, JackCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = banner ?: voiceError.orEmpty(),
                        color = JackTextPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearBanner() }) {
                        Text("OK", color = JackCyan)
                    }
                }
            }

            // Most recent task summary
            val latest = tasks.firstOrNull()
            if (latest != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(JackSurface)
                        .border(1.dp, JackBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "${latest.status} • Step ${latest.currentStep}/${latest.maxSteps}",
                        color = JackCyan,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = latest.goal, color = JackTextPrimary, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = latest.summary, color = JackTextMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // One-handed bottom command bar
        Column {
            Text(
                text = "Foreground voice only — tap mic to speak (${language.label}).",
                style = MaterialTheme.typography.labelSmall,
                color = JackTextMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                value = command,
                onValueChange = { viewModel.updateCommand(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Tell JACK what to do on your phone…", color = JackTextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JackCyan,
                    unfocusedBorderColor = JackBorder,
                    focusedTextColor = JackTextPrimary,
                    unfocusedTextColor = JackTextPrimary,
                    focusedContainerColor = JackSurface,
                    unfocusedContainerColor = JackSurface
                ),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.startVoiceInput() },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isListening) JackDanger else JackSurface)
                        .border(1.dp, if (isListening) JackDanger else JackBorder, RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Voice command",
                        tint = if (isListening) Color.White else JackCyan
                    )
                }
                Button(
                    onClick = { viewModel.submitInstruction() },
                    enabled = command.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JackCyan, contentColor = Color(0xFF061318))
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Run Task", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
