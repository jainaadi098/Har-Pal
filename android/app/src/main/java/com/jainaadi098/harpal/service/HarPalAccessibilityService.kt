package com.jainaadi098.harpal.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jainaadi098.harpal.HarPalApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AccessibilitySnapshot(
    val isConnected: Boolean = false,
    val currentPackage: String = "",
    val isBlocked: Boolean = false,
)

/**
 * Optional AccessibilityService for user-approved screen reading, summarization,
 * and safe tap/scroll/type/copy/paste actions.
 *
 * STRICT PRIVACY BLOCKLIST: Immediately pauses ALL reading and interactions when:
 * - Foreground app is any banking, UPI, or payment app (PhonePe, GPay, Paytm, BHIM, Amazon Pay, banks)
 * - Foreground app is any note-taking app (Google Keep, Realme/ColorOS/OnePlus/Samsung Notes, etc.)
 * - Foreground app is in the user's customizable App Blocklist
 * - Any node is a password field (isPassword == true) or sensitive OTP/PIN/CVV field
 */
class HarPalAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _snapshot.value = _snapshot.value.copy(isConnected = true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return
        val app = applicationContext as? HarPalApp ?: return
        val blocked = app.blocklistStore.isBlockedPackage(pkg)
        _snapshot.value = AccessibilitySnapshot(
            isConnected = true,
            currentPackage = pkg,
            isBlocked = blocked,
        )
    }

    override fun onInterrupt() {
        // No-op; service remains idle
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        _snapshot.value = AccessibilitySnapshot(isConnected = false)
        super.onDestroy()
    }

    private fun isCurrentWindowBlocked(): Boolean {
        val app = applicationContext as? HarPalApp ?: return true
        val pkg = rootInActiveWindow?.packageName?.toString()
            ?: _snapshot.value.currentPackage
        return app.blocklistStore.isBlockedPackage(pkg)
    }

    /**
     * Extracts visible non-sensitive screen text. Returns null when blocked for privacy.
     */
    fun readVisibleScreenText(maxChars: Int = 2500): String? {
        if (isCurrentWindowBlocked()) return null
        val root = rootInActiveWindow ?: return null
        val builder = StringBuilder()
        collectSafeText(root, builder, maxChars)
        return builder.toString().trim().take(maxChars)
    }

    private fun collectSafeText(node: AccessibilityNodeInfo?, out: StringBuilder, maxChars: Int) {
        if (node == null || out.length >= maxChars) return
        // STRICT: Never read password fields
        if (node.isPassword) return

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val candidate = text.ifEmpty { desc }
        if (candidate.isNotEmpty() && !looksSensitiveSecret(candidate)) {
            out.append(candidate).append('\n')
        }
        for (i in 0 until node.childCount) {
            collectSafeText(node.getChild(i), out, maxChars)
            if (out.length >= maxChars) break
        }
    }

    private fun looksSensitiveSecret(raw: String): Boolean {
        val lower = raw.lowercase(Locale.ROOT)
        return lower.contains("one-time password") ||
            lower.contains("enter otp") ||
            lower.contains("enter pin") ||
            lower.contains("cvv") ||
            lower.contains("upi pin")
    }

    fun performSafeTapByText(targetText: String): Boolean {
        if (isCurrentWindowBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val match = findNodeByText(root, targetText.trim()) ?: return false
        if (match.isPassword) return false
        return if (match.isClickable) {
            match.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            match.parent?.takeIf { it.isClickable }?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        }
    }

    fun performSafeScroll(forward: Boolean = true): Boolean {
        if (isCurrentWindowBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return findScrollable(root)?.performAction(action) ?: false
    }

    fun performSafeType(text: String): Boolean {
        if (isCurrentWindowBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (focused.isPassword) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun performSafeCopy(label: String, text: String): Boolean {
        if (isCurrentWindowBlocked()) return false
        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        return true
    }

    private fun findNodeByText(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null || node.isPassword) return null
        val t = node.text?.toString().orEmpty()
        val d = node.contentDescription?.toString().orEmpty()
        if (t.contains(query, ignoreCase = true) || d.contains(query, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            findNodeByText(node.getChild(i), query)?.let { return it }
        }
        return null
    }

    private fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            findScrollable(node.getChild(i))?.let { return it }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: HarPalAccessibilityService? = null
            private set

        private val _snapshot = MutableStateFlow(AccessibilitySnapshot())
        val snapshot: StateFlow<AccessibilitySnapshot> = _snapshot.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val expected = ComponentName(context, HarPalAccessibilityService::class.java).flattenToString()
            return enabled.contains(expected)
        }

        fun openSettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
