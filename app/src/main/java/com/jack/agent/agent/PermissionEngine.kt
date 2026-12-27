package com.jack.agent.agent

import com.jack.agent.model.AgentActionType
import com.jack.agent.model.AgentDecisionResponse
import com.jack.agent.model.PermissionLevel
import com.jack.agent.model.ScreenSnapshot

/**
 * On-device permission floor validator.
 * Even if the backend or AI model labels an action as safe, this engine enforces
 * confirmation or hard-blocks sensitive interactions before Accessibility execution.
 */
object PermissionEngine {

    private val HIGH_RISK_ACTION_WORDS = listOf(
        "send", "submit", "post", "publish", "delete", "remove", "erase", "uninstall",
        "reset", "factory", "transfer", "pay", "buy", "purchase", "order", "checkout",
        "confirm", "approve", "grant", "allow all", "tuma", "futa", "lipa", "nunua", "thibitisha"
    )

    fun enforce(
        decision: AgentDecisionResponse,
        screen: ScreenSnapshot
    ): AgentDecisionResponse {
        // Hard block if the current window is protected
        if (screen.isProtectedScreen && decision.action !in setOf(
                AgentActionType.GO_BACK,
                AgentActionType.GO_HOME,
                AgentActionType.ASK_USER,
                AgentActionType.CANNOT_COMPLETE
            )
        ) {
            return decision.copy(
                action = AgentActionType.CANNOT_COMPLETE,
                permissionLevel = PermissionLevel.LEVEL_3_BLOCKED,
                blockedByPolicy = true,
                userPrompt = "Blocked on protected screen: ${screen.protectionReason}"
            )
        }

        // Hard block if model tries to type into a password field
        if (decision.action == AgentActionType.TYPE_TEXT && decision.targetNodeId != null) {
            val targetNode = screen.nodes.firstOrNull { it.nodeId == decision.targetNodeId }
            if (targetNode?.isPassword == true) {
                return decision.copy(
                    action = AgentActionType.CANNOT_COMPLETE,
                    permissionLevel = PermissionLevel.LEVEL_3_BLOCKED,
                    blockedByPolicy = true,
                    userPrompt = "JACK never types into password or PIN fields."
                )
            }
        }

        // Upgrade click actions on risky labels to Level 2 confirmation
        if (decision.action == AgentActionType.CLICK_NODE && decision.targetNodeId != null) {
            val targetNode = screen.nodes.firstOrNull { it.nodeId == decision.targetNodeId }
            val label = "${targetNode?.text.orEmpty()} ${targetNode?.contentDescription.orEmpty()}".lowercase()
            if (HIGH_RISK_ACTION_WORDS.any { label.contains(it) }) {
                val upgradedLevel = maxOfLevel(decision.permissionLevel, PermissionLevel.LEVEL_2_CONFIRM)
                return decision.copy(
                    permissionLevel = upgradedLevel,
                    userPrompt = decision.userPrompt
                        ?: "Approve tapping \"${targetNode?.text?.ifBlank { targetNode.contentDescription } ?: "button"}\" in ${screen.packageName}?"
                )
            }
        }

        // Always confirm before typing free-form text if the LLM tried to downgrade it
        if (decision.action == AgentActionType.TYPE_TEXT && decision.permissionLevel == PermissionLevel.LEVEL_1_SAFE) {
            val preview = decision.inputText?.take(60).orEmpty()
            return decision.copy(
                permissionLevel = PermissionLevel.LEVEL_2_CONFIRM,
                userPrompt = decision.userPrompt ?: "Approve typing \"$preview\"?"
            )
        }

        return decision
    }

    private fun maxOfLevel(a: PermissionLevel, b: PermissionLevel): PermissionLevel {
        return if (a.ordinal >= b.ordinal) a else b
    }
}
