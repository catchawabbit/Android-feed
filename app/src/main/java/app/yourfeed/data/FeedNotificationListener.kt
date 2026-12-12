package app.yourfeed.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An unread conversation, taken from a chat app's notification. */
data class ChatMessage(
    val key: String,
    val pkg: String,
    val sender: String,
    val text: String,
    val time: Long,
    val count: Int,
    val avatar: Bitmap?,
    val contentIntent: PendingIntent?,
)

/**
 * Reads notifications from chat apps (Messages, WhatsApp, Telegram, Signal and any app that marks
 * its notifications as messages). A message disappears from the feed when its notification goes,
 * so the feed only shows what is still unread. Also gives [MediaSource] access to media sessions.
 */
class FeedNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        connected = this
        publish()
        MediaSource.start(this)
    }

    override fun onListenerDisconnected() {
        if (connected === this) connected = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (isChat(sbn)) publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (isChat(sbn)) publish()
    }

    private fun publish() {
        val active = try {
            activeNotifications.orEmpty()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not read notifications", e)
            return
        }
        _messages.value = active
            .filter { isChat(it) }
            .mapNotNull { toMessage(this, it) }
            .sortedByDescending { it.time }
    }

    companion object {
        private const val TAG = "YourFeedNotifications"

        @Volatile
        private var connected: FeedNotificationListener? = null

        private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
        val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

        /** Re-reads notifications, e.g. when the feed opens. */
        fun refresh() {
            connected?.publish()
        }

        private fun isChat(sbn: StatusBarNotification): Boolean {
            val n = sbn.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return false
            return sbn.packageName in Pkg.messaging || n.category == Notification.CATEGORY_MESSAGE
        }

        private fun toMessage(context: Context, sbn: StatusBarNotification): ChatMessage? {
            val n = sbn.notification
            val extras = n.extras
            val conversation = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val sender = conversation ?: title ?: return null

            @Suppress("DEPRECATION")
            val history: Array<Parcelable>? = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val lastBundle = history?.lastOrNull() as? android.os.Bundle
            val text = lastBundle?.getCharSequence("text")?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: ""
            // In group chats, show who wrote the last message.
            val lastSender = lastBundle?.getCharSequence("sender")?.toString()
            val line = if (conversation != null && lastSender != null && lastSender != conversation) "$lastSender: $text" else text

            val avatar = runCatching {
                n.getLargeIcon()?.loadDrawable(context)?.toBitmap(96, 96)
            }.getOrNull()
            return ChatMessage(
                key = sbn.key,
                pkg = sbn.packageName,
                sender = sender,
                text = line,
                time = if (n.`when` > 0) n.`when` else sbn.postTime,
                count = history?.size ?: n.number.coerceAtLeast(1),
                avatar = avatar,
                contentIntent = n.contentIntent,
            )
        }
    }
}
