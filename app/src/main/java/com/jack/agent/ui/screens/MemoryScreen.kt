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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.jack.agent.ui.theme.JackSurface
import com.jack.agent.ui.theme.JackTextMuted
import com.jack.agent.ui.theme.JackTextPrimary

@Composable
fun MemoryScreen(viewModel: JackViewModel) {
    val memories by viewModel.memories.collectAsState()
    var label by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JackBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Local Memory",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = JackTextPrimary
        )
        Text(
            text = "Passwords, PINs, card numbers, and API keys are rejected automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = JackTextMuted
        )
        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Label (e.g., Preferred browser)", color = JackTextMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JackCyan,
                unfocusedBorderColor = JackBorder,
                focusedTextColor = JackTextPrimary,
                unfocusedTextColor = JackTextPrimary,
                focusedContainerColor = JackSurface,
                unfocusedContainerColor = JackSurface
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Preference or fact to remember…", color = JackTextMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JackCyan,
                unfocusedBorderColor = JackBorder,
                focusedTextColor = JackTextPrimary,
                unfocusedTextColor = JackTextPrimary,
                focusedContainerColor = JackSurface,
                unfocusedContainerColor = JackSurface
            ),
            shape = RoundedCornerShape(12.dp),
            maxLines = 3
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                viewModel.saveMemory(label, content)
                label = ""
                content = ""
            },
            enabled = content.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = JackCyan, contentColor = Color(0xFF061318)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Save Memory", fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(18.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(memories, key = { it.id }) { mem ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(JackSurface)
                        .border(1.dp, JackBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mem.label, color = JackCyan, style = MaterialTheme.typography.labelMedium)
                        Text(mem.content, color = JackTextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                        Text("Remove", color = JackDanger)
                    }
                }
            }
        }
    }
}
