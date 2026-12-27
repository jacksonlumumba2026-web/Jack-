package com.jack.agent.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jack.agent.model.ScreenSnapshot
import com.jack.agent.model.UiNodeSnapshot
import com.jack.agent.security.SecurityPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Core Android phone-control engine built on AccessibilityService.
 * Uses semantic AccessibilityNodeInfo reading and actions instead of brittle screen coordinates.
 *
 * IMPORTANT: Never claim this works across all apps without testing on a real Samsung Android 15/16 device.
 * Protected windows (banking, passwords, CAPTCHAs) are blocked automatically.
 */
class JackAccessibilityService : AccessibilityService() {

    // Short-lived map refreshed on every captureScreenSnapshot() call
    private val liveNodeMap = ConcurrentHashMap<String, AccessibilityNodeInfo>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _activePackage.value = pkg
        }
    }

    override fun onInterrupt() {
        // Gracefully release cached nodes when Android interrupts the service
        clearNodeCache()
    }

    override fun onDestroy() {
        clearNodeCache()
        _isConnected.value = false
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun captureScreenSnapshot(maxNodes: Int = 120, maxDepth: Int = 14): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        clearNodeCache()

        val nodes = mutableListOf<UiNodeSnapshot>()
        val pkg = root.packageName?.toString() ?: "unknown"
        val activity = root.className?.toString() ?: ""

        var counter = 0
        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > maxDepth || nodes.size >= maxNodes) return

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName?.trim().orEmpty()
            val isInteresting = node.isClickable || node.isEditable || node.isScrollable ||
                text.isNotEmpty() || desc.isNotEmpty()

            if (isInteresting && node.isVisibleToUser) {
                val id = "n${counter++}"
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val snapshot = UiNodeSnapshot(
                    nodeId = id,
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    text = text.take(140),
                    contentDescription = desc.take(140),
                    viewId = viewId.substringAfterLast('/'),
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    scrollable = node.isScrollable,
                    isPassword = node.isPassword,
                    bounds = "${rect.left},${rect.top},${rect.right},${rect.bottom}"
                )
                nodes.add(snapshot)
                liveNodeMap[id] = AccessibilityNodeInfo.obtain(node)
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                traverse(child, depth + 1)
                child.recycle()
            }
        }

        traverse(root, 0)
        root.recycle()

        val protectionReason = SecurityPolicy.evaluateProtectedScreen(pkg, nodes)
        val isProtected = protectionReason != null

        // Redact sensitive content before returning snapshot for AI planning
        val safeNodes = if (isProtected) {
            emptyList()
        } else {
            nodes.map { SecurityPolicy.redactNodeText(it) }
        }

        val signature = hashSignature(pkg, safeNodes)

        return ScreenSnapshot(
            packageName = pkg,
            activityClass = activity,
            isProtectedScreen = isProtected,
            protectionReason = protectionReason.orEmpty(),
            screenSignature = signature,
            nodes = safeNodes
        )
    }

    fun clickNode(nodeId: String): Result<String> {
        val node = liveNodeMap[nodeId] ?: return Result.failure(IllegalStateException("Node $nodeId is no longer on screen."))
        if (node.isPassword) return Result.failure(SecurityException("Blocked interaction with password node."))

        val target: AccessibilityNodeInfo? = if (node.isClickable) node else findClickableAncestor(node)
        if (target == null) {
            return Result.failure(IllegalStateException("No clickable container found for $nodeId."))
        }
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        if (target !== node) target.recycle()
        return if (ok) Result.success("Clicked $nodeId") else Result.failure(IllegalStateException("Android declined click on $nodeId."))
    }

    fun typeText(nodeId: String, value: String): Result<String> {
        val node = liveNodeMap[nodeId] ?: return Result.failure(IllegalStateException("Node $nodeId is no longer on screen."))
        if (node.isPassword) return Result.failure(SecurityException("JACK never types into password fields."))
        if (!node.isEditable) return Result.failure(IllegalStateException("Node $nodeId is not editable."))

        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) Result.success("Entered text into $nodeId") else Result.failure(IllegalStateException("Android declined text entry on $nodeId."))
    }

    fun scroll(forward: Boolean): Result<String> {
        val root = rootInActiveWindow ?: return Result.failure(IllegalStateException("No active window."))
        val scrollable = findFirstScrollable(root)
        root.recycle()
        if (scrollable == null) {
            return Result.failure(IllegalStateException("No scrollable container found on screen."))
        }
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val ok = scrollable.performAction(action)
        scrollable.recycle()
        return if (ok) {
            Result.success(if (forward) "Scrolled forward" else "Scrolled backward")
        } else {
            Result.failure(IllegalStateException("Scroll action returned false (may be at end of list)."))
        }
    }

    fun goBack(): Result<String> =
        if (performGlobalAction(GLOBAL_ACTION_BACK)) Result.success("Navigated back")
        else Result.failure(IllegalStateException("Back action failed."))

    fun goHome(): Result<String> =
        if (performGlobalAction(GLOBAL_ACTION_HOME)) Result.success("Returned to home screen")
        else Result.failure(IllegalStateException("Home action failed."))

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current = node.parent
        var hops = 0
        while (current != null && hops < 5) {
            if (current.isClickable) return current
            val next = current.parent
            current.recycle()
            current = next
            hops++
        }
        current?.recycle()
        return null
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable && node.isVisibleToUser) {
            return AccessibilityNodeInfo.obtain(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findFirstScrollable(child)
            child.recycle()
            if (match != null) return match
        }
        return null
    }

    private fun clearNodeCache() {
        liveNodeMap.values.forEach {
            runCatching { it.recycle() }
        }
        liveNodeMap.clear()
    }

    private fun hashSignature(pkg: String, nodes: List<UiNodeSnapshot>): String {
        val raw = pkg + "|" + nodes.take(40).joinToString(";") { "${it.nodeId}:${it.text}:${it.bounds}" }
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }

    companion object {
        @Volatile
        var instance: JackAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackage = MutableStateFlow("")
        val activePackage: StateFlow<String> = _activePackage.asStateFlow()
    }
}
