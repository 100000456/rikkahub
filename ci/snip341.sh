#!/bin/bash
set +e
R=app/src/main/java/me/rerere/rikkahub

echo "=== RouteActivity 360-400 ==="
sed -n '360,400p' $R/RouteActivity.kt
echo "=== PluginSandbox 1-30 ==="
sed -n '1,30p' $R/plugin/loader/PluginSandbox.kt
echo "=== ASR 150-215 ==="
sed -n '150,215p' $R/ui/hooks/ASR.kt
echo "=== ChatPage 435-470 ==="
sed -n '435,470p' $R/ui/pages/chat/ChatPage.kt
echo "=== ChatPage 725-770 ==="
sed -n '725,770p' $R/ui/pages/chat/ChatPage.kt
echo "=== ToolUI 85-145 ==="
sed -n '85,145p' $R/ui/components/message/tools/ToolUI.kt
echo "=== AssistantLocalToolPage 1-35 ==="
sed -n '1,35p' $R/ui/pages/assistant/detail/AssistantLocalToolPage.kt
echo "=== AssistantLocalToolPage 270-305 ==="
sed -n '270,305p' $R/ui/pages/assistant/detail/AssistantLocalToolPage.kt
echo "=== SettingAmapSection 1-60 ==="
sed -n '1,60p' $R/ui/pages/setting/SettingAmapSection.kt
echo "=== SettingSupabaseSection 1-100 ==="
sed -n '1,100p' $R/ui/pages/setting/SettingSupabaseSection.kt
echo "=== BotAiBridge 100-140 ==="
sed -n '100,140p' $R/data/service/BotAiBridge.kt
echo "=== ProactiveMessageService 400-440 ==="
sed -n '400,440p' $R/data/service/ProactiveMessageService.kt
echo "=== DailySummaryService 235-265 ==="
sed -n '235,265p' $R/data/service/DailySummaryService.kt
echo "=== MusicPlayerService 355-390 ==="
sed -n '355,390p' $R/plugin/webview/MusicPlayerService.kt
echo "=== PomodoroTimerService 290-320 ==="
sed -n '290,320p' $R/plugin/webview/PomodoroTimerService.kt
echo "=== VoiceCallService 630-665 ==="
sed -n '630,665p' $R/service/VoiceCallService.kt
echo "=== grep saveConversation in ChatService ==="
grep -n "saveConversation" $R/service/ChatService.kt | head -20
echo "=== grep fun .*onversation in ChatService ==="
grep -n "fun " $R/service/ChatService.kt | grep -i conversation | head -20
echo "=== drawable icon list ==="
ls app/src/main/res/drawable | grep -iE "icon|notif|small" | head -40
echo "=== grep small_icon in res ==="
grep -rn "small_icon" app/src/main/res | head -10
echo "=== grep small_icon in code ==="
grep -rn "small_icon" $R | head -20
echo "=== grep sonner ==="
grep -rn "sonner" $R | head -20
echo "=== ui/components/ui listing ==="
ls $R/ui/components/ui | head -60
echo "=== grep fun *Toast ==="
grep -rn "fun .*Toast" $R/utils $R/ui/components | head -20
echo "=== ChatTopBar def ==="
grep -rn "fun ChatTopBar" $R | head -5
echo "=== ChatTopBar def file body ==="
for f in $(grep -rl "fun ChatTopBar" $R | head -2); do echo "--- $f ---"; sed -n '1,90p' $f; done
echo "=== ChatTopBar usages ==="
grep -rn "ChatTopBar(" $R | head -10
echo "=== settingsStore.update usages ==="
grep -rn "settingsStore.update" $R | head -20
