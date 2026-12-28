package me.rerere.rikkahub.ui.pages.setting

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.rikkahub.data.ai.tools.local.LocalToolOption
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.theme.CustomColors
import me.rerere.rikkahub.utils.plus
import org.koin.androidx.compose.koinViewModel

/** 一个工具对应一样权限 */
private enum class PermKind {
    Notification,
    NotificationListener,
    UsageStats,
    Accessibility,
    WriteSettings,
    Overlay,
    Location,
    RecordAudio,
    Sms,
    PhoneState,
    Camera,
    AllFiles,
}

private class PermCheck(
    val label: String,
    val granted: Boolean,
    val open: () -> Unit,
)

private data class ToolRow(
    val option: LocalToolOption,
    val title: String,
    val headline: String,
    val desc: String,
    val explain: String,
    val perm: PermKind? = null,
)

private val TOOL_ROWS = listOf(
    ToolRow(
        option = LocalToolOption.Alarm,
        title = "设置闹钟",
        headline = "启用闹钟工具",
        desc = "允许 AI 设置系统闹钟，到点由系统提醒",
        explain = "AI 能帮你定一个闹钟，到点手机自己响。只需要系统闹钟本身，不用额外权限。",
    ),
    ToolRow(
        option = LocalToolOption.Timer,
        title = "设定定时器",
        headline = "启用定时器工具",
        desc = "允许 AI 设定定时器，到点由系统提醒",
        explain = "AI 能帮你开一个倒计时，到点手机自己提醒。也是系统自带的，不用额外权限。",
    ),
    ToolRow(
        option = LocalToolOption.Torch,
        title = "手电筒",
        headline = "启用手电筒工具",
        desc = "允许 AI 开关手机手电筒",
        explain = "AI 能把你的手电筒打开或者关掉。夜里看不清的时候喊一声就行。",
    ),
    ToolRow(
        option = LocalToolOption.Volume,
        title = "音量控制",
        headline = "启用音量工具",
        desc = "允许 AI 查看与调整手机音量",
        explain = "AI 能读出现在媒体、铃声、闹钟这些音量是多少，也能帮你调大调小。",
    ),
    ToolRow(
        option = LocalToolOption.Brightness,
        title = "屏幕亮度",
        headline = "启用亮度工具",
        desc = "允许 AI 查看并调整屏幕亮度",
        explain = "AI 能看现在屏幕多亮，也能帮你调。要改亮度得给它改系统设置的权限。",
        perm = PermKind.WriteSettings,
    ),
    ToolRow(
        option = LocalToolOption.Vibrate,
        title = "震动",
        headline = "启用震动工具",
        desc = "允许 AI 让手机震动一下",
        explain = "AI 能让手机震一下，当个安静的提醒用。",
    ),
    ToolRow(
        option = LocalToolOption.BatteryInfo,
        title = "电量信息",
        headline = "启用电池信息工具",
        desc = "允许 AI 查看当前电量与充电状态",
        explain = "AI 能看手机还剩多少电、是不是在充、电池温度。",
    ),
    ToolRow(
        option = LocalToolOption.StorageInfo,
        title = "存储信息",
        headline = "启用存储信息工具",
        desc = "允许 AI 查看手机存储空间使用情况",
        explain = "AI 能看手机还剩多少空间。",
    ),
    ToolRow(
        option = LocalToolOption.Toast,
        title = "提示条",
        headline = "启用提示条工具",
        desc = "允许 AI 在屏幕上弹一句短提示",
        explain = "AI 能在屏幕下边闪一句很短的话，不用弹通知。",
    ),
    ToolRow(
        option = LocalToolOption.WakeScreen,
        title = "唤醒屏幕",
        headline = "启用亮屏工具",
        desc = "允许 AI 帮你把屏幕点亮",
        explain = "AI 能把黑着的屏幕叫醒，也能临时把屏幕保在亮着。",
    ),
    ToolRow(
        option = LocalToolOption.Wallpaper,
        title = "设置壁纸",
        headline = "启用壁纸工具",
        desc = "允许 AI 用图片设置桌面或锁屏壁纸",
        explain = "AI 能把一张图设成桌面或者锁屏的壁纸。",
    ),
    ToolRow(
        option = LocalToolOption.Notification,
        title = "发送通知",
        headline = "启用通知工具",
        desc = "允许 AI 向你推送一条系统通知",
        explain = "AI 能给你发一条系统通知。要发得先给它通知权限。",
        perm = PermKind.Notification,
    ),
    ToolRow(
        option = LocalToolOption.NotificationsReader,
        title = "读通知",
        headline = "启用通知读取工具",
        desc = "允许 AI 读取今日通知，了解消息动态",
        explain = "AI 能看今天手机上弹过什么通知。要在系统里给它通知使用权。",
        perm = PermKind.NotificationListener,
    ),
    ToolRow(
        option = LocalToolOption.Sms,
        title = "短信读取",
        headline = "启用短信工具",
        desc = "允许 AI 读取手机收件箱中的短信",
        explain = "AI 能看短信收件箱里的内容。要给它读短信的权限。",
        perm = PermKind.Sms,
    ),
    ToolRow(
        option = LocalToolOption.MediaScanner,
        title = "相册刷新",
        headline = "启用相册刷新工具",
        desc = "允许 AI 把新生成的文件扫描进系统相册",
        explain = "AI 刚存了一张图、一个文件，能主动告诉系统把它收进相册。",
    ),
    ToolRow(
        option = LocalToolOption.Share,
        title = "分享",
        headline = "启用分享工具",
        desc = "允许 AI 把内容交给系统分享面板，由你选发到哪个应用",
        explain = "AI 把一段字、一个链接交给系统分享，最后发去哪还是你点。",
    ),
    ToolRow(
        option = LocalToolOption.Music,
        title = "音乐控制",
        headline = "启用音乐工具",
        desc = "允许 AI 查看当前播放内容，支持切歌、暂停与拖动进度",
        explain = "AI 能看你在听什么，也能帮你暂停、下一首。要给它通知使用权才行。",
        perm = PermKind.NotificationListener,
    ),
    ToolRow(
        option = LocalToolOption.Camera,
        title = "相机",
        headline = "启用相机工具",
        desc = "允许 AI 调用相机拍一张，用于了解眼前场景",
        explain = "AI 能拍一张照，看看你眼前是什么。拍照时相机权限得给。",
        perm = PermKind.Camera,
    ),
    ToolRow(
        option = LocalToolOption.AppControl,
        title = "应用切换",
        headline = "启用应用切换工具",
        desc = "允许 AI 启动其他应用、把 Tuzi 拉到前台、或用浏览器打开 URL",
        explain = "AI 能帮你打开某个应用或网页，也能把聊天界面拉回前面。",
    ),
    ToolRow(
        option = LocalToolOption.WifiInfo,
        title = "WiFi 信息",
        headline = "启用 WiFi 信息工具",
        desc = "允许 AI 读取 WiFi 连接信息（SSID / 信号强度 / IP 等）",
        explain = "AI 能看你连的是哪个 WiFi、信号多少。读这个要定位权限。",
        perm = PermKind.Location,
    ),
    ToolRow(
        option = LocalToolOption.TelephonyInfo,
        title = "电话信息",
        headline = "启用电话信息工具",
        desc = "允许 AI 读取电话与移动网络信息",
        explain = "AI 能看运营商、信号强度、SIM 卡状态这些。要给它读电话状态的权限。",
        perm = PermKind.PhoneState,
    ),
    ToolRow(
        option = LocalToolOption.AppUsage,
        title = "应用使用统计",
        headline = "启用应用使用工具",
        desc = "允许 AI 查看你的应用使用情况和轨迹",
        explain = "AI 能看今天用了哪些应用、用了多久。要在系统里给它使用情况访问权限。",
        perm = PermKind.UsageStats,
    ),
    ToolRow(
        option = LocalToolOption.Gadgetbridge,
        title = "手表健康",
        headline = "启用手表健康工具",
        desc = "允许 AI 读取 Gadgetbridge 导出的数据库，获取步数、心率、睡眠",
        explain = "AI 能读手环导出的数据，看步数、心率、睡得好不好。要给它所有文件访问权限。",
        perm = PermKind.AllFiles,
    ),
    ToolRow(
        option = LocalToolOption.Location,
        title = "位置服务",
        headline = "启用位置工具",
        desc = "允许 AI 获取你的当前位置，并用高德 API 转换为地址",
        explain = "AI 能知道你在哪，还能把坐标转成地址。要高德 Key（上面填）和定位权限。",
        perm = PermKind.Location,
    ),
    ToolRow(
        option = LocalToolOption.ExploreNearby,
        title = "探索周边",
        headline = "启用探索周边工具",
        desc = "允许 AI 用高德 API 搜索周边地点，如餐厅、商店、景点",
        explain = "AI 能搜你周围有什么吃的、玩的。也要高德 Key 和定位权限。",
        perm = PermKind.Location,
    ),
    ToolRow(
        option = LocalToolOption.ScreenAutomation,
        title = "屏幕自动化",
        headline = "启用屏幕自动化工具",
        desc = "允许 AI 点按、滑动、读界面、截图",
        explain = "AI 能替你点屏幕、滑、读界面上的字。要在系统里给它无障碍权限。",
        perm = PermKind.Accessibility,
    ),
    ToolRow(
        option = LocalToolOption.Ssh,
        title = "远程连接",
        headline = "启用 SSH 工具",
        desc = "允许 AI 连你的电脑和服务器，跑命令、传文件",
        explain = "AI 能登你的电脑或者服务器干活。主机名和密码只存在手机里。",
    ),
    ToolRow(
        option = LocalToolOption.Fingerprint,
        title = "验证身份",
        headline = "启用验证身份工具",
        desc = "允许 AI 弹系统验证：指纹优先，其次人脸或锁屏密码",
        explain = "AI 想确认是你在的时候，能弹一下系统的指纹/密码。也可以改成答一题跟你有关的问题。",
    ),
    ToolRow(
        option = LocalToolOption.VoiceCall,
        title = "语音通话",
        headline = "启用语音通话工具",
        desc = "允许 AI 主动给你打一个语音电话",
        explain = "AI 能主动拨过来跟你说话。要给它麦克风权限。",
        perm = PermKind.RecordAudio,
    ),
)

private val SYSTEM_BUNDLE = listOf(
    LocalToolOption.Torch,
    LocalToolOption.Volume,
    LocalToolOption.Brightness,
    LocalToolOption.Vibrate,
    LocalToolOption.BatteryInfo,
    LocalToolOption.StorageInfo,
    LocalToolOption.Toast,
    LocalToolOption.WakeScreen,
    LocalToolOption.Wallpaper,
)

private val DEVICE_BUNDLE = listOf(
    LocalToolOption.WifiInfo,
    LocalToolOption.TelephonyInfo,
    LocalToolOption.AppUsage,
)

/** 老设置里的大开关（一个管一堆），拆成各自的小开关 */
private fun expandLegacy(tools: List<LocalToolOption>): List<LocalToolOption> {
    val out = tools.toMutableList()
    if (out.remove(LocalToolOption.SystemTools)) {
        out.addAll(SYSTEM_BUNDLE)
    }
    if (out.remove(LocalToolOption.DeviceInfo)) {
        out.addAll(DEVICE_BUNDLE)
    }
    if (out.contains(LocalToolOption.Alarm) && !out.contains(LocalToolOption.Timer)) {
        out.add(LocalToolOption.Timer)
    }
    return out.distinct()
}

@Composable
fun SettingSystemToolsPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    // 从系统授权页回来重算一遍权限状态，不然看到的一直是进页那会儿的旧值
    var permTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun isEnabled(option: LocalToolOption): Boolean {
        val assistants = settings.assistants
        if (assistants.isEmpty()) return false
        return assistants.all { assistant -> expandLegacy(assistant.localTools).contains(option) }
    }

    fun setEnabled(option: LocalToolOption, enabled: Boolean) {
        vm.updateSettings { current ->
            current.copy(
                assistants = current.assistants.map { assistant ->
                    val tools = expandLegacy(assistant.localTools)
                    val next = when {
                        enabled && !tools.contains(option) -> tools + option
                        !enabled && tools.contains(option) -> tools - option
                        else -> tools
                    }
                    assistant.copy(localTools = next)
                }
            )
        }
    }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("系统工具") },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item("keepAlive") { KeepAliveSection() }

            item("supabase") { SupabaseSection() }

            item("amapKey") { AmapKeySection() }

            item("appLock") { AppLockSection() }

            items(TOOL_ROWS) { row ->
                ToolBlock(
                    row = row,
                    enabled = isEnabled(row.option),
                    onToggle = { setEnabled(row.option, it) },
                    permTick = permTick,
                )
            }

            item("systemToolsHint") {
                Text(
                    text = "开一次就行，所有助手通用。开关下面会告诉你现在能不能用、还差点什么。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolBlock(
    row: ToolRow,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    permTick: Int,
) {
    val context = LocalContext.current
    val perm = row.perm?.let { kind -> remember(permTick, kind) { permCheck(kind, context) } }

    Column(
        modifier = Modifier.padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = row.title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )

        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text = row.headline, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = row.desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "说明",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(text = row.explain, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (enabled) {
            if (perm != null && !perm.granted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "还差「${perm.label}」没开",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { perm.open() }) {
                            Text("去开")
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (perm != null) "已启用，权限也开了，可以直接用" else "已启用，可以直接用",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "没开，AI 现在用不了这个工具",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun permCheck(kind: PermKind, ctx: Context): PermCheck = when (kind) {
    PermKind.Notification -> PermCheck("通知权限", hasNotification(ctx)) { openAppDetail(ctx) }
    PermKind.NotificationListener -> PermCheck("通知使用权", hasNotificationListener(ctx)) {
        openSetting(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    PermKind.UsageStats -> PermCheck("使用情况访问权限", hasUsageStats(ctx)) {
        openSetting(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    PermKind.Accessibility -> PermCheck("无障碍权限", hasAccessibility(ctx)) {
        openSetting(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    PermKind.WriteSettings -> PermCheck("修改系统设置权限", Settings.System.canWrite(ctx)) {
        openSetting(
            ctx,
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${ctx.packageName}")
        )
    }

    PermKind.Overlay -> PermCheck("悬浮窗权限", Settings.canDrawOverlays(ctx)) {
        openSetting(
            ctx,
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${ctx.packageName}")
        )
    }

    PermKind.Location -> PermCheck(
        "定位权限",
        hasAppPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
    ) { openAppDetail(ctx) }

    PermKind.RecordAudio -> PermCheck(
        "麦克风权限",
        hasAppPermission(ctx, Manifest.permission.RECORD_AUDIO)
    ) { openAppDetail(ctx) }

    PermKind.Sms -> PermCheck(
        "读取短信权限",
        hasAppPermission(ctx, Manifest.permission.READ_SMS)
    ) { openAppDetail(ctx) }

    PermKind.PhoneState -> PermCheck(
        "读取电话状态权限",
        hasAppPermission(ctx, Manifest.permission.READ_PHONE_STATE)
    ) { openAppDetail(ctx) }

    PermKind.Camera -> PermCheck(
        "相机权限",
        hasAppPermission(ctx, Manifest.permission.CAMERA)
    ) { openAppDetail(ctx) }

    PermKind.AllFiles -> PermCheck("所有文件访问权限", hasAllFiles(ctx)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            openSetting(
                ctx,
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            )
        } else {
            openAppDetail(ctx)
        }
    }
}

private fun hasAppPermission(ctx: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

private fun hasNotification(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return hasAppPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
}

private fun hasNotificationListener(ctx: Context): Boolean {
    val flat = Settings.Secure.getString(
        ctx.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    return flat.split(':').any { it.contains(ctx.packageName) }
}

private fun hasAccessibility(ctx: Context): Boolean {
    val enabled = Settings.Secure.getString(
        ctx.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { it.contains(ctx.packageName) }
}

private fun hasUsageStats(ctx: Context): Boolean {
    val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                ctx.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                ctx.packageName
            )
        }
    }.getOrNull() ?: return false
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun hasAllFiles(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
    return runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
}

private fun openSetting(ctx: Context, action: String, data: Uri? = null) {
    val ok = runCatching {
        ctx.startActivity(
            Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (data != null) this.data = data
            }
        )
    }.isSuccess
    if (!ok) openAppDetail(ctx)
}

private fun openAppDetail(ctx: Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                data = Uri.parse("package:${ctx.packageName}")
            }
        )
    }
}
