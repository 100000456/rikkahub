import io

R = "app/src/main/java/me/rerere/rikkahub/"


def rw(p, fn, tag=''):
    with io.open(p, 'r', encoding='utf-8') as f:
        s = f.read()
    t = fn(s)
    if t == s:
        print("NOCHANGE", tag or p)
        return
    with io.open(p, 'w', encoding='utf-8') as f:
        f.write(t)
    print("PATCHED", tag or p)


# 1. 设置项加浮动球开关
def f1(s):
    a = """    /** 两次之间至少隔多久，免得我太碎嘴 */
    val aggressiveMinIntervalSeconds: Int = 300,
)"""
    b = """    /** 两次之间至少隔多久，免得我太碎嘴 */
    val aggressiveMinIntervalSeconds: Int = 300,
    /** 悬浮球提醒：主动消息到了弹个球，点一下直达聊天页 */
    val floatingBubbleEnabled: Boolean = false,
)"""
    return s.replace(a, b, 1)


rw(R + "data/datastore/ProactiveMessageSetting.kt", f1)


# 2. 设置页：悬浮球开关 + 开了先立刻冒一句
def f2(s):
    s = s.replace(
        "import me.rerere.rikkahub.data.service.ProactiveMessageScheduler\n",
        "import me.rerere.rikkahub.data.service.FloatingBubbleService\nimport me.rerere.rikkahub.data.service.ProactiveMessageScheduler\n",
        1,
    )
    s = s.replace(
        """    val context = LocalContext.current
    val setting by ProactiveMessageStore.setting.collectAsState()

    // 进页先把存的那份读回来""",
        """    val context = LocalContext.current
    val setting by ProactiveMessageStore.setting.collectAsState()
    val hasOverlayPermission = remember {
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
            android.provider.Settings.canDrawOverlays(context)
    }

    // 进页先把存的那份读回来""",
        1,
    )
    s = s.replace(
        """    var minValue by remember(setting.minIntervalMinutes) {""",
        """    fun persistAndFireIfTurnedOn(prevEnabled: Boolean, next: ProactiveMessageSetting) {
        persist(next)
        if (next.enabled && !prevEnabled) {
            // 跟橘瓣一样：开了先立刻说一句，不然要干等一两个小时，像个摆件
            ProactiveMessageScheduler.triggerNow(context, next)
        }
    }

    var minValue by remember(setting.minIntervalMinutes) {""",
        1,
    )
    s = s.replace(
        "                            persist(setting.copy(enabled = enabled))",
        "                            persistAndFireIfTurnedOn(setting.enabled, setting.copy(enabled = enabled))",
        1,
    )
    s = s.replace(
        """            item(
                headlineContent = { Text("按固定时间点") },""",
        """            item(
                headlineContent = { Text("悬浮球提醒") },
                supportingContent = {
                    Text(
                        if (hasOverlayPermission) "主动消息到达时以悬浮球形式提醒，点击直接进入聊天页"
                        else "要先给「显示在其他应用上层」权限，点这里去开"
                    )
                },
                trailingContent = {
                    Switch(
                        checked = setting.floatingBubbleEnabled,
                        onCheckedChange = { on ->
                            if (on && !hasOverlayPermission) {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            android.net.Uri.parse("package:${context.packageName}")
                                        )
                                    )
                                }
                            } else {
                                ProactiveMessageStore.save(
                                    context,
                                    setting.copy(floatingBubbleEnabled = on)
                                )
                                if (!on) FloatingBubbleService.dismiss(context)
                            }
                        }
                    )
                }
            )
            item(
                headlineContent = { Text("按固定时间点") },""",
        1,
    )
    if "import android.content.Intent" not in s:
        s = s.replace(
            "import android.app.TimePickerDialog\n",
            "import android.app.TimePickerDialog\nimport android.content.Intent\n",
            1,
        )
    return s


rw(R + "ui/pages/setting/SettingProactiveMessageSection.kt", f2)


# 3. 主动消息服务：awaitLoaded / 去重 / 悬浮球 / WorkManager 兜底
def f3(s):
    s = s.replace(
        "        val settings = settingsStore.settingsFlow.first()\n",
        "        val settings = settingsStore.awaitLoaded()\n",
        1,
    )
    s = s.replace(
        """        val runtimePrefs = getSharedPreferences(
            ProactiveMessageScheduler.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        // 固定时间点模式下两个点可能靠得近，不能用间隔去当去重标准""",
        """        val runtimePrefs = getSharedPreferences(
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
        // 固定时间点模式下两个点可能靠得近，不能用间隔去当去重标准""",
        1,
    )
    s = s.replace(
        "        notifyArrival(conversationId.toString(), assistant.name.ifBlank { \"AI\" }, replyText)\n",
        "        notifyArrival(conversationId.toString(), assistant.name.ifBlank { \"AI\" }, replyText)\n"
        + "        if (setting.floatingBubbleEnabled &&\n"
        + "            (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||\n"
        + "                android.provider.Settings.canDrawOverlays(this))\n"
        + "        ) {\n"
        + "            FloatingBubbleService.show(\n"
        + "                this,\n"
        + "                conversationId.toString(),\n"
        + "                assistant.name.ifBlank { \"AI\" },\n"
        + "                assistant.avatar\n"
        + "            )\n"
        + "        }\n",
        1,
    )
    s = s.replace(
        """        val gapMinutes = ((triggerAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
        Log.d(TAG, "next proactive message in $gapMinutes minute(s)")
    }""",
        """        val gapMinutes = ((triggerAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
        Log.d(TAG, "next proactive message in $gapMinutes minute(s)")

        // WorkManager 兜底：闹钟被系统压住时，JobScheduler 还能把它叫起来
        runCatching { ProactiveMessageWorker.scheduleAt(context, triggerAt) }
            .onFailure { Log.w(TAG, "workmanager fallback failed", it) }
    }""",
        1,
    )
    s = s.replace(
        """    fun cancel(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_NEXT_TRIGGER)
            .apply()""",
        """    fun cancel(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_NEXT_TRIGGER)
            .apply()
        runCatching { ProactiveMessageWorker.cancel(context) }""",
        1,
    )
    s = s.replace(
        """            ProactiveMessageScheduler.ACTION_FIRE -> {
                context.startForegroundService(
                    Intent(context, ProactiveMessageTriggerService::class.java)
                )
            }""",
        """            ProactiveMessageScheduler.ACTION_FIRE -> {
                try {
                    context.startForegroundService(
                        Intent(context, ProactiveMessageTriggerService::class.java)
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "start trigger service failed, fallback to workmanager", e)
                    ProactiveMessageWorker.runNow(context)
                }
            }""",
        1,
    )
    return s


rw(R + "data/service/ProactiveMessageService.kt", f3)


# 4. Manifest 注册悬浮球服务
def f4(s):
    a = """    <service
      android:name=".data.service.ProactiveMessageTriggerService"
      android:exported="false"
      android:foregroundServiceType="dataSync" />"""
    b = a + """

    <service
      android:name=".data.service.FloatingBubbleService"
      android:exported="false"
      android:foregroundServiceType="specialUse">
      <property
        android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="show a floating bubble when a proactive message arrives" />
    </service>"""
    return s.replace(a, b, 1)


rw("app/src/main/AndroidManifest.xml", f4)
print("done")
