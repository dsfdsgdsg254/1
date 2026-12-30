package io.chronopawn.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import io.chronopawn.focus.MainActivity
import io.chronopawn.focus.data.PawnRepository

class ChronoAccessibilityService : AccessibilityService() {

    private lateinit var repository: PawnRepository
    private var lastTriggerMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = PawnRepository(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 2500L) return

        val blockReason = repository.getBlockReasonIfBlocked(pkg)
        if (blockReason != null) {
            lastTriggerMs = now
            repository.recordIntercepted(pkg, blockReason)
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_INTERCEPTED_PKG, pkg)
                putExtra(EXTRA_INTERCEPTED_REASON, blockReason)
            }
            startActivity(intent)
        }
    }

    override fun onInterrupt() { }

    companion object {
        const val EXTRA_INTERCEPTED_PKG = "extra_intercepted_pkg"
        const val EXTRA_INTERCEPTED_REASON = "extra_intercepted_reason"
    }
}
