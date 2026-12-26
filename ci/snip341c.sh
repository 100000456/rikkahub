#!/bin/bash
set +e
R=app/src/main/java/me/rerere/rikkahub

echo "=== branches ==="
git ls-remote --heads origin | head -20
echo "=== RouteActivity toast grep ==="
grep -n "toastState\|Toaster\|rememberToaster\|rememberSonner\|LocalDarkMode" $R/RouteActivity.kt | head -20
echo "=== ChatService 120-260 ==="
sed -n '120,260p' $R/service/ChatService.kt
echo "=== ChatService 340-470 ==="
sed -n '340,470p' $R/service/ChatService.kt
echo "=== service dir ==="
ls $R/service | head -50
echo "=== grep session save ==="
grep -rn "fun save\|fun persist\|persist(" $R/service/*.kt | head -30
echo "=== master ChatPage actions (origin/master) ==="
git show origin/master:$R/ui/pages/chat/ChatPage.kt 2>/dev/null | grep -n -A 45 "onStartVoiceCall()" | head -70
