import io

P = "app/build.gradle.kts"

with io.open(P, 'r', encoding='utf-8') as f:
    s = f.read()

old = """    implementation(libs.termux.terminal.view)
    implementation(libs.termux.terminal.view) {
        // terminal-emulator \u7531\u4ed3\u5e93\u5185\u7684 :terminal \u6a21\u5757\u63d0\u4f9b, \u4e0d\u518d\u5f15\u5165\u4e0a\u6e38 aar
        exclude(group = "com.termux.termux-app", module = "terminal-emulator")
    }
"""

new = """    implementation(libs.termux.terminal.view) {
        // terminal-emulator \u7531\u4ed3\u5e93\u5185\u7684 :terminal \u6a21\u5757\u63d0\u4f9b, \u4e0d\u518d\u5f15\u5165\u4e0a\u6e38 aar
        exclude(group = "com.termux.termux-app", module = "terminal-emulator")
    }
"""

if old in s:
    s = s.replace(old, new, 1)
    with io.open(P, 'w', encoding='utf-8') as f:
        f.write(s)
    print("PATCHED gradle termux")
elif new in s:
    print("NOCHANGE already single")
else:
    print("ANCHOR NOT FOUND")
    for line in s.splitlines():
        if 'termux' in line:
            print(repr(line))

print("done")
