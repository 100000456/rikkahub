package me.rerere.rikkahub.ui.pages.setting

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import me.rerere.rikkahub.data.datastore.ProactiveMessageSetting
import me.rerere.rikkahub.data.datastore.ProactiveMessageStore
import me.rerere.rikkahub.data.service.FloatingBubbleService
import me.rerere.rikkahub.data.service.ProactiveMessageScheduler
import me.rerere.rikkahub.ui.components.ui.CardGroup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProactiveMessageSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val setting by ProactiveMessageStore.setting.collectAsState()
    // 从系统授权页回来要重新查一遍，不然 remember 里存的是进页那会儿的旧值，给了权限还一直往设置页跳
    var hasOverlayPermission by remember { mutableStateOf(overlayGranted(context)) }
    // 点开关被拦下去授权，回来就自动把开关打开，不用再点一次
    var pendingOverlayEnable by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = overlayGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(hasOverlayPermission) {
        if (hasOverlayPermission && pendingOverlayEnable) {
            pendingOverlayEnable = false
            ProactiveMessageStore.save(context, setting.copy(floatingBubbleEnabled = true))
        }
    }

    // 进页先把存的那份读回来，不然重启后会显示成默认值
    LaunchedEffect(Unit) {
        ProactiveMessageStore.load(context)
    }

    fun persist(next: ProactiveMessageSetting) {
        ProactiveMessageStore.save(context, next)
        if (next.enabled) {
            ProactiveMessageScheduler.scheduleNext(context, next)
        } else {
            ProactiveMessageScheduler.cancel(context)
        }
    }

    fun persistAndFireIfTurnedOn(prevEnabled: Boolean, next: ProactiveMessageSetting) {
        persist(next)
        if (next.enabled && !prevEnabled) {
            // 开了先立刻说一句，不然要干等很久，像个摆件
            ProactiveMessageScheduler.triggerNow(context, next)
        }
    }

    var minText by remember(setting.minIntervalSeconds) {
        mutableStateOf(setting.minIntervalSeconds.toString())
    }
    var maxText by remember(setting.maxIntervalSeconds) {
        mutableStateOf(setting.maxIntervalSeconds.toString())
    }

    fun saveMin() {
        val value = (minText.toIntOrNull() ?: return).coerceAtLeast(5)
        persist(
            setting.copy(
                minIntervalSeconds = value,
                maxIntervalSeconds = setting.maxIntervalSeconds.coerceAtLeast(value),
            )
        )
    }

    fun saveMax() {
        val value = (maxText.toIntOrNull() ?: return).coerceAtLeast(5)
        persist(
            setting.copy(
                maxIntervalSeconds = value.coerceAtLeast(setting.minIntervalSeconds),
            )
        )
    }

    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CardGroup(
            title = { Text("主动消息") },
        ) {
            item(
                headlineContent = { Text("让它自己冒头") },
                supportingContent = { Text("到点了在通知栏里给你发一条，点开就进聊天") },
                trailingContent = {
                    Switch(
                        checked = setting.enabled,
                        onCheckedChange = { enabled ->
                            persistAndFireIfTurnedOn(setting.enabled, setting.copy(enabled = enabled))
                        }
                    )
                }
            )
            item(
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
                                pendingOverlayEnable = true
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
                headlineContent = { Text("按固定时间点") },
                supportingContent = {
                    Text(
                        if (setting.useFixedTimes) "到点就冒，一天几次你自己定"
                        else "关着就是随机间隔，我来挑时间"
                    )
                },
                trailingContent = {
                    Switch(
                        checked = setting.useFixedTimes,
                        onCheckedChange = { fixed ->
                            val next = if (fixed) {
                                setting.copy(
                                    useFixedTimes = true,
                                    // 固定时间点不看间隔，把闸门放松，免得两个点靠得近被当成重复
                                    minIntervalSeconds = 300,
                                    maxIntervalSeconds = setting.maxIntervalSeconds.coerceAtLeast(300),
                                    fixedTimes = setting.fixedTimes.ifEmpty { listOf("12:30", "21:00") }
                                )
                            } else {
                                setting.copy(
                                    useFixedTimes = false,
                                    minIntervalSeconds = 1800,
                                    maxIntervalSeconds = setting.maxIntervalSeconds.coerceAtLeast(1800)
                                )
                            }
                            persist(next)
                        }
                    )
                }
            )
        }

        if (setting.useFixedTimes) {
            CardGroup(
                title = { Text("时间点") },
            ) {
                if (setting.fixedTimes.isEmpty()) {
                    item(
                        headlineContent = { Text("还没加时间点") },
                        supportingContent = { Text("加一个，它才会冒头") }
                    )
                }
                setting.fixedTimes.forEachIndexed { index, time ->
                    item(
                        headlineContent = { Text(time) },
                        trailingContent = {
                            Row {
                                TextButton(
                                    onClick = {
                                        pickTime(context, time) { picked ->
                                            val list = setting.fixedTimes.toMutableList()
                                            list[index] = picked
                                            persist(setting.copy(fixedTimes = list.sorted()))
                                        }
                                    }
                                ) { Text("改") }
                                TextButton(
                                    onClick = {
                                        persist(
                                            setting.copy(
                                                fixedTimes = setting.fixedTimes
                                                    .filterIndexed { i, _ -> i != index }
                                            )
                                        )
                                    }
                                ) { Text("删") }
                            }
                        }
                    )
                }
                item(
                    headlineContent = { Text("再加一个") },
                    supportingContent = { Text("想几个点就几个点") },
                    trailingContent = {
                        Button(
                            onClick = {
                                pickTime(context, "12:30") { picked ->
                                    persist(
                                        setting.copy(
                                            fixedTimes = (setting.fixedTimes + picked)
                                                .distinct()
                                                .sorted()
                                        )
                                    )
                                }
                            }
                        ) { Text("加") }
                    }
                )
            }
        } else {
            CardGroup(
                title = { Text("间隔（秒）") },
            ) {
                item(
                    headlineContent = { Text("最短间隔") },
                    supportingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = minText,
                                onValueChange = { text ->
                                    minText = text.filter { it.isDigit() }.take(6)
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("1800") },
                            )
                            TextButton(onClick = { saveMin() }) { Text("存") }
                        }
                    }
                )
                item(
                    headlineContent = { Text("最长间隔") },
                    supportingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = maxText,
                                onValueChange = { text ->
                                    maxText = text.filter { it.isDigit() }.take(6)
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("5400") },
                            )
                            TextButton(onClick = { saveMax() }) { Text("存") }
                        }
                    }
                )
            }
        }

        CardGroup(
            title = { Text("状态") },
        ) {
            item(
                headlineContent = { Text("下次冒头") },
                supportingContent = { Text(nextTriggerText()) }
            )
            item(
                headlineContent = { Text("现在试一次") },
                supportingContent = { Text("立刻跑一遍，看看它出不出声") },
                trailingContent = {
                    Button(onClick = { ProactiveMessageScheduler.triggerNow(context, setting) }) {
                        Text("试一下")
                    }
                }
            )
        }

        Text(
            text = "到点它自己说话，说完会写进聊天框里，通知栏也跟着响一声。你不理它也不会催。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/** 弹出系统的时间选择器，不用额外依赖 */
private fun pickTime(context: Context, current: String, onPicked: (String) -> Unit) {
    val parts = current.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 12
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30
    TimePickerDialog(
        context,
        { _, h, m -> onPicked(String.format(Locale.getDefault(), "%02d:%02d", h, m)) },
        hour,
        minute,
        true
    ).show()
}

@Composable
private fun nextTriggerText(): String {
    val context = LocalContext.current
    val setting by ProactiveMessageStore.setting.collectAsState()
    if (!setting.enabled) return "还没开"
    val next = ProactiveMessageScheduler.getNextTriggerTime(context) ?: return "还没排上"
    val formatter = SimpleDateFormat("M月d日 HH:mm", Locale.getDefault())
    return formatter.format(Date(next))
}

private fun overlayGranted(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
        android.provider.Settings.canDrawOverlays(context)
