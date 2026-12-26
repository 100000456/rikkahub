#!/bin/bash
set +e
R=app/src/main/java/me/rerere/rikkahub

echo "=== toast package files ==="
grep -rln "package me.rerere.ui.toast" . --include=*.kt | head
for f in $(grep -rln "package me.rerere.ui.toast" . --include=*.kt | head -10); do echo "--- $f ---"; cat $f; done
echo "=== grep fun Toaster ==="
grep -rn "ToastHost\|fun Toaster\|LocalToaster" --include=*.kt . | head -30
echo "=== setSmallIcon usages ==="
grep -rn "setSmallIcon" --include=*.kt app/src/main/java | head -20
echo "=== res listing ==="
ls app/src/main/res | head -40
ls app/src/main/res/drawable 2>/dev/null | head -60
ls app/src/main/res/mipmap-anydpi-v26 2>/dev/null | head -20
echo "=== libs quickjs ==="
grep -n "quickjs" gradle/libs.versions.toml
echo "=== com.whl usages ==="
grep -rn "com.whl" app/src/main/java | head -20
echo "=== com.dokar usages ==="
grep -rn "com.dokar" app/src/main/java --include=*.kt | head -20
echo "=== ChatPage 680-810 ==="
sed -n '680,810p' $R/ui/pages/chat/ChatPage.kt
echo "=== ChatPage chat topbar grep ==="
grep -n "ChatTopBar\|onClickMenu\|shapes\|CallIncoming01\|onStartVoiceCall" $R/ui/pages/chat/ChatPage.kt | head -40
echo "=== ChatService public fun list ==="
grep -nE "^    (suspend )?fun " $R/service/ChatService.kt | head -60
echo "=== DeepSeekASR grep ==="
grep -rn "DeepSeekASRController" --include=*.kt . | head -10
echo "=== ASRProviderSetting DeepSeek ==="
grep -rn "DeepSeek" speech/src/main/java --include=*.kt | head -20
echo "=== ChatPage imports tail ==="
grep -n "^import" $R/ui/pages/chat/ChatPage.kt | tail -30
echo "=== AssistantLocalToolPage Switch ==="
grep -n "material3.Switch\|Switch(" $R/ui/pages/assistant/detail/AssistantLocalToolPage.kt | head
