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
        val root = rootInActiveWindow ?: return false
        val trimmed = command.trim()
        return when {
            trimmed.startsWith("scroll:", ignoreCase = true) -> {
                val dir = trimmed.substringAfter(":").trim().lowercase()
                val action = if (dir == "up") {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                }
                root.performAction(action)
            }
            trimmed.startsWith("click:", ignoreCase = true) -> {
                val targetText = trimmed.substringAfter(":").trim()
                val nodes = root.findAccessibilityNodeInfosByText(targetText)
                val target = nodes.firstOrNull { it.isClickable } ?: nodes.firstOrNull()
                target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
            }
            else -> false
        }
    }

    companion object {
        var instance: DoomAccessibilityService? = null
    }
}
