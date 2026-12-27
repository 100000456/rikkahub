package me.rerere.rikkahub.data.ai.tools.local

import android.content.Context
import me.rerere.ai.core.Tool
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.event.AppEventBus
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.phoneuse.PhoneUseManager
import me.rerere.rikkahub.phoneuse.isFloatingChatWindowOn
import me.rerere.rikkahub.phoneuse.isPhoneUseCheckedInSystem
import me.rerere.tts.provider.TTSManager

class LocalTools(
    private val context: Context,
    private val eventBus: AppEventBus,
    private val ttsManager: TTSManager,
    private val settingsStore: SettingsStore,
    private val phoneUseManager: PhoneUseManager,
    private val filesManager: FilesManager,
) {
    val javascriptTool by lazy { buildJavascriptTool() }

    val timeTool by lazy { buildTimeInfoTool() }

    val clipboardTool by lazy { buildClipboardTool(context) }

    val ttsTool by lazy { buildTextToSpeechTool(eventBus, ttsManager, settingsStore) }

    val askUserTool by lazy { buildAskUserTool() }

    val screenTimeTool by lazy { buildScreenTimeTool(context, eventBus) }

    val calendarQueryTool by lazy { buildCalendarQueryTool(context) }

    val calendarCreateTool by lazy { buildCalendarCreateTool(context) }

    val alarmTool by lazy { buildAlarmTool(context) }

    val timerTool by lazy { buildTimerTool(context) }

    val torchTool by lazy { buildTorchTool(context) }

    val getVolumeTool by lazy { buildGetVolumeTool(context) }

    val setVolumeTool by lazy { buildSetVolumeTool(context) }

    val getBrightnessTool by lazy { buildGetBrightnessTool(context) }

    val setBrightnessTool by lazy { buildSetBrightnessTool(context) }

    val vibrateTool by lazy { buildVibrateTool(context) }

    val batteryTool by lazy { buildBatteryTool(context) }

    val storageInfoTool by lazy { buildStorageInfoTool(context) }

    val toastTool by lazy { buildToastTool(context) }

    val wakeScreenTool by lazy { buildWakeScreenTool(context) }

    val smsTool by lazy { buildSmsTool(context) }

    val notificationPostTool by lazy { buildNotificationPostTool(context) }

    val mediaScannerTool by lazy { buildMediaScannerTool(context) }

    val shareTool by lazy { buildShareTool(context) }

    val notificationsTool by lazy { buildNotificationsTool(context) }

    val musicTool by lazy { buildMusicTool(context) }

    val cameraTool by lazy { buildCameraTool(context) }

    val appSwitchTool by lazy { buildAppSwitchTool(context) }

    val appUsageTool by lazy { buildAppUsageTool(context) }

    val wifiInfoTool by lazy { buildWifiInfoTool(context) }

    val telephonyInfoTool by lazy { buildTelephonyInfoTool(context) }

    val gadgetbridgeTool by lazy { buildGadgetbridgeTool(context) }

    val locationTool by lazy { buildLocationTool(context) }

    val exploreNearbyTool by lazy { buildExploreNearbyTool(context) }

    val avatarTool by lazy { buildAvatarTool(context, settingsStore) }

    val voiceCallTool by lazy { buildVoiceCallTool(eventBus) }

    private val sshHostRepository by lazy {
        me.rerere.rikkahub.data.repository.SshHostRepository(context)
    }

    val chartDisplayTool by lazy { buildChartDisplayTool() }

    val phoneUseTool by lazy {
        buildPhoneUseTool(
            ownPackageName = context.packageName,
            manager = phoneUseManager,
            isFloatingWindowOn = { isFloatingChatWindowOn(context, settingsStore.settingsFlow.value) },
            isCheckedInSystem = { isPhoneUseCheckedInSystem(context) },
            saveScreenshot = { bytes ->
                filesManager.createChatFilesByByteArrays(
                    byteArrays = listOf(bytes),
                    displayName = "screenshot.jpg",
                    mimeType = "image/jpeg",
                ).first().toString()
            },
        )
    }

    fun getTools(options: List<LocalToolOption>): List<Tool> {
        val tools = mutableListOf<Tool>()
        if (options.contains(LocalToolOption.JavascriptEngine)) {
            tools.add(javascriptTool)
        }
        if (options.contains(LocalToolOption.TimeInfo)) {
            tools.add(timeTool)
        }
        if (options.contains(LocalToolOption.Clipboard)) {
            tools.add(clipboardTool)
        }
        if (options.contains(LocalToolOption.Tts)) {
            tools.add(ttsTool)
        }
        if (options.contains(LocalToolOption.AskUser)) {
            tools.add(askUserTool)
        }
        if (options.contains(LocalToolOption.ScreenTime)) {
            tools.add(screenTimeTool)
        }
        if (options.contains(LocalToolOption.Calendar)) {
            tools.add(calendarQueryTool)
            tools.add(calendarCreateTool)
        }
        if (options.contains(LocalToolOption.Alarm)) {
            tools.add(alarmTool)
        }
        // 旧的 Alarm 开关一并管着定时器，老设置有 Alarm 的照样能用定时器
        if (options.contains(LocalToolOption.Timer) || options.contains(LocalToolOption.Alarm)) {
            tools.add(timerTool)
        }

        // 旧的 SystemTools / DeviceInfo 两个大开关，拆成了下面这些小开关；
        // 老设置里还留着大开关的，当成全开。
        val sysLegacy = options.contains(LocalToolOption.SystemTools)
        if (sysLegacy || options.contains(LocalToolOption.Torch)) {
            tools.add(torchTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.Volume)) {
            tools.add(getVolumeTool)
            tools.add(setVolumeTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.Brightness)) {
            tools.add(getBrightnessTool)
            tools.add(setBrightnessTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.Vibrate)) {
            tools.add(vibrateTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.BatteryInfo)) {
            tools.add(batteryTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.StorageInfo)) {
            tools.add(storageInfoTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.Toast)) {
            tools.add(toastTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.WakeScreen)) {
            tools.add(wakeScreenTool)
        }
        if (sysLegacy || options.contains(LocalToolOption.Wallpaper)) {
            tools.add(buildSetWallpaperTool(context))
        }

        if (options.contains(LocalToolOption.Sms)) {
            tools.add(smsTool)
        }
        if (options.contains(LocalToolOption.Notification)) {
            tools.add(notificationPostTool)
        }
        if (options.contains(LocalToolOption.MediaScanner)) {
            tools.add(mediaScannerTool)
        }
        if (options.contains(LocalToolOption.Share)) {
            tools.add(shareTool)
        }
        if (options.contains(LocalToolOption.NotificationsReader)) {
            tools.add(notificationsTool)
        }
        if (options.contains(LocalToolOption.Music)) {
            tools.add(musicTool)
        }
        if (options.contains(LocalToolOption.Camera)) {
            tools.add(cameraTool)
        }
        if (options.contains(LocalToolOption.AppControl)) {
            tools.add(appSwitchTool)
        }
        val deviceLegacy = options.contains(LocalToolOption.DeviceInfo)
        if (deviceLegacy || options.contains(LocalToolOption.WifiInfo)) {
            tools.add(wifiInfoTool)
        }
        if (deviceLegacy || options.contains(LocalToolOption.TelephonyInfo)) {
            tools.add(telephonyInfoTool)
        }
        if (deviceLegacy || options.contains(LocalToolOption.AppUsage)) {
            tools.add(appUsageTool)
        }
        if (options.contains(LocalToolOption.Gadgetbridge)) {
            tools.add(gadgetbridgeTool)
        }
        if (options.contains(LocalToolOption.Location)) {
            tools.add(locationTool)
        }
        if (options.contains(LocalToolOption.ExploreNearby)) {
            tools.add(exploreNearbyTool)
        }
        if (options.contains(LocalToolOption.VoiceCall)) {
            tools.add(voiceCallTool)
        }
        if (options.contains(LocalToolOption.Workflows)) {
            val known = tools.map { it.name }
            tools.addAll(
                me.rerere.rikkahub.workflow.tools.buildWorkflowToolsForLocal(
                    repository = org.koin.java.KoinJavaComponent.getKoin()
                        .get<me.rerere.rikkahub.workflow.repository.WorkflowRepository>(),
                    engine = org.koin.java.KoinJavaComponent.getKoin()
                        .get<me.rerere.rikkahub.workflow.execution.WorkflowEngine>(),
                    knownToolNamesProvider = { known },
                )
            )
        }
        if (options.contains(LocalToolOption.ScreenAutomation)) {
            tools.add(tapTool())
            tools.add(longPressTool())
            tools.add(swipeTool())
            tools.add(readWindowTreeTool())
            tools.add(findNodeTool())
            tools.add(clickNodeTool())
            tools.add(setTextTool())
            tools.add(scrollTool())
            tools.add(globalActionTool())
            tools.add(takeScreenshotTool(context))
        }

        if (options.contains(LocalToolOption.Ssh)) {
            tools.add(sshExecTool(context))
            tools.add(saveSshHostTool(sshHostRepository))
            tools.add(listSshHostsTool(sshHostRepository))
            tools.add(deleteSshHostTool(sshHostRepository))
            tools.add(sshExecSavedTool(context, sshHostRepository))
            tools.add(sshUploadTool(context, sshHostRepository))
            tools.add(sshDownloadTool(context, sshHostRepository))
            tools.add(forgetSshHostKeyTool(context))
        }

        if (options.contains(LocalToolOption.Fingerprint)) {
            val verifyBuffer = me.rerere.rikkahub.ui.activity.BiometricPromptActivity.buffer
            val identityStore = IdentityQuestionStore(context)
            tools.add(fingerprintTool(context, verifyBuffer))
            tools.add(saveIdentityAnswerTool(identityStore))
            tools.add(listIdentityQuestionsTool(identityStore))
            tools.add(askIdentityQuestionTool(context, identityStore, verifyBuffer))
        }

        // 换头像：常驻，不用开关
        tools.add(avatarTool)
        if (options.contains(LocalToolOption.ChartDisplay)) {
            tools.add(chartDisplayTool)
        }
        // 不支持的渠道和系统版本上，之前在别处开过（比如导入的备份）也不提供
        if (options.contains(LocalToolOption.PhoneUse) && PhoneUseManager.isSupported) {
            tools.add(phoneUseTool)
        }
        return tools
    }
}
