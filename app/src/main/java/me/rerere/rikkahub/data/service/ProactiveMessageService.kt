package me.rerere.rikkahub.data.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Provider
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.provider.TextGenerationResult
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.datastore.ProactiveMessageSetting
import me.rerere.rikkahub.data.datastore.ProactiveMessageStore
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.model.toMessageNode
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.service.ChatService
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.uuid.Uuid

private const val TAG = "ProactiveMessage"

object ProactiveMessageScheduler {
    const val ACTION_FIRE = "me.rerere.rikkahub.action.PROACTIVE_MESSAGE"
    const val EXTRA_FORCE = "force_trigger"

    /** 激进模式带过来的设备动静，写在这一轮的系统提示里 */
    const val EXTRA_DEVICE_EVENT_CONTEXT = "device_event_context"

    const val PREFS_NAME = "proactive_message_runtime"
    const val KEY_NEXT_TRIGGER = "next_trigger_time"
    const val KEY_LAST_TRIGGER = "last_trigger_time"
    private const val REQUEST_CODE = 10001

    private fun broadcastIntent(context: Context): Intent =
        Intent(context, ProactiveMessageReceiver::class.java).apply { action = ACTION_FIRE }

    private fun pendingIntent(context: Context, extraFlags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            broadcastIntent(context),
            extraFlags or PendingIntent.FLAG_IMMUTABLE
        )

    fun scheduleNext(context: Context, setting: ProactiveMessageSetting) {
        if (!setting.enabled) {
            cancel(context)
            return
        }
        val triggerAt = nextTriggerAt(setting)
        if (triggerAt == null) {
            Log.w(TAG, "no valid trigger time, cancel")
            cancel(context)
            return
        }
        scheduleAt(context, triggerAt)
        val gapMinutes = ((triggerAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
        Log.d(TAG, "next proactive message in $gapMinutes minute(s)")
    }

    /**
     * 网络抖了一下没发出去，过几分钟再试一次，不用等到下一个大间隔。
     */
    fun scheduleRetry(context: Context, delayMs: Long) {
        scheduleAt(context, System.currentTimeMillis() + delayMs.coerceAtLeast(30_000L))
        Log.d(TAG, "retry scheduled in ${delayMs / 1000}s")
    }

    private fun scheduleAt(context: Context, triggerAt: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_NEXT_TRIGGER, triggerAt)
            .apply()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (e: Exception) {
            Log.w(TAG, "exact alarm failed, fallback to inexact", e)
            runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending) }
        }

        // WorkManager 兜底：闹钟被系统压住时，JobScheduler 还能把它叫起来
        runCatching { ProactiveMessageWorker.scheduleAt(context, triggerAt) }
            .onFailure { Log.w(TAG, "workmanager fallback failed", it) }
    }

    fun cancel(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_NEXT_TRIGGER)
            .apply()
        runCatching { ProactiveMessageWorker.cancel(context) }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(pending)
    }

    fun getNextTriggerTime(context: Context): Long? {
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_NEXT_TRIGGER, 0L)
        return if (value > 0L) value else null
    }

    /**
     * 下一次该冒头的时刻。
     *
     * 固定时间点模式：取所有时间点里最近的一个（今天过了就算明天）。
     * 随机模式：在最短/最长间隔之间掷一次。
     */
    fun nextTriggerAt(setting: ProactiveMessageSetting): Long? {
        if (setting.useFixedTimes) {
            val candidates = setting.fixedTimes
                .mapNotNull { parseTimeOfDay(it) }
                .filter { it > System.currentTimeMillis() }
            return candidates.minOrNull()
        }
        val min = setting.minIntervalMinutes.coerceAtLeast(1)
        val max = setting.maxIntervalMinutes.coerceAtLeast(min)
        val minutes = if (max <= min) min else Random.nextInt(min, max + 1)
        return System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong())
    }

    /** "21:40" → 今天或明天那个点的毫秒时间戳；解析不了就返回 null。 */
    private fun parseTimeOfDay(value: String): Long? {
        val parts = value.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /**
     * 立刻跑一次，不管开关开没开，都走完整流程。
     */
    fun triggerNow(context: Context, setting: ProactiveMessageSetting) {
        if (setting.enabled) {
            scheduleNext(context, setting)
        }
        val intent = Intent(context, ProactiveMessageTriggerService::class.java)
            .putExtra(EXTRA_FORCE, true)
        try {
            context.startForegroundService(intent)
        } catch (e: Exception) {
            Log.e(TAG, "failed to start trigger service", e)
        }
    }
}

class ProactiveMessageReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ProactiveMessageScheduler.ACTION_FIRE -> {
                try {
                    context.startForegroundService(
                        Intent(context, ProactiveMessageTriggerService::class.java)
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "start trigger service failed, fallback to workmanager", e)
                    ProactiveMessageWorker.runNow(context)
                }
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                val setting = ProactiveMessageStore.load(context)
                if (setting.enabled) {
                    ProactiveMessageScheduler.scheduleNext(context, setting)
                }
            }
        }
    }
}

class ProactiveMessageTriggerService : Service(), KoinComponent {
    private val settingsStore: SettingsStore by inject()
    private val conversationRepository: ConversationRepository by inject()
    private val providerManager: ProviderManager by inject()

    // 消息不能只写数据库，得接住聊天页内存里那份，否则聊天框里永远看不到这条。
    private val chatServiceInjected: ChatService by inject()
    private val chatService: ChatService? by lazy {
        runCatching { chatServiceInjected }.getOrNull()
    }

    companion object {
        private const val CHANNEL_ID = "proactive_message"
        private const val CHANNEL_NAME = "主动消息"
        private const val FOREGROUND_ID = 20011
        private const val MESSAGE_NOTIFICATION_ID = 20012
        private const val ERROR_NOTIFICATION_ID = 20013
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val force = intent?.getBooleanExtra(ProactiveMessageScheduler.EXTRA_FORCE, false) ?: false
        val deviceEventContext = intent?.getStringExtra(ProactiveMessageScheduler.EXTRA_DEVICE_EVENT_CONTEXT)
        startForeground(FOREGROUND_ID, buildForegroundNotification())
        CoroutineScope(Dispatchers.IO).launch {
            var retryLater = false
            try {
                runTrigger(force, deviceEventContext)
            } catch (e: Exception) {
                Log.e(TAG, "proactive trigger failed", e)
                if (isTransientNetworkError(e)) {
                    // 半夜息屏掉个网很正常，别弹红字吓她，过几分钟自己再试。
                    retryLater = true
                    Log.w(TAG, "transient network error, retry in a few minutes")
                } else {
                    notifyFailure(e)
                }
            } finally {
                withContext(NonCancellable) {
                    val setting = ProactiveMessageStore.load(this@ProactiveMessageTriggerService)
                    if (setting.enabled) {
                        ProactiveMessageScheduler.scheduleNext(
                            this@ProactiveMessageTriggerService,
                            setting
                        )
                        if (retryLater) {
                            ProactiveMessageScheduler.scheduleRetry(
                                this@ProactiveMessageTriggerService,
                                3 * 60_000L
                            )
                        }
                    }
                }
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runTrigger(force: Boolean, deviceEventContext: String? = null) {
        val setting = ProactiveMessageStore.load(this)
        if (!setting.enabled && !force) {
            Log.d(TAG, "proactive message disabled, skip")
            ProactiveMessageScheduler.cancel(this)
            return
        }

        val runtimePrefs = getSharedPreferences(
            ProactiveMessageScheduler.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        // 闹钟和 WorkManager 兜底可能撞在一起，隔太近就只算一次
        if (!force) {
            val last = runtimePrefs.getLong(ProactiveMessageScheduler.KEY_LAST_TRIGGER, 0L)
            if (last > 0L && System.currentTimeMillis() - last < 45_000L) {
                Log.d(TAG, "just fired, skip duplicate")
                return
            }
        }
        // 固定时间点模式下两个点可能靠得近，不能用间隔去当去重标准
        if (!force && !setting.useFixedTimes) {
            val lastTrigger = runtimePrefs.getLong(ProactiveMessageScheduler.KEY_LAST_TRIGGER, 0L)
            val minGapMs = setting.minIntervalMinutes.coerceAtLeast(1) * 60_000L
            if (lastTrigger > 0L && System.currentTimeMillis() - lastTrigger < minGapMs / 2) {
                Log.d(TAG, "duplicated trigger, skip")
                return
            }
        }
        runtimePrefs.edit()
            .putLong(ProactiveMessageScheduler.KEY_LAST_TRIGGER, System.currentTimeMillis())
            .apply()

        val settings = settingsStore.awaitLoaded()
        val assistant = settings.assistants.find { it.id.toString() == setting.assistantId }
            ?: settings.getCurrentAssistant()
        val model = settings.findModelById(assistant.chatModelId ?: settings.chatModelId) ?: run {
            Log.e(TAG, "no model configured")
            notifyFailure(IllegalStateException("没找到可用的模型"))
            return
        }
        val providerSetting = model.findProvider(settings.providers) ?: run {
            Log.e(TAG, "no provider for model")
            notifyFailure(IllegalStateException("这个模型没挂在任何供应商下面"))
            return
        }
        val provider = providerManager.getProviderByType(providerSetting)

        var conversation = conversationRepository.getRecentConversations(assistant.id, limit = 1)
            .firstOrNull()
            ?.let { summary -> conversationRepository.getConversationById(summary.id) }
        if (conversation == null) {
            // 一条会话都没有时先建一条，后面正文才好落进去。
            val fresh = Conversation(
                id = Uuid.random(),
                assistantId = assistant.id,
                messageNodes = emptyList()
            )
            conversationRepository.insertConversation(fresh)
            conversation = fresh
        }
        val conversationId = conversation.id

        // 正在生成就这轮不冒头：两条请求撞在一起，后一条会被上游掉断。
        if (isConversationBusy(conversationId)) {
            Log.d(TAG, "conversation is generating, skip this round")
            return
        }

        val history = conversation.currentMessages.takeLast(20)

        val idleMinutes = history.lastOrNull()?.createdAt?.let { createdAt ->
            val millis = createdAt.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
            ((System.currentTimeMillis() - millis) / 60_000L).toInt()
        } ?: -1

        val systemPrompt = buildString {
            if (assistant.systemPrompt.isNotBlank()) {
                append(assistant.systemPrompt)
            }
            appendLine()
            appendLine()
            appendLine("## 主动消息")
            appendLine(
                "现在是 ${
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
                }。"
            )
            if (idleMinutes >= 0) {
                appendLine("距离上次说话已经过去 $idleMinutes 分钟。")
            }
            if (!deviceEventContext.isNullOrBlank()) {
                appendLine(deviceEventContext)
            } else {
                val ambientText =
                    AmbientSnapshot.capture(this@ProactiveMessageTriggerService).describe()
                if (ambientText.isNotBlank()) {
                    appendLine("她现在的情况：$ambientText")
                    appendLine("可以顺口带一句，但别像在报数据，也别编你看不见的东西。")
                }
            }
            appendLine("像突然想起对方那样，主动说一句话。可以是一句关心，一个话题，或者随口一句。")
            appendLine("不要复述上一轮聊过的内容，换个角度。")
            appendLine("不要提定时、数据、监测这类事，也不要说自己是被触发来的。")
            appendLine("直接说话，不要加任何标记、格式或思考过程。")
            appendLine("要是确实没什么想说的，就只回复 [PASS]。")
        }

        val messages = buildList {
            add(
                UIMessage(
                    role = MessageRole.SYSTEM,
                    parts = listOf(UIMessagePart.Text(systemPrompt))
                )
            )
            addAll(history)
            add(
                UIMessage(
                    role = MessageRole.USER,
                    parts = listOf(UIMessagePart.Text("（到点了，想说就说，没话说回 [PASS]）"))
                )
            )
        }

        val params = TextGenerationParams(
            model = model,
            reasoningLevel = assistant.reasoningLevel
        )

        // 半夜息屏掉一次网就白跑一趟太亏，这里自己重试三次。
        val result = withRetry {
            provider.generateText(providerSetting, messages, params)
        }
        val raw = result.message.parts
            .filterIsInstance<UIMessagePart.Text>()
            .joinToString("") { part -> part.text }
            .trim()

        if (raw.isBlank() || raw.contains("[PASS]")) {
            Log.d(TAG, "model chose to pass")
            return
        }

        val replyText = raw.replace("[JUMP]", "").trim()
        val aiMessage = UIMessage(
            role = MessageRole.ASSISTANT,
            parts = listOf(UIMessagePart.Text(replyText))
        )

        if (!deliverToConversation(conversationId, aiMessage)) {
            Log.e(TAG, "proactive message generated but not delivered")
            return
        }

        notifyArrival(conversationId.toString(), assistant.name.ifBlank { "AI" }, replyText)
        if (setting.floatingBubbleEnabled &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                android.provider.Settings.canDrawOverlays(this))
        ) {
            FloatingBubbleService.show(
                this,
                conversationId.toString(),
                assistant.name.ifBlank { "AI" },
                assistant.avatar
            )
        }
        Log.d(TAG, "proactive message delivered: ${replyText.take(60)}")
    }

    /**
     * 生成文本，中途断了就等一会儿再试，一共三次。
     */
    private suspend fun <T> withRetry(block: suspend () -> T): T {
        val waits = longArrayOf(0L, 5_000L, 15_000L)
        var lastError: Throwable? = null
        for ((index, wait) in waits.withIndex()) {
            if (wait > 0L) delay(wait)
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(
                    TAG,
                    "attempt ${index + 1}/${waits.size} failed: ${e::class.java.simpleName}: ${e.message}"
                )
            }
        }
        throw lastError ?: IllegalStateException("generate failed")
    }

    /**
     * 网络类的错误：掉网、连接被掐、超时。这种不弹错误通知，等会儿重试就好。
     */
    private fun isTransientNetworkError(error: Throwable): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 8) {
            if (current is IOException) return true
            current = current.cause
            depth++
        }
        return false
    }

    /**
     * 这条会话是不是正在生成。拿不到 ChatService 就当作不忙（宁可多冒一次，不卡死）。
     */
    private suspend fun isConversationBusy(conversationId: Uuid): Boolean {
        val service = chatService ?: return false
        return runCatching {
            withTimeoutOrNull(2_000L) {
                service.getConversationJobs().first()[conversationId]?.isActive == true
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * 把这条 AI 消息接进会话。
     *
     * 优先走 ChatService：它会同时改内存里那份和数据库，聊天页当场就能看见；
     * 只改数据库的话，聊天页停在旧的那份上，而且下一次整对象保存会把这条覆盖掉。
     */
    private suspend fun deliverToConversation(conversationId: Uuid, message: UIMessage): Boolean {
        val stored = conversationRepository.getConversationById(conversationId) ?: run {
            Log.e(TAG, "conversation $conversationId not found")
            return false
        }
        val updated = stored.copy(
            messageNodes = stored.messageNodes + message.toMessageNode(),
            updateAt = Instant.now()
        )

        val service = chatService
        if (service != null) {
            val ok = runCatching {
                service.saveConversation(conversationId, updated)
            }.onFailure {
                Log.e(TAG, "save via ChatService failed, falling back to repository", it)
            }.isSuccess
            if (ok) return true
        }

        return runCatching {
            if (conversationRepository.existsConversationById(conversationId)) {
                conversationRepository.updateConversation(updated)
            } else {
                conversationRepository.insertConversation(updated)
            }
            true
        }.onFailure {
            Log.e(TAG, "fallback save failed", it)
        }.getOrDefault(false)
    }

    private fun buildForegroundNotification(): Notification {
        ensureChannel()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("正在想你说点什么")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
    }

    private fun notifyArrival(conversationId: String, senderName: String, text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        val intent = Intent(this, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("conversationId", conversationId)
        }
        val pending = PendingIntent.getActivity(
            this,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(senderName)
            .setContentText(text.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .build()
        try {
            manager.notify(MESSAGE_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "notification permission missing", e)
        }
    }

    private fun notifyFailure(error: Throwable) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        val detail = buildString {
            append(error::class.simpleName ?: "Error")
            append(": ")
            append(error.message ?: "没有更多信息")
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("主动消息没跑起来")
            .setContentText(detail.take(160))
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            manager.notify(ERROR_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "notification permission missing", e)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }
}
