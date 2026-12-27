package com.jack.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jack.agent.ui.JackNavApp
import com.jack.agent.ui.JackViewModel
import com.jack.agent.ui.theme.JackBackground
import com.jack.agent.ui.theme.JackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JackTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = JackBackground
                ) {
                    val vm: JackViewModel = viewModel()
                    JackNavApp(viewModel = vm)
                }
            }
        }
    }
}
