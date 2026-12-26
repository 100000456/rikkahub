import io

R = "app/src/main/java/me/rerere/rikkahub/"


def read(p):
    with io.open(p, 'r', encoding='utf-8') as f:
        return f.read()


def write(p, s):
    with io.open(p, 'w', encoding='utf-8') as f:
        f.write(s)


def rw(p, fn, tag=''):
    s = read(p)
    t = fn(s)
    if t == s:
        print("NOCHANGE", tag or p)
        return
    write(p, t)
    print("PATCHED", tag or p)


def f_loader(s):
    a = """                    val baseUrl = when (provider) {
                        is ProviderSetting.OpenAI -> provider.baseUrl
                        is ProviderSetting.Google -> provider.baseUrl
                        is ProviderSetting.Claude -> provider.baseUrl
                    }
                    val apiKey = when (provider) {
                        is ProviderSetting.OpenAI -> provider.apiKey
                        is ProviderSetting.Google -> provider.apiKey
                        is ProviderSetting.Claude -> provider.apiKey
                    }"""
    b = """                    val baseUrl = when (provider) {
                        is ProviderSetting.OpenAI -> provider.baseUrl
                        is ProviderSetting.Google -> provider.baseUrl
                        is ProviderSetting.Claude -> provider.baseUrl
                        else -> ""
                    }
                    val apiKey = when (provider) {
                        is ProviderSetting.OpenAI -> provider.apiKey
                        is ProviderSetting.Google -> provider.apiKey
                        is ProviderSetting.Claude -> provider.apiKey
                        else -> ""
                    }"""
    return s.replace(a, b)


rw(R + "plugin/loader/PluginLoader.kt", f_loader)


def f_toolui(s):
    a = """    ).associateBy { it.toolName }
        PhoneUseToolUI,
    ).plus(MemoryFileToolUI.all).associateBy { it.toolName }"""
    b = """        PhoneUseToolUI,
    ).plus(MemoryFileToolUI.all).associateBy { it.toolName }"""
    return s.replace(a, b)


rw(R + "ui/components/message/tools/ToolUI.kt", f_toolui)


def f_asr(s):
    a = """                is ASRProviderSetting.Step -> {
                    if (provider.apiKey.isBlank()) return null
                    StepASRController(context, httpClient, provider)
                }
            }
        } catch (e: Exception) {
            Log.e(ASR_TAG, "createController: 创建 ASRController 失败", e)
            null

            is ASRProviderSetting.DeepSeek -> {
                if (provider.apiKey.isBlank()) return null
                DeepSeekASRController(context, httpClient, provider)
            }
        }"""
    b = """                is ASRProviderSetting.Step -> {
                    if (provider.apiKey.isBlank()) return null
                    StepASRController(context, httpClient, provider)
                }

                is ASRProviderSetting.DeepSeek -> {
                    if (provider.apiKey.isBlank()) return null
                    DeepSeekASRController(context, httpClient, provider)
                }
            }
        } catch (e: Exception) {
            Log.e(ASR_TAG, "createController: 创建 ASRController 失败", e)
            null
        }"""
    return s.replace(a, b)


rw(R + "ui/hooks/ASR.kt", f_asr)


def f_alt(s):
    if "import androidx.compose.material3.Switch" in s:
        return s
    return s.replace(
        "import androidx.compose.material3.Text",
        "import androidx.compose.material3.Switch\nimport androidx.compose.material3.Text",
        1,
    )


rw(R + "ui/pages/assistant/detail/AssistantLocalToolPage.kt", f_alt)


def f_chatpage(s):
    add = []
    if "import kotlinx.coroutines.delay" not in s:
        add.append("import kotlinx.coroutines.delay")
    if "import kotlin.time.Duration.Companion.milliseconds" not in s:
        add.append("import kotlin.time.Duration.Companion.milliseconds")
    if not add:
        return s
    i = s.index("import ")
    return s[:i] + "\n".join(add) + "\n" + s[i:]


rw(R + "ui/pages/chat/ChatPage.kt", f_chatpage)


for p in ["ui/pages/setting/SettingAmapSection.kt", "ui/pages/setting/SettingSupabaseSection.kt"]:
    rw(R + p, lambda s: s.replace("com.dokar.sonner.ToastType", "me.rerere.ui.toast.ToastType"), p)

print("done")
