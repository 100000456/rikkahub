import io

P = "app/src/main/java/me/rerere/rikkahub/service/ChatService.kt"

with io.open(P, 'r', encoding='utf-8') as f:
    s = f.read()

anchor = """    private suspend fun mutate(conversationId: Uuid, transform: (Conversation) -> Conversation): Conversation =
        withLoadedSession(conversationId) { session ->
            session.update(transform)
            session.flush().also { dispatchInbox(conversationId) }
        }
"""

if "saveConversation(" in s:
    print("NOCHANGE already has saveConversation")
else:
    add = anchor + """
    /**
     * 给外部服务（主动消息、机器人桥）用的写回入口：直接给整份会话，
     * 内存里那份和数据库一起更新，聊天页当场就能看到。
     */
    suspend fun saveConversation(conversationId: Uuid, conversation: Conversation) {
        withLoadedSession(conversationId) { session ->
            session.update { conversation }
            session.flush()
        }
    }
"""
    if anchor in s:
        s = s.replace(anchor, add, 1)
        with io.open(P, 'w', encoding='utf-8') as f:
            f.write(s)
        print("PATCHED ChatService")
    else:
        print("ANCHOR NOT FOUND")

print("done")
