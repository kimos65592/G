package com.doom.os

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class DoomAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    fun executeCommand(command: String): Boolean {
        if (command.length > 200) return false
        val root = rootInActiveWindow ?: return false
        val trimmed = command.trim()
        return when {
            trimmed.startsWith("scroll:", ignoreCase = true) -> {
                val dir = trimmed.substringAfter(":").trim().lowercase()
                val action = when (dir) {
                    "up" -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    "down" -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    else -> return false
                }
                performScroll(root, action)
            }
            trimmed.startsWith("click:", ignoreCase = true) -> {
                val targetText = trimmed.substringAfter(":").trim()
                if (targetText.isEmpty()) return false
                val nodes = root.findAccessibilityNodeInfosByText(targetText)
                nodes.any { node ->
                    var target: AccessibilityNodeInfo? = node
                    while (target != null) {
                        if (target.isClickable &&
                            target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        ) return@any true
                        target = target.parent
                    }
                    false
                }
            }
            else -> false
        }
    }

    private fun performScroll(node: AccessibilityNodeInfo, action: Int): Boolean {
        if (node.isScrollable && node.performAction(action)) return true
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (performScroll(child, action)) return true
        }
        return false
    }

    companion object {
        @Volatile
        var instance: DoomAccessibilityService? = null
    }
}
