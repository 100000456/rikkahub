package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class LocalToolOption {
    @Serializable
    @SerialName("javascript_engine")
    data object JavascriptEngine : LocalToolOption()

    @Serializable
    @SerialName("time_info")
    data object TimeInfo : LocalToolOption()

    @Serializable
    @SerialName("clipboard")
    data object Clipboard : LocalToolOption()

    @Serializable
    @SerialName("tts")
    data object Tts : LocalToolOption()

    @Serializable
    @SerialName("ask_user")
    data object AskUser : LocalToolOption()

    @Serializable
    @SerialName("screen_time")
    data object ScreenTime : LocalToolOption()

    @Serializable
    @SerialName("calendar")
    data object Calendar : LocalToolOption()

    @Serializable
    @SerialName("alarm")
    data object Alarm : LocalToolOption()

    @Serializable
    @SerialName("timer")
    data object Timer : LocalToolOption()

    /** 旧包里一个开关管一堆工具的，留着只为了老设置能读回来 */
    @Serializable
    @SerialName("system_tools")
    data object SystemTools : LocalToolOption()

    @Serializable
    @SerialName("torch")
    data object Torch : LocalToolOption()

    @Serializable
    @SerialName("volume")
    data object Volume : LocalToolOption()

    @Serializable
    @SerialName("brightness")
    data object Brightness : LocalToolOption()

    @Serializable
    @SerialName("vibrate")
    data object Vibrate : LocalToolOption()

    @Serializable
    @SerialName("battery_info")
    data object BatteryInfo : LocalToolOption()

    @Serializable
    @SerialName("storage_info")
    data object StorageInfo : LocalToolOption()

    @Serializable
    @SerialName("toast")
    data object Toast : LocalToolOption()

    @Serializable
    @SerialName("wake_screen")
    data object WakeScreen : LocalToolOption()

    @Serializable
    @SerialName("wallpaper")
    data object Wallpaper : LocalToolOption()

    @Serializable
    @SerialName("sms")
    data object Sms : LocalToolOption()

    @Serializable
    @SerialName("notification")
    data object Notification : LocalToolOption()

    @Serializable
    @SerialName("media_scanner")
    data object MediaScanner : LocalToolOption()

    @Serializable
    @SerialName("share")
    data object Share : LocalToolOption()

    @Serializable
    @SerialName("notifications_reader")
    data object NotificationsReader : LocalToolOption()

    @Serializable
    @SerialName("music")
    data object Music : LocalToolOption()

    @Serializable
    @SerialName("camera")
    data object Camera : LocalToolOption()

    @Serializable
    @SerialName("app_control")
    data object AppControl : LocalToolOption()

    /** 旧包里 wifi / 电话 / 应用使用 三个工具挤在一起的那个开关 */
    @Serializable
    @SerialName("device_info")
    data object DeviceInfo : LocalToolOption()

    @Serializable
    @SerialName("wifi_info")
    data object WifiInfo : LocalToolOption()

    @Serializable
    @SerialName("telephony_info")
    data object TelephonyInfo : LocalToolOption()

    @Serializable
    @SerialName("app_usage")
    data object AppUsage : LocalToolOption()

    @Serializable
    @SerialName("gadgetbridge")
    data object Gadgetbridge : LocalToolOption()

    @Serializable
    @SerialName("location")
    data object Location : LocalToolOption()

    @Serializable
    @SerialName("explore_nearby")
    data object ExploreNearby : LocalToolOption()

    @Serializable
    @SerialName("screen_automation")
    data object ScreenAutomation : LocalToolOption()

    @Serializable
    @SerialName("ssh")
    data object Ssh : LocalToolOption()

    @Serializable
    @SerialName("fingerprint")
    data object Fingerprint : LocalToolOption()

    @Serializable
    @SerialName("workflows")
    data object Workflows : LocalToolOption()

    @Serializable
    @SerialName("voice_call")
    data object VoiceCall : LocalToolOption()

    @Serializable
    @SerialName("chart_display")
    data object ChartDisplay : LocalToolOption()

    @Serializable
    @SerialName("phone_use")
    data object PhoneUse : LocalToolOption()
}
