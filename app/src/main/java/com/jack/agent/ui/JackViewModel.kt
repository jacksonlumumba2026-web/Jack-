package com.jack.agent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jack.agent.JackApplication
import com.jack.agent.accessibility.JackAccessibilityService
import com.jack.agent.data.local.MemoryEntity
import com.jack.agent.data.local.TaskEntity
import com.jack.agent.model.LanguageMode
import com.jack.agent.network.JackBackendClient
import com.jack.agent.security.SecurityPolicy
import com.jack.agent.service.JackForegroundService
import com.jack.agent.voice.VoiceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JackViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JackApplication
    private val voice = VoiceController(application)
    private val backendClient = JackBackendClient { app.securePrefs.getBackendUrl() }

    val accessibilityConnected: StateFlow<Boolean> = JackAccessibilityService.isConnected
    val activePackage: StateFlow<String> = JackAccessibilityService.activePackage
    val isListening: StateFlow<Boolean> = voice.isListening
    val voiceError: StateFlow<String?> = voice.lastError

    val tasks: StateFlow<List<TaskEntity>> = app.database.taskDao()
        .observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = app.database.memoryDao()
        .observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _language = MutableStateFlow(
        if (app.securePrefs.getLanguageCode() == "sw") LanguageMode.KISWAHILI else LanguageMode.ENGLISH
    )
    val language: StateFlow<LanguageMode> = _language.asStateFlow()

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _backendStatus = MutableStateFlow("Not checked")
    val backendStatus: StateFlow<String> = _backendStatus.asStateFlow()

    private val _backendUrl = MutableStateFlow(app.securePrefs.getBackendUrl())
    val backendUrl: StateFlow<String> = _backendUrl.asStateFlow()

    fun updateCommand(value: String) {
        _commandInput.value = value
    }

    fun toggleLanguage() {
        val next = if (_language.value == LanguageMode.ENGLISH) LanguageMode.KISWAHILI else LanguageMode.ENGLISH
        _language.value = next
        app.securePrefs.setLanguageCode(if (next == LanguageMode.KISWAHILI) "sw" else "en")
    }

    fun startVoiceInput() {
        if (voice.isListening.value) {
            voice.stopListening()
        } else {
            voice.startListening(_language.value) { transcript ->
                _commandInput.value = transcript
                _statusBanner.value = "Captured voice instruction. Tap Run to execute."
            }
        }
    }

    fun submitInstruction() {
        val goal = _commandInput.value.trim()
        if (goal.isEmpty()) return

        if (!accessibilityConnected.value) {
            _statusBanner.value = "Enable JACK Phone Control Engine in Setup before running phone tasks."
            return
        }

        val langCode = if (_language.value == LanguageMode.KISWAHILI) "sw" else "en"
        JackForegroundService.start(app, goal, langCode)
        _commandInput.value = ""
        _statusBanner.value = "Started foreground task: $goal"
        voice.speak(
            if (langCode == "sw") "Nimeanza kazi yako." else "Starting your task.",
            _language.value
        )
    }

    fun saveMemory(label: String, rawContent: String) {
        val safeContent = SecurityPolicy.sanitizeForMemory(rawContent)
        if (safeContent == null) {
            _statusBanner.value = "Blocked: passwords, PINs, card numbers, and API keys cannot be saved to memory."
            return
        }
        viewModelScope.launch {
            app.database.memoryDao().insertMemory(
                MemoryEntity(label = label.trim().ifEmpty { "Note" }, content = safeContent)
            )
            _statusBanner.value = "Saved to local Room memory."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            app.database.memoryDao().deleteMemory(id)
        }
    }

    fun updateBackendUrl(url: String) {
        if (app.securePrefs.setBackendUrl(url)) {
            _backendUrl.value = app.securePrefs.getBackendUrl()
            _statusBanner.value = "Saved HTTPS backend URL."
        } else {
            _statusBanner.value = "Backend URL must begin with https://"
        }
    }

    fun testBackendConnection() {
        viewModelScope.launch {
            _backendStatus.value = "Checking…"
            val res = backendClient.checkHealth()
            _backendStatus.value = if (res.isSuccess) "Reachable (HTTPS OK)" else "Unreachable: ${res.exceptionOrNull()?.message}"
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }
}
