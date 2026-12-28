# -*- coding: utf-8 -*-
import io
import sys

fails = []


def rep(src, old, new, tag, count=1):
    n = src.count(old)
    if n != count:
        fails.append('%s: found %d, expected %d' % (tag, n, count))
        print('FAIL', tag, n)
        return src
    print('OK', tag)
    return src.replace(old, new, count)


# ---------- 1. 主动消息页：悬浮球权限从系统页回来后要重查，给了权限就自动开 ----------
p1 = 'app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProactiveMessageSection.kt'
s = io.open(p1, encoding='utf-8').read()

s = rep(
    s,
    'import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.LaunchedEffect\n',
    'import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.DisposableEffect\nimport androidx.compose.runtime.LaunchedEffect\n',
    'sec-import-dispose',
)

s = rep(
    s,
    'import androidx.compose.ui.unit.dp\nimport me.rerere.rikkahub.data.datastore.ProactiveMessageSetting\n',
    'import androidx.compose.ui.unit.dp\nimport androidx.lifecycle.Lifecycle\nimport androidx.lifecycle.LifecycleEventObserver\nimport androidx.lifecycle.compose.LocalLifecycleOwner\nimport me.rerere.rikkahub.data.datastore.ProactiveMessageSetting\n',
    'sec-import-lifecycle',
)

old_perm = '''    val hasOverlayPermission = remember {
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
            android.provider.Settings.canDrawOverlays(context)
    }
'''
new_perm = '''    // 从系统授权页回来要重新查一遍，不然 remember 里存的是进页那会儿的旧值，给了权限还一直往设置页跳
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
'''
s = rep(s, old_perm, new_perm, 'sec-perm-state')

s = rep(
    s,
    '''                        onCheckedChange = { on ->
                            if (on && !hasOverlayPermission) {
                                runCatching {
''',
    '''                        onCheckedChange = { on ->
                            if (on && !hasOverlayPermission) {
                                pendingOverlayEnable = true
                                runCatching {
''',
    'sec-pending-flag',
)

s = rep(
    s,
    '''    val formatter = SimpleDateFormat("M\u6708d\u65e5 HH:mm", Locale.getDefault())
    return formatter.format(Date(next))
}
''',
    '''    val formatter = SimpleDateFormat("M\u6708d\u65e5 HH:mm", Locale.getDefault())
    return formatter.format(Date(next))
}

private fun overlayGranted(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
        android.provider.Settings.canDrawOverlays(context)
''',
    'sec-helper',
)
io.open(p1, 'w', encoding='utf-8').write(s)


# ---------- 2. 主动消息页的系统权限卡：同样在回来时重算 ----------
p2 = 'app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProactiveMessagePage.kt'
s = io.open(p2, encoding='utf-8').read()

s = rep(
    s,
    'import androidx.compose.runtime.Composable\nimport androidx.compose.ui.Modifier\n',
    'import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.DisposableEffect\nimport androidx.compose.runtime.getValue\nimport androidx.compose.runtime.mutableStateOf\nimport androidx.compose.runtime.remember\nimport androidx.compose.runtime.setValue\nimport androidx.compose.ui.Modifier\n',
    'page-import-runtime',
)

s = rep(
    s,
    'import androidx.compose.ui.unit.dp\nimport me.rerere.rikkahub.ui.components.nav.BackButton\n',
    'import androidx.compose.ui.unit.dp\nimport androidx.lifecycle.Lifecycle\nimport androidx.lifecycle.LifecycleEventObserver\nimport androidx.lifecycle.compose.LocalLifecycleOwner\nimport me.rerere.rikkahub.ui.components.nav.BackButton\n',
    'page-import-lifecycle',
)

s = rep(
    s,
    '''private fun ProactivePermissionCards(context: Context) {
    val exactAlarmOk = isExactAlarmOk(context)
    val batteryOk = isIgnoringBatteryOptimizations(context)
''',
    '''private fun ProactivePermissionCards(context: Context) {
    // 从系统设置页回来重算一遍，不然看到的一直是进页时的旧状态
    var permTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val exactAlarmOk = remember(permTick) { isExactAlarmOk(context) }
    val batteryOk = remember(permTick) { isIgnoringBatteryOptimizations(context) }
''',
    'page-perm-tick',
)
io.open(p2, 'w', encoding='utf-8').write(s)


# ---------- 3. 系统工具页：权限状态条回来也重算 ----------
p3 = 'app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingSystemToolsPage.kt'
s = io.open(p3, encoding='utf-8').read()

s = rep(
    s,
    'import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.getValue\nimport androidx.compose.ui.Alignment\n',
    'import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.DisposableEffect\nimport androidx.compose.runtime.getValue\nimport androidx.compose.runtime.mutableStateOf\nimport androidx.compose.runtime.remember\nimport androidx.compose.runtime.setValue\nimport androidx.compose.ui.Alignment\n',
    'tools-import-runtime',
)

s = rep(
    s,
    'import androidx.lifecycle.compose.collectAsStateWithLifecycle\n',
    'import androidx.lifecycle.Lifecycle\nimport androidx.lifecycle.LifecycleEventObserver\nimport androidx.lifecycle.compose.LocalLifecycleOwner\nimport androidx.lifecycle.compose.collectAsStateWithLifecycle\n',
    'tools-import-lifecycle',
)

s = rep(
    s,
    '''    val settings by vm.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun isEnabled(option: LocalToolOption): Boolean {
''',
    '''    val settings by vm.settings.collectAsStateWithLifecycle()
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
''',
    'tools-perm-tick',
)

s = rep(
    s,
    '''            items(TOOL_ROWS) { row ->
                ToolBlock(
                    row = row,
                    enabled = isEnabled(row.option),
                    onToggle = { setEnabled(row.option, it) },
                )
            }
''',
    '''            items(TOOL_ROWS) { row ->
                ToolBlock(
                    row = row,
                    enabled = isEnabled(row.option),
                    onToggle = { setEnabled(row.option, it) },
                    permTick = permTick,
                )
            }
''',
    'tools-item-call',
)

s = rep(
    s,
    '''private fun ToolBlock(
    row: ToolRow,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val perm = row.perm?.let { permCheck(it, context) }
''',
    '''private fun ToolBlock(
    row: ToolRow,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    permTick: Int,
) {
    val context = LocalContext.current
    val perm = row.perm?.let { kind -> remember(permTick, kind) { permCheck(kind, context) } }
''',
    'tools-toolblock-sig',
)
io.open(p3, 'w', encoding='utf-8').write(s)


# ---------- 4. 设置首页：下半那几个光秃秃的图标补上圆底，跟上面一致 ----------
p4 = 'app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingPage.kt'
s = io.open(p4, encoding='utf-8').read()

s = rep(
    s,
    'import androidx.compose.foundation.lazy.LazyColumn\nimport androidx.compose.material3.AlertDialog\n',
    'import androidx.compose.foundation.lazy.LazyColumn\nimport androidx.compose.foundation.shape.CircleShape\nimport androidx.compose.material3.AlertDialog\n',
    'set-import-circle',
)

s = rep(
    s,
    'import androidx.compose.ui.graphics.vector.ImageVector\nimport androidx.compose.ui.input.nestedscroll.nestedScroll\n',
    'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.vector.ImageVector\nimport androidx.compose.ui.input.nestedscroll.nestedScroll\n',
    'set-import-color',
)

for tag, icon in [
    ('set-icon-settings', 'Settings03'),
    ('set-icon-wave', 'WavingHand01'),
    ('set-icon-msg', 'Message01'),
    ('set-icon-msgmul', 'MessageMultiple01'),
    ('set-icon-puzzle', 'Puzzle'),
    ('set-icon-book', 'Book03'),
]:
    s = rep(
        s,
        'leadingContent = { Icon(HugeIcons.%s, null) },' % icon,
        'leadingContent = { CardGroupIcon(HugeIcons.%s, containerColor = containerColor, contentColor = contentColor) },' % icon,
        tag,
    )

s = rep(
    s,
    'leadingContent = { Text("\U0001F6E1") },\n',
    'leadingContent = { CardGroupEmojiIcon("\U0001F6E1", containerColor = containerColor, contentColor = contentColor) },\n',
    'set-icon-shield',
)

s = rep(
    s,
    '''                ) {
                    Text(group.name)
                }
            }
        }
    }
}
''',
    '''                ) {
                    Text(group.name)
                }
            }
        }
    }
}

// \u8ddf CardGroupIcon \u4e00\u6837\u7684\u5706\u5e95\uff0c\u7528\u6765\u653e emoji \u56fe\u6807
@Composable
private fun CardGroupEmojiIcon(
    emoji: String,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, style = MaterialTheme.typography.titleLarge, color = contentColor)
    }
}
''',
    'set-emoji-icon-fn',
)
io.open(p4, 'w', encoding='utf-8').write(s)

if fails:
    print('--- FAILED ---')
    for f in fails:
        print(f)
    sys.exit(1)
print('ALL PATCHED')
