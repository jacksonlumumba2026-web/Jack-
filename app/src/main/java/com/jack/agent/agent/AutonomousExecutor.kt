package com.jack.agent.agent

import android.content.Context
import com.jack.agent.accessibility.IntentLauncher
import com.jack.agent.accessibility.JackAccessibilityService
import com.jack.agent.data.local.JackDatabase
import com.jack.agent.data.local.StepLogEntity
import com.jack.agent.data.local.TaskEntity
import com.jack.agent.model.AgentActionType
import com.jack.agent.model.AgentDecisionRequest
import com.jack.agent.model.AgentDecisionResponse
import com.jack.agent.model.PermissionLevel
import com.jack.agent.model.StepHistoryEntry
import com.jack.agent.model.TaskStatus
import com.jack.agent.network.JackBackendClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class PendingApproval(
    val taskId: String,
    val stepIndex: Int,
    val decision: AgentDecisionResponse,
    val prompt: String
)

/**
 * Bounded 12-step autonomous execution loop:
 * Observe screen -> Ask secure backend planner -> Enforce on-device permission floor ->
 * Await user approval if Level 2 -> Execute via Accessibility/Intent -> Verify change -> Log to Room.
 */
class AutonomousExecutor(
    private val context: Context,
    private val database: JackDatabase,
    private val backendClient: JackBackendClient
) {
    private val _pendingApproval = MutableStateFlow<PendingApproval?>(null)
    val pendingApproval: StateFlow<PendingApproval?> = _pendingApproval.asStateFlow()

    private val _activeStatusMessage = MutableStateFlow("Idle")
    val activeStatusMessage: StateFlow<String> = _activeStatusMessage.asStateFlow()

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var paused = false

    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    fun approvePending(approved: Boolean) {
        approvalDeferred?.complete(approved)
        _pendingApproval.value = null
    }

    fun requestPause(shouldPause: Boolean) {
        paused = shouldPause
    }

    fun requestCancel() {
        cancelRequested = true
        approvalDeferred?.complete(false)
        _pendingApproval.value = null
    }

    suspend fun runTask(
        goal: String,
        languageCode: String,
        maxSteps: Int = DEFAULT_MAX_STEPS,
        onProgress: (step: Int, status: String) -> Unit = { _, _ -> }
    ): Result<String> {
        val service = JackAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Accessibility Service is not enabled. Open Setup to enable JACK Phone Control Engine."))

        cancelRequested = false
        paused = false

        val taskId = UUID.randomUUID().toString()
        val taskDao = database.taskDao()
        val now = System.currentTimeMillis()
        taskDao.insertTask(
            TaskEntity(
                id = taskId,
                goal = goal,
                status = TaskStatus.RUNNING.name,
                currentStep = 0,
                maxSteps = maxSteps,
                summary = "Starting observation loop…",
                createdAtMs = now,
                updatedAtMs = now
            )
        )

        val memoryHints = database.memoryDao().getRecentHints(limit = 8)
        val history = mutableListOf<StepHistoryEntry>()
        var lastSignature = ""
        var repeatedScreenCount = 0

        for (step in 1..maxSteps) {
            if (cancelRequested) {
                taskDao.updateTaskStatus(taskId, TaskStatus.CANCELLED.name, step - 1, "Cancelled by user.")
                _activeStatusMessage.value = "Cancelled"
                return Result.failure(IllegalStateException("Task cancelled by user."))
            }

            while (paused && !cancelRequested) {
                _activeStatusMessage.value = "Paused at step $step"
                onProgress(step, "Paused")
                delay(400)
            }

            _activeStatusMessage.value = "Step $step/$maxSteps — reading screen…"
            onProgress(step, "Reading screen ($step/$maxSteps)")

            val snapshot = service.captureScreenSnapshot()
            if (snapshot == null) {
                val msg = "No accessible active window available."
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "OBSERVE", detail = msg, succeeded = false))
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, step, msg)
                _activeStatusMessage.value = msg
                return Result.failure(IllegalStateException(msg))
            }

            if (snapshot.isProtectedScreen) {
                val msg = "Stopped safely on protected screen: ${snapshot.protectionReason}"
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "GUARD_STOP", detail = msg, succeeded = false))
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, step, msg)
                _activeStatusMessage.value = msg
                return Result.failure(SecurityException(msg))
            }

            // Anti-loop protection: abort if screen stays identical 3 times in a row
            if (snapshot.screenSignature == lastSignature) {
                repeatedScreenCount++
                if (repeatedScreenCount >= 3) {
                    val msg = "Stopped: screen did not change after repeated actions."
                    taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, step, msg)
                    _activeStatusMessage.value = msg
                    return Result.failure(IllegalStateException(msg))
                }
            } else {
                repeatedScreenCount = 0
                lastSignature = snapshot.screenSignature
            }

            _activeStatusMessage.value = "Step $step/$maxSteps — planning next action…"
            onProgress(step, "Planning step $step/$maxSteps")

            val decisionResult = backendClient.decideNextStep(
                AgentDecisionRequest(
                    goal = goal,
                    language = languageCode,
                    stepIndex = step,
                    maxSteps = maxSteps,
                    screen = snapshot,
                    history = history,
                    memoryHints = memoryHints
                )
            )

            val rawDecision = decisionResult.getOrElse { err ->
                val msg = "Backend planner error: ${err.message ?: "unknown error"}"
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "PLAN_ERROR", detail = msg, succeeded = false))
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, step, msg)
                _activeStatusMessage.value = msg
                return Result.failure(err)
            }

            val decision = PermissionEngine.enforce(rawDecision, snapshot)

            if (decision.blockedByPolicy || decision.permissionLevel == PermissionLevel.LEVEL_3_BLOCKED) {
                val msg = decision.userPrompt ?: "Blocked by safety policy."
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "BLOCKED", detail = msg, succeeded = false))
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, step, msg)
                _activeStatusMessage.value = msg
                return Result.failure(SecurityException(msg))
            }

            if (decision.action == AgentActionType.FINISH) {
                val summary = decision.finalSummary ?: decision.rationale
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "FINISH", detail = summary, succeeded = true))
                taskDao.updateTaskStatus(taskId, TaskStatus.COMPLETED.name, step, summary)
                _activeStatusMessage.value = "Completed"
                return Result.success(summary)
            }

            if (decision.action == AgentActionType.CANNOT_COMPLETE || decision.action == AgentActionType.ASK_USER) {
                val msg = decision.userPrompt ?: decision.rationale
                taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = decision.action.name, detail = msg, succeeded = false))
                taskDao.updateTaskStatus(taskId, TaskStatus.WAITING_APPROVAL.name, step, msg)
                _activeStatusMessage.value = msg
                return Result.failure(IllegalStateException(msg))
            }

            // Level 2: Wait for explicit user approval before executing action
            if (decision.permissionLevel == PermissionLevel.LEVEL_2_CONFIRM) {
                val prompt = decision.userPrompt ?: "Approve ${decision.action.name}: ${decision.rationale}"
                taskDao.updateTaskStatus(taskId, TaskStatus.WAITING_APPROVAL.name, step, prompt)
                val deferred = CompletableDeferred<Boolean>()
                approvalDeferred = deferred
                _pendingApproval.value = PendingApproval(taskId, step, decision, prompt)
                onProgress(step, "Waiting for approval")
                val approved = deferred.await()
                if (!approved) {
                    val msg = "Action rejected by user at step $step."
                    taskDao.insertStepLog(StepLogEntity(taskId = taskId, stepIndex = step, action = "REJECTED", detail = msg, succeeded = false))
                    taskDao.updateTaskStatus(taskId, TaskStatus.CANCELLED.name, step, msg)
                    _activeStatusMessage.value = msg
                    return Result.failure(IllegalStateException(msg))
                }
                taskDao.updateTaskStatus(taskId, TaskStatus.RUNNING.name, step, "Approved — executing…")
            }

            // Execute the approved semantic action
            val actionResult = when (decision.action) {
                AgentActionType.CLICK_NODE -> service.clickNode(decision.targetNodeId.orEmpty())
                AgentActionType.TYPE_TEXT -> service.typeText(decision.targetNodeId.orEmpty(), decision.inputText.orEmpty())
                AgentActionType.SCROLL_FORWARD -> service.scroll(forward = true)
                AgentActionType.SCROLL_BACKWARD -> service.scroll(forward = false)
                AgentActionType.OPEN_APP -> IntentLauncher.openAppByPackage(context, decision.targetPackage.orEmpty())
                AgentActionType.OPEN_URL -> IntentLauncher.openWebUrl(context, decision.targetUrl.orEmpty())
                AgentActionType.GO_BACK -> service.goBack()
                AgentActionType.GO_HOME -> service.goHome()
                else -> Result.failure(IllegalStateException("Unhandled action: ${decision.action}"))
            }

            val detail = actionResult.getOrElse { it.message ?: "Execution failed" }
            val succeeded = actionResult.isSuccess
            history.add(
                StepHistoryEntry(
                    stepIndex = step,
                    action = decision.action,
                    target = decision.targetNodeId ?: decision.targetPackage ?: decision.targetUrl.orEmpty(),
                    result = detail,
                    succeeded = succeeded
                )
            )
            taskDao.insertStepLog(
                StepLogEntity(
                    taskId = taskId,
                    stepIndex = step,
                    action = decision.action.name,
                    detail = detail,
                    succeeded = succeeded
                )
            )
            taskDao.updateTaskStatus(taskId, TaskStatus.RUNNING.name, step, detail)

            // Wait briefly for Android UI transition before next observation
            delay(ACTION_SETTLE_DELAY_MS)
        }

        val timeoutMsg = "Reached maximum step limit ($maxSteps) without completing the task."
        taskDao.updateTaskStatus(taskId, TaskStatus.FAILED.name, maxSteps, timeoutMsg)
        _activeStatusMessage.value = timeoutMsg
        return Result.failure(IllegalStateException(timeoutMsg))
    }

    companion object {
        const val DEFAULT_MAX_STEPS = 12
        const val ACTION_SETTLE_DELAY_MS = 900L
    }
}
