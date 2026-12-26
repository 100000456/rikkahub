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


def f_route(s):
    return s.replace("""                Toaster(
                    state = toastState,
                    darkTheme = LocalDarkMode.current,
                    richColors = true,
                    alignment = Alignment.TopCenter,
                    showCloseButton = true,
                )""", """                Toaster(
                    state = toastState,
                )""")


rw(R + "RouteActivity.kt", f_route, "RouteActivity toaster")

for p in ["plugin/webview/MusicPlayerService.kt", "plugin/webview/PomodoroTimerService.kt", "data/service/DailySummaryService.kt", "service/VoiceCallService.kt"]:
    rw(R + p, lambda s: s.replace("R.drawable.small_icon", "R.drawable.ic_stat_rikkahub"), p)


def f_gradle(s):
    if "wang.harlon.quickjs" in s:
        return s
    return s.replace(
        "    implementation(libs.quickjs)\n",
        "    implementation(libs.quickjs)\n    implementation(\"wang.harlon.quickjs:wrapper-android:3.2.3\")\n",
        1,
    )


rw("app/build.gradle.kts", f_gradle, "gradle quickjs")


def f_chatpage2(s):
    return s.replace("""            IconButton(
                onClick = {
                    onClickMenu()
                }
            ChatTopBarCapsule(""", """            ChatTopBarCapsule(""")


rw(R + "ui/pages/chat/ChatPage.kt", f_chatpage2, "ChatPage actions")
print("done")
