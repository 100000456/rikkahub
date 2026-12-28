# -*- coding: utf-8 -*-
import io
import re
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


# ---------- 1. 安全设置：把 emoji 盾换成跟其他一样的线条盾牌图标 ----------
p = 'app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingPage.kt'
s = io.open(p, encoding='utf-8').read()

s = rep(
    s,
    'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.vector.ImageVector\n',
    'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.SolidColor\nimport androidx.compose.ui.graphics.StrokeCap\nimport androidx.compose.ui.graphics.StrokeJoin\nimport androidx.compose.ui.graphics.vector.ImageVector\nimport androidx.compose.ui.graphics.vector.path\n',
    'set-icon-imports',
)

s = rep(
    s,
    'leadingContent = { CardGroupEmojiIcon("\U0001F6E1", containerColor = containerColor, contentColor = contentColor) },',
    'leadingContent = { CardGroupIcon(ShieldOutlineIcon, containerColor = containerColor, contentColor = contentColor) },',
    'set-shield-use',
)

new_icon = '''

// \u76fe\u724c\u8f6e\u5ed3\u56fe\u6807\uff0c\u8ddf\u5176\u4ed6\u56fe\u6807\u4e00\u6837\u8ddf\u7740\u4e3b\u9898\u8272\u8d70
private val ShieldOutlineIcon: ImageVector = ImageVector.Builder(
    name = "ShieldOutline",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(12f, 3f)
        lineTo(5f, 5.6f)
        verticalLineTo(11.4f)
        curveTo(5f, 15.6f, 7.9f, 19.2f, 12f, 20.8f)
        curveTo(16.1f, 19.2f, 19f, 15.6f, 19f, 11.4f)
        verticalLineTo(5.6f)
        close()
    }
}.build()
'''

pat = re.compile(r'\n// [^\n]*\n@Composable\nprivate fun CardGroupEmojiIcon\([\s\S]*?\n\}\n')
if len(pat.findall(s)) != 1:
    fails.append('set-emoji-fn: not found exactly once')
    print('FAIL set-emoji-fn')
else:
    s = pat.sub(new_icon, s, count=1)
    print('OK set-emoji-fn')

io.open(p, 'w', encoding='utf-8').write(s)


# ---------- 2. 让「自动批准所有工具调用 / 强制确认工具调用」真的生效 ----------
p2 = 'app/src/main/java/me/rerere/rikkahub/data/ai/tools/ChatToolFactory.kt'
s = io.open(p2, encoding='utf-8').read()

s = rep(
    s,
    '''        return if (canReadToolOutputs) tools.map(::withOutputTruncation) else tools
    }
''',
    '''        val approved = applyApprovalPolicy(tools, settings)
        return if (canReadToolOutputs) approved.map(::withOutputTruncation) else approved
    }

    /**
     * \u5b89\u5168\u8bbe\u7f6e\u91cc\u90a3\u4e24\u4e2a\u5f00\u5173\u5728\u8fd9\u91cc\u624d\u7b97\u771f\u7684\u751f\u6548\uff1a
     * \u81ea\u52a8\u6279\u51c6\u6240\u6709\u5de5\u5177 \u2192 \u4e00\u5f8b\u4e0d\u9700\u8981\u786e\u8ba4\uff1b\u5f3a\u5236\u786e\u8ba4 \u2192 \u6bcf\u6b21\u90fd\u5f97\u70b9\u4e00\u4e0b\u3002
     */
    private fun applyApprovalPolicy(tools: List<Tool>, settings: Settings): List<Tool> = when {
        settings.autoApproveAllTools -> tools.map { it.copy(needsApproval = { false }) }
        settings.forceConfirmToolCalls -> tools.map { it.copy(needsApproval = { true }) }
        else -> tools
    }
''',
    'factory-policy',
)

io.open(p2, 'w', encoding='utf-8').write(s)

if fails:
    print('--- FAILED ---')
    for f in fails:
        print(f)
    sys.exit(1)
print('ALL PATCHED')
