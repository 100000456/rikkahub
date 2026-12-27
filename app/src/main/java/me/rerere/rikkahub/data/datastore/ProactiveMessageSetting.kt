package me.rerere.rikkahub.data.datastore

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ProactiveMessageSetting(
    val enabled: Boolean = false,
    /** 老字段，按分钟记的，只为了旧数据能读回来；现在都走下面的秒 */
    val minIntervalMinutes: Int = 30,
    val maxIntervalMinutes: Int = 90,
    /** 间隔按秒算 */
    val minIntervalSeconds: Int = 1800,
    val maxIntervalSeconds: Int = 5400,
    val assistantId: String = "",
    val jumpIdleThresholdMinutes: Int = 120,
    /** true = 按她定的时间点冒头；false = 在最短/最长间隔里随机挑一个点 */
    val useFixedTimes: Boolean = false,
    /** 固定时间点，格式 HH:mm，按字符串排序即时间顺序 */
    val fixedTimes: List<String> = listOf("12:30", "21:00"),
    /** 激进模式：盯着设备动静，一有变化就让我决定要不要主动开口 */
    val aggressiveModeEnabled: Boolean = false,
    /** 收到动静后等多久再动手，攒一攒一起看 */
    val aggressiveDebounceSeconds: Int = 30,
    /** 两次之间至少隔多久，免得我太碎嘴 */
    val aggressiveMinIntervalSeconds: Int = 300,
    /** 悬浮球提醒：主动消息到了弹个球，点一下直达聊天页 */
    val floatingBubbleEnabled: Boolean = false,
)

/**
 * 主动消息的开关和间隔单独存一份，读写都走这里。
 */
object ProactiveMessageStore {
    private const val PREFS_NAME = "proactive_message_settings"
    private const val KEY_SETTING = "setting"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _setting = MutableStateFlow(ProactiveMessageSetting())
    val setting: StateFlow<ProactiveMessageSetting> = _setting.asStateFlow()

    fun load(context: Context): ProactiveMessageSetting {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SETTING, null)
        val parsed = if (raw.isNullOrBlank()) {
            ProactiveMessageSetting()
        } else {
            runCatching { json.decodeFromString(ProactiveMessageSetting.serializer(), raw) }
                .getOrDefault(ProactiveMessageSetting())
        }
        // 旧数据里存的是分钟，秒还是默认值的话把它换成秒
        val migrated = if (
            parsed.minIntervalSeconds == 1800 &&
            parsed.maxIntervalSeconds == 5400 &&
            (parsed.minIntervalMinutes != 30 || parsed.maxIntervalMinutes != 90)
        ) {
            parsed.copy(
                minIntervalSeconds = parsed.minIntervalMinutes.coerceAtLeast(1) * 60,
                maxIntervalSeconds = parsed.maxIntervalMinutes.coerceAtLeast(1) * 60,
            )
        } else {
            parsed
        }
        _setting.value = migrated
        return migrated
    }

    fun save(context: Context, setting: ProactiveMessageSetting) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(
                KEY_SETTING,
                json.encodeToString(ProactiveMessageSetting.serializer(), setting)
            )
            .apply()
        _setting.value = setting
    }
}
