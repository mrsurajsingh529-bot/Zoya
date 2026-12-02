package com.example.system

import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val sender: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val replyAction: Notification.Action? = null,
    val remoteInput: RemoteInput? = null
)

data class NotificationReplyOutcome(
    val sent: Boolean,
    val openInstagram: Boolean = false,
    val replyText: String
)

class ZoyaNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        isConnected = true
        runCatching {
            activeNotifications?.forEach { sbn ->
                captureStatusBarNotification(this, sbn)
            }
        }
    }

    override fun onListenerDisconnected() {
        isConnected = false
        instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        captureStatusBarNotification(this, sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Keep captured history available so user can still read/reply right after clearing drawer
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        @Volatile
        var instance: ZoyaNotificationService? = null
            private set

        private val _recentNotifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val recentNotifications: StateFlow<List<CapturedNotification>> = _recentNotifications.asStateFlow()

        fun hasNotificationListenerPermission(context: Context): Boolean {
            if (isConnected || instance != null) return true
            val enabledListeners = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            return enabledListeners.contains(context.packageName) ||
                NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        }

        private fun resolveAppName(context: Context, pkg: String): String {
            return when (pkg.lowercase()) {
                "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
                "org.telegram.messenger", "com.telegram.messenger", "org.telegram.plus" -> "Telegram"
                "com.instagram.android" -> "Instagram"
                "com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging" -> "SMS"
                "com.google.android.gm" -> "Gmail"
                "com.facebook.orca" -> "Messenger"
                "com.facebook.katana", "com.facebook.lite" -> "Facebook"
                else -> runCatching {
                    val pm = context.packageManager
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
            }
        }

        private fun extractReplyPair(notification: Notification): Pair<Notification.Action?, RemoteInput?> {
            val actions = notification.actions ?: return null to null
            var fallbackPair: Pair<Notification.Action?, RemoteInput?> = null to null
            for (action in actions) {
                val remoteInput = action.remoteInputs?.firstOrNull() ?: continue
                val label = action.title?.toString()?.lowercase().orEmpty()
                if (label.contains("reply") || label.contains("respond") || label.contains("jawab")) {
                    return action to remoteInput
                }
                if (fallbackPair.second == null) {
                    fallbackPair = action to remoteInput
                }
            }
            return fallbackPair
        }

        @Suppress("DEPRECATION")
        private fun extractMessageText(extras: Bundle): String {
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val messagesArray = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val lastMessagingLine = messagesArray?.lastOrNull()?.let { parcelable ->
                (parcelable as? Bundle)?.getCharSequence("text")?.toString()?.trim()
            }.orEmpty()
            return when {
                lastMessagingLine.isNotBlank() -> lastMessagingLine
                bigText.isNotBlank() -> bigText
                else -> normalText
            }
        }

        fun captureStatusBarNotification(context: Context, sbn: StatusBarNotification) {
            val notification = sbn.notification ?: return
            val pkg = sbn.packageName.orEmpty()
            if (pkg.isBlank() || pkg == context.packageName) return
            if (pkg == "android" || pkg == "com.android.systemui") return

            val extras = notification.extras ?: return
            val (replyAction, remoteInput) = extractReplyPair(notification)

            // Skip WhatsApp/Telegram summary banners if they don't carry a direct reply action
            val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isGroupSummary && remoteInput == null) return

            val rawTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extractMessageText(extras)

            if (rawTitle.isBlank() && text.isBlank()) return
            val sender = rawTitle.replace(Regex("\\s*\\(\\d+\\s+messages?\\)$", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { resolveAppName(context, pkg) }

            val entry = CapturedNotification(
                key = sbn.key ?: "${pkg}_${sbn.id}_${sbn.postTime}",
                packageName = pkg,
                appName = resolveAppName(context, pkg),
                sender = sender,
                title = rawTitle.ifBlank { sender },
                text = text.ifBlank { "Naya message aaya hai" },
                timestamp = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis(),
                replyAction = replyAction,
                remoteInput = remoteInput
            )

            val current = _recentNotifications.value.filterNot {
                it.key == entry.key ||
                    (it.packageName == entry.packageName && it.sender == entry.sender && it.text == entry.text)
            }
            _recentNotifications.value = (listOf(entry) + current)
                .sortedByDescending { it.timestamp }
                .take(35)
        }

        fun getActiveAndSavedNotifications(context: Context): List<CapturedNotification> {
            // Pull live active notifications from NotificationListenerService if connected
            runCatching {
                instance?.activeNotifications?.forEach { sbn ->
                    captureStatusBarNotification(context, sbn)
                }
            }
            // Also inspect NotificationManager.getActiveNotifications()
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.activeNotifications?.forEach { sbn ->
                    captureStatusBarNotification(context, sbn)
                }
            }
            return _recentNotifications.value
        }

        fun readRealNotificationsSummary(context: Context): String {
            // Always verify listener setting and read active + saved notifications directly
            hasNotificationListenerPermission(context)
            val list = getActiveAndSavedNotifications(context)
            if (list.isEmpty()) {
                return "Abhi koi naya notification nahi hai"
            }
            val topItems = list.take(3)
            return if (topItems.size == 1) {
                val n = topItems.first()
                "Boss, ${n.appName} par ${n.sender} ka message hai - ${n.text}"
            } else {
                val spokenParts = topItems.joinToString(". ") { n ->
                    "${n.appName} par ${n.sender} ka message hai - ${n.text}"
                }
                "Boss, ${list.size} notifications hain. $spokenParts"
            }
        }

        fun sendReplyToNotification(
            context: Context,
            targetSender: String,
            replyMessage: String
        ): NotificationReplyOutcome {
            val cleanReply = replyMessage.trim().ifBlank { "Ok Boss" }
            val list = getActiveAndSavedNotifications(context)
            val senderQuery = targetSender.trim()

            val matched = if (senderQuery.isBlank() || senderQuery == "__last__") {
                list.firstOrNull()
            } else {
                list.firstOrNull {
                    (it.sender.contains(senderQuery, ignoreCase = true) ||
                        it.title.contains(senderQuery, ignoreCase = true) ||
                        it.appName.contains(senderQuery, ignoreCase = true)) &&
                        it.remoteInput != null
                } ?: list.firstOrNull {
                    it.sender.contains(senderQuery, ignoreCase = true) ||
                        it.title.contains(senderQuery, ignoreCase = true) ||
                        it.appName.contains(senderQuery, ignoreCase = true)
                }
            }

            if (matched != null && matched.replyAction != null && matched.remoteInput != null) {
                return runCatching {
                    val replyIntent = Intent()
                    val resultsBundle = Bundle().apply {
                        putCharSequence(matched.remoteInput.resultKey, cleanReply)
                    }
                    RemoteInput.addResultsToIntent(arrayOf(matched.remoteInput), replyIntent, resultsBundle)
                    matched.replyAction.actionIntent.send(context, 0, replyIntent)
                    NotificationReplyOutcome(
                        sent = true,
                        openInstagram = false,
                        replyText = "Ho gaya Boss, ${matched.sender} ko reply bhej diya hai"
                    )
                }.getOrElse {
                    if (matched.packageName == "com.instagram.android") {
                        NotificationReplyOutcome(
                            sent = false,
                            openInstagram = true,
                            replyText = "Instagram me direct reply nahi hai, main Instagram khol rahi hoon"
                        )
                    } else {
                        NotificationReplyOutcome(
                            sent = false,
                            openInstagram = false,
                            replyText = "Boss, ${matched.sender} ko reply bhejne me dikkat aayi, ek baar notification dubara check karein."
                        )
                    }
                }
            }

            if (matched?.packageName == "com.instagram.android" ||
                senderQuery.equals("instagram", ignoreCase = true)
            ) {
                return NotificationReplyOutcome(
                    sent = false,
                    openInstagram = true,
                    replyText = "Instagram me direct reply nahi hai, main Instagram khol rahi hoon"
                )
            }

            if (matched != null) {
                return NotificationReplyOutcome(
                    sent = false,
                    openInstagram = false,
                    replyText = "${matched.appName} ke notification par direct reply action nahi mila."
                )
            }

            return NotificationReplyOutcome(
                sent = false,
                openInstagram = false,
                replyText = "Abhi koi naya notification nahi hai jisko reply bheja ja sake."
            )
        }
    }
}
