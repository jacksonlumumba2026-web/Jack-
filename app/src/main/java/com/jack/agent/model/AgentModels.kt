package com.jack.agent.model

import kotlinx.serialization.Serializable

/**
 * Three-tier execution safety model enforced BOTH on-device and on the backend.
 * The AI model can NEVER downgrade a Level 2 or Level 3 action.
 */
@Serializable
enum class PermissionLevel {
    LEVEL_1_SAFE,       // Auto-run: reading screen, scrolling, opening non-sensitive app, local note
    LEVEL_2_CONFIRM,    // Ask user first: sending messages, submitting forms, modifying settings/files
    LEVEL_3_BLOCKED     // Always blocked: banking, payments, password/OTP entry, CAPTCHA bypass, root/shell
}

@Serializable
enum class LanguageMode(val bcp47: String, val label: String) {
    ENGLISH("en-US", "English"),
    KISWAHILI("sw-KE", "Kiswahili")
}

@Serializable
enum class TaskStatus {
    QUEUED,
    RUNNING,
    WAITING_APPROVAL,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
enum class AgentActionType {
    CLICK_NODE,
    TYPE_TEXT,
    SCROLL_FORWARD,
    SCROLL_BACKWARD,
    OPEN_APP,
    OPEN_URL,
    GO_BACK,
    GO_HOME,
    ASK_USER,
    FINISH,
    CANNOT_COMPLETE
}

@Serializable
data class UiNodeSnapshot(
    val nodeId: String,
    val className: String,
    val text: String = "",
    val contentDescription: String = "",
    val viewId: String = "",
    val clickable: Boolean = false,
    val editable: Boolean = false,
    val scrollable: Boolean = false,
    val isPassword: Boolean = false,
    val bounds: String = ""
)

@Serializable
data class ScreenSnapshot(
    val packageName: String,
    val activityClass: String = "",
    val isProtectedScreen: Boolean = false,
    val protectionReason: String = "",
    val screenSignature: String = "",
    val nodes: List<UiNodeSnapshot> = emptyList(),
    val capturedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class StepHistoryEntry(
    val stepIndex: Int,
    val action: AgentActionType,
    val target: String = "",
    val result: String,
    val succeeded: Boolean
)

@Serializable
data class AgentDecisionRequest(
    val goal: String,
    val language: String = "en",
    val stepIndex: Int,
    val maxSteps: Int,
    val screen: ScreenSnapshot,
    val history: List<StepHistoryEntry> = emptyList(),
    val memoryHints: List<String> = emptyList()
)

@Serializable
data class AgentDecisionResponse(
    val action: AgentActionType,
    val targetNodeId: String? = null,
    val inputText: String? = null,
    val targetPackage: String? = null,
    val targetUrl: String? = null,
    val rationale: String,
    val permissionLevel: PermissionLevel,
    val userPrompt: String? = null,
    val finalSummary: String? = null,
    val blockedByPolicy: Boolean = false
)
