package com.example.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.AutoLiveApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LiveAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private val processedCommentIds = HashSet<String>()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow ?: return
        val packageName = event?.packageName?.toString() ?: ""

        // Only listen for events from major live-broadcasting apps
        if (packageName.contains("ugc.aweme") || // Douyin
            packageName.contains("kuaishou") ||  // Kuaishou
            packageName.contains("xiaohongshu") || // Xiaohongshu
            packageName.contains("example")      // Our own app (for testing!)
        ) {
            traverseNode(rootNode)
        }
    }

    private fun traverseNode(node: AccessibilityNodeInfo?) {
        if (node == null) return

        // Look for text nodes that look like a live comment, e.g. "用户名: 弹幕内容" or "用户名：弹幕内容"
        val text = node.text?.toString() ?: ""
        if (text.isNotEmpty() && (text.contains(":") || text.contains("："))) {
            val delimiter = if (text.contains("：")) "：" else ":"
            val parts = text.split(delimiter, limit = 2)
            if (parts.size == 2) {
                val username = parts[0].trim()
                val content = parts[1].trim()

                // Prevent duplicates
                val commentKey = "$username|$content"
                if (username.length in 2..15 && content.length in 1..40 && !processedCommentIds.contains(commentKey)) {
                    processedCommentIds.add(commentKey)
                    // Keep list size limited
                    if (processedCommentIds.size > 200) {
                        processedCommentIds.clear()
                    }

                    // Feed it to LiveSessionManager!
                    serviceScope.launch {
                        try {
                            AutoLiveApplication.instance.sessionManager.postComment(username, content)
                            Log.i("LiveAccessibilityService", "Extracted live comment: $username -> $content")
                        } catch (e: Exception) {
                            Log.e("LiveAccessibilityService", "Error posting comment: ${e.message}")
                        }
                    }
                }
            }
        }

        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i))
        }
    }

    override fun onInterrupt() {
        Log.i("LiveAccessibilityService", "Accessibility Service Interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i("LiveAccessibilityService", "Accessibility Service Successfully Connected")
    }
}
