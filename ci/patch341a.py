import io

R = "app/src/main/java/me/rerere/rikkahub/"


def rw(path, fn):
    with io.open(path, 'r', encoding='utf-8') as f:
        s = f.read()
    t = fn(s)
    if t == s:
        print("NO CHANGE", path)
        return
    with io.open(path, 'w', encoding='utf-8') as f:
        f.write(t)
    print("patched", path)


def f1(s):
    return s.replace(
        "import me.rerere.rikkahub.data.ai.tools.local.LocalTools\nimport me.rerere.rikkahub.data.event.AppEventBus\n",
        "import me.rerere.rikkahub.data.ai.tools.local.LocalTools\n",
    )


rw(R + "di/AppModule.kt", f1)


def f2(s):
    return s.replace(
        "        )\n    single {\n        DeepSeekMigrator(get(), get(), get(), get())",
        "        )\n    }\n\n    single {\n        DeepSeekMigrator(get(), get(), get(), get())",
    )


rw(R + "di/RepositoryModule.kt", f2)


def f3(s):
    old = """                settingsStore.update(
                    settings = settings.copy(
                        assistants = settings.assistants.map {
                            if (it.id == target.id) it.copy(avatar = newAvatar) else it
                        }
                    )
                )"""
    new = """                settingsStore.update { current ->
                    current.copy(
                        assistants = current.assistants.map {
                            if (it.id == target.id) it.copy(avatar = newAvatar) else it
                        }
                    )
                }"""
    return s.replace(old, new)


rw(R + "data/ai/tools/local/AvatarTool.kt", f3)


def f4(s):
    return s.replace("settingsStore.update(next)", "settingsStore.update { next }")


rw(R + "ui/pages/setting/SecuritySettingPage.kt", f4)


def f5(s):
    s2 = s.replace(
        """        vm.updateSettings(
            settings.copy(
                assistants = settings.assistants.map { assistant ->""",
        """        vm.updateSettings { current ->
            current.copy(
                assistants = current.assistants.map { assistant ->""",
    )
    return s2.replace(
        """                }
            )
        )
    }

    Scaffold(""",
        """                }
            )
        }
    }

    Scaffold(""",
    )


rw(R + "ui/pages/setting/SettingSystemToolsPage.kt", f5)
print("done")
