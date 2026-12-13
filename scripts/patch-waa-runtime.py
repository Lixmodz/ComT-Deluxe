#!/usr/bin/env python3
"""WAA 1.1 branding and remove only the in-game AI helper overlay."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
nx = root / "vendor/nx2arm/android/app/src/main"
game = nx / "java/com/nx/android/game/GameActivity.kt"
strings = nx / "res/values/strings.xml"
adaptive = nx / "res/mipmap-anydpi-v26/ic_launcher.xml"
hat = nx / "res/drawable/waa_hat.xml"

for path in (game, strings, adaptive):
    if not path.is_file():
        raise SystemExit(f"Missing Nx2Arm input: {path}")

g = game.read_text(encoding="utf-8")
for line in (
    "import com.nx.android.agent.ui.AgentConversationState\n",
    "import com.nx.android.agent.ui.AgentDrawerHost\n",
    "import com.nx.android.agent.ui.AgentEdgeBadge\n",
    "import com.nx.android.agent.ui.AgentDrawerHost as AgentDrawerHostAlias\n",
    "    @Inject lateinit var agentConversation: AgentConversationState\n",
    "    private var agentBadge by mutableStateOf(true)\n",
    "    private var agentDrawerOpen by mutableStateOf(false)\n",
    "    private var agentEverOpened by mutableStateOf(false)\n",
    "        agentBadge = prefs.bool(PrefsStore.AGENT_BADGE, true)\n",
):
    g = g.replace(line, "")

start = g.find("            // 助手的徽标：左边缘垂直居中的一条小把手")
end = g.find("            // 宿主菜单的「声音输出」叫出来的对话框", start)
if start >= 0 and end > start:
    g = g[:start] + g[end:]
elif "AgentEdgeBadge(" in g or "AgentDrawerHost(" in g:
    raise SystemExit("Could not isolate the in-game AI helper overlay.")

key_block = """        // 助手抽屉开着的时候，键是输入框的事：中文输入法的删除键走的是按键事件这条路，
        // 被这里转走就删不掉了（英文输入法走 deleteSurroundingText，所以它没事）。
        // 键也不进游戏——玩家在打字，不是在玩。
        if (agentDrawerOpen) {
            if (e.keyCode == KeyEvent.KEYCODE_BACK && e.action == KeyEvent.ACTION_DOWN) {
                closeAgentDrawer()
            }
            return super.dispatchKeyEvent(e)   // 交给焦点所在的输入框
        }
"""
g = g.replace(key_block, "")
g = g.replace(
    "     * and closes the menu); the assistant's drawer takes Back and the typing keys while it is open.\n",
    "     * and closes the menu).\n",
)
g = g.replace(
    "        // 助手把手的开关每次回到前台重读：玩家可能刚从设置页关掉它（\"关掉后助手只在 App 自己的页面里\"）\n"
    "        agentBadge = prefs.bool(PrefsStore.AGENT_BADGE, true)\n",
    "",
)
methods = """    /** 助手的抽屉打开：游戏照常跑着——助手要看着它抓帧、翻日志，停了就什么都看不到 */
    private fun openAgentDrawer() {
        agentDrawerOpen = true
    }

    /** 助手抽屉收起：游戏本来就在跑，这里只是把抽屉收走 */
    private fun closeAgentDrawer() {
        agentDrawerOpen = false
    }

"""
g = g.replace(methods, "")
for token in ("AgentEdgeBadge(", "AgentDrawerHost(", "agentDrawerOpen", "agentBadge", "agentConversation"):
    if token in g:
        raise SystemExit(f"In-game assistant reference remains: {token}")
game.write_text(g, encoding="utf-8")

s = strings.read_text(encoding="utf-8")
s = s.replace('<string name="app_name" translatable="false">nx2arm</string>',
              '<string name="app_name" translatable="false">WAA</string>')
old_hint = "The built-in Turnip is the default. For a build tuned for Switch emulators, download Turnip 710 (Switch) in Settings → Vulkan driver; a new driver takes effect at the next start."
new_hint = "El driver elegido se aplica al siguiente inicio del juego. Al cambiarlo, el motor puede reconstruir los shaders; espera a que termine ese proceso."
s = s.replace(old_hint, new_hint)
strings.write_text(s, encoding="utf-8")

hat.parent.mkdir(parents=True, exist_ok=True)
hat.write_text("""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#171025" android:pathData="M0,0h108v108h-108z"/>
    <path android:fillColor="#7D20E8"
        android:pathData="M13,67 C14,49 26,31 46,24 C64,18 83,27 91,43 C96,52 97,61 95,68 C88,65 80,63 70,63 L35,72 C26,75 18,73 13,67 Z"/>
    <path android:fillColor="#A94BFF"
        android:pathData="M14,65 C31,69 54,57 74,58 C86,58 96,63 101,70 C91,83 70,88 48,84 C30,82 18,76 14,65 Z"/>
    <path android:fillColor="#4A0C9C"
        android:pathData="M14,65 C34,71 66,56 91,65 C82,60 72,57 60,59 C42,62 26,72 14,65 Z"/>
    <path android:fillColor="#FFFFFF"
        android:pathData="M39,35 C48,28 65,29 73,38 C80,46 76,58 67,63 C58,68 43,64 37,55 C32,48 33,40 39,35 Z"/>
    <path android:fillColor="#6816C8"
        android:pathData="M45,39 L68,39 L68,47 L55,47 L55,60 L46,60 L46,47 L45,47 Z"/>
    <path android:fillColor="#F5C542"
        android:pathData="M43,36 L71,36 L71,49 L58,49 L58,63 L43,63 L43,47 L43,36 Z M47,40 L47,44 L62,44 L62,45 L67,45 L67,40 Z M47,48 L54,48 L54,59 L50,59 L50,52 L47,52 Z"/>
</vector>
""", encoding="utf-8")

a = adaptive.read_text(encoding="utf-8")
if "@drawable/waa_hat" not in a:
    a = a.replace("@drawable/ic_launcher_foreground", "@drawable/waa_hat")
adaptive.write_text(a, encoding="utf-8")
print("WAA 1.1 runtime branding and in-game assistant removal applied.")
