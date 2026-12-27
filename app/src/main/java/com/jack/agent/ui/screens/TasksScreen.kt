package com.jack.agent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jack.agent.ui.JackViewModel
import com.jack.agent.ui.theme.JackBackground
import com.jack.agent.ui.theme.JackBorder
import com.jack.agent.ui.theme.JackCyan
import com.jack.agent.ui.theme.JackSurface
import com.jack.agent.ui.theme.JackTextMuted
import com.jack.agent.ui.theme.JackTextPrimary

@Composable
fun TasksScreen(viewModel: JackViewModel) {
    val tasks by viewModel.tasks.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JackBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Execution History",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = JackTextPrimary
        )
        Text(
            text = "Stored locally in Room on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = JackTextMuted
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (tasks.isEmpty()) {
            Text(
                text = "No phone tasks executed yet. Enter an instruction on Home after enabling Accessibility in Setup.",
                color = JackTextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tasks, key = { it.id }) { task ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(JackSurface)
                            .border(1.dp, JackBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "${task.status}  •  Step ${task.currentStep}/${task.maxSteps}",
                            style = MaterialTheme.typography.labelMedium,
                            color = JackCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.goal,
                            color = JackTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.summary,
                            color = JackTextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
