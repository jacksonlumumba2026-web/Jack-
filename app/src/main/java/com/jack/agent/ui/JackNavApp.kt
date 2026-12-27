package com.jack.agent.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jack.agent.ui.screens.HomeScreen
import com.jack.agent.ui.screens.MemoryScreen
import com.jack.agent.ui.screens.SetupScreen
import com.jack.agent.ui.screens.TasksScreen
import com.jack.agent.ui.theme.JackBackground
import com.jack.agent.ui.theme.JackCyan
import com.jack.agent.ui.theme.JackSurface
import com.jack.agent.ui.theme.JackTextMuted

@Composable
fun JackNavApp(viewModel: JackViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = JackBackground,
        bottomBar = {
            NavigationBar(containerColor = JackSurface) {
                val items = listOf(
                    "Home" to Icons.Rounded.Home,
                    "Tasks" to Icons.Rounded.List,
                    "Memory" to Icons.Rounded.Bookmark,
                    "Setup" to Icons.Rounded.Settings
                )
                items.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = JackCyan,
                            selectedTextColor = JackCyan,
                            unselectedIconColor = JackTextMuted,
                            unselectedTextColor = JackTextMuted,
                            indicatorColor = JackCyan.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen(viewModel = viewModel, onOpenSetup = { selectedTab = 3 })
                1 -> TasksScreen(viewModel = viewModel)
                2 -> MemoryScreen(viewModel = viewModel)
                3 -> SetupScreen(viewModel = viewModel)
            }
        }
    }
}
