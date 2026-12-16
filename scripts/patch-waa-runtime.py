#!/usr/bin/env python3
"""WAA 1.1 branding and remove only the in-game AI helper overlay."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]

# Keep the Compose compiler plugin aligned with the Kotlin 2.4.20 toolchain.
# Resolve from the Gradle Plugin Portal first, then use Google/Maven for Android plugins.
nx_settings = root / "vendor/nx2arm/android/settings.gradle.kts"
if nx_settings.is_file():
    settings_text = nx_settings.read_text(encoding="utf-8")
    settings_text = settings_text.replace(
        'repositories {\n        google()\n        mavenCentral()\n        gradlePluginPortal()\n    }',
        'repositories {\n        gradlePluginPortal()\n        google()\n        mavenCentral()\n    }',
    )
    if 'id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false' not in settings_text:
        raise SystemExit("Expected Kotlin Compose plugin 2.4.20 declaration was not found.")
    nx_settings.write_text(settings_text, encoding="utf-8")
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
              '<string name="app_name" translatable="false">Dying Light: Platinum Edition</string>')
old_hint = "The built-in Turnip is the default. For a build tuned for Switch emulators, download Turnip 710 (Switch) in Settings → Vulkan driver; a new driver takes effect at the next start."
new_hint = "El driver elegido se aplica al siguiente inicio del juego. Al cambiarlo, el motor puede reconstruir los shaders; espera a que termine ese proceso."
s = s.replace(old_hint, new_hint)
strings.write_text(s, encoding="utf-8")

hat.parent.mkdir(parents=True, exist_ok=True)
hat.write_text("""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#19090A" android:pathData="M0,0h108v108h-108z"/>
    <path android:fillColor="#E52521"
        android:pathData="M13,67 C14,49 26,31 46,24 C64,18 83,27 91,43 C96,52 97,61 95,68 C88,65 80,63 70,63 L35,72 C26,75 18,73 13,67 Z"/>
    <path android:fillColor="#FF514A"
        android:pathData="M14,65 C31,69 54,57 74,58 C86,58 96,63 101,70 C91,83 70,88 48,84 C30,82 18,76 14,65 Z"/>
    <path android:fillColor="#9F1512"
        android:pathData="M14,65 C34,71 66,56 91,65 C82,60 72,57 60,59 C42,62 26,72 14,65 Z"/>
    <path android:fillColor="#FFFFFF"
        android:pathData="M39,35 C48,28 65,29 73,38 C80,46 76,58 67,63 C58,68 43,64 37,55 C32,48 33,40 39,35 Z"/>
    <path android:fillColor="#B51616"
        android:pathData="M45,39 L68,39 L68,47 L55,47 L55,60 L46,60 L46,47 L45,47 Z"/>
    <path android:fillColor="#FFFFFF"
        android:pathData="M43,36 L71,36 L71,49 L58,49 L58,63 L43,63 L43,47 L43,36 Z M47,40 L47,44 L62,44 L62,45 L67,45 L67,40 Z M47,48 L54,48 L54,59 L50,59 L50,52 L47,52 Z"/>
</vector>
""", encoding="utf-8")

a = adaptive.read_text(encoding="utf-8")
if "@drawable/waa_hat" not in a:
    a = a.replace("@drawable/ic_launcher_foreground", "@drawable/waa_hat")
adaptive.write_text(a, encoding="utf-8")
print("Dying Light: Platinum Edition red branding and in-game assistant removal applied.")


# Add a Vulkan-driver picker to the existing in-game pause/settings menu.
nxroot = root / "vendor/nx2arm"
layout = nxroot / "nxnative/dm/android/overlay_layout.h"
front = nxroot / "nxnative/dm/android/front_android.c"
present = nxroot / "nxnative/dm/android/gfx_vk_present.c"
activity = game
tests = [
    nxroot / "tests/test_overlay_layout.py",
    nxroot / "tests/test_fps_counter_options.py",
]

def replace_once(source: str, old: str, new: str, label: str) -> str:
    if old not in source:
        raise SystemExit(f"WAA driver patch anchor missing ({label}): {old!r}")
    return source.replace(old, new, 1)

h = layout.read_text(encoding="utf-8")
h = replace_once(h,
                 "#define FPSO_DEFAULT (FPSO_ROWS_DEFAULT | FPSO_TL << 5 | FPSO_WHITE << 7 | FPSO_BOX << 10 | FPSO_NORMAL << 13)",
                 "#define FPSO_DEFAULT (FPSO_ROWS_DEFAULT | FPSO_TR << 5 | FPSO_CYAN << 7 | FPSO_THIN << 10 | FPSO_LARGE << 13)",
                 "Odyssey professional FPS counter defaults")
h = replace_once(h, "OVM_MENU_BTN, OVM_AUDIO, OVM_TOUCH,", "OVM_MENU_BTN, OVM_AUDIO, OVM_DRIVER, OVM_TOUCH,", "menu enum")
h = replace_once(h, "#define OVM_PER_TAB 14", "#define OVM_PER_TAB 15", "menu tab capacity")
# The driver belongs to the Game tab beside FPS and resolution, not the Gamepad tab.
import re
def expand_tab_rows(section: str, add_driver: bool) -> str:
    row = 0
    out = []
    for line in section.splitlines(keepends=True):
        match = re.search(r"\{([^{}]+)\}", line)
        if match and "OVM_" in match.group(1):
            values = [v.strip() for v in match.group(1).split(",")]
            if add_driver and row == 1:
                values.append("OVM_DRIVER")
            while len(values) < 15:
                values.append("-1")
            if len(values) > 15:
                raise SystemExit("Overlay menu row exceeds the new 15-item capacity.")
            line = line[:match.start(1)] + ", ".join(values) + line[match.end(1):]
            row += 1
        out.append(line)
    if row != 4:
        raise SystemExit("Expected four overlay tabs while adding the driver row.")
    return "".join(out)
array_start = h.index("static const int OVM_TAB_ITEMS")
linux_start = h.rfind("#ifdef DM_LINUX", 0, array_start)
else_pos = h.index("#else", linux_start)
endif_pos = h.index("#endif", else_pos)
linux_rows = expand_tab_rows(h[linux_start:else_pos], False)
android_rows = expand_tab_rows(h[else_pos:endif_pos], True)
h = h[:linux_start] + linux_rows + android_rows + h[endif_pos:]
h = replace_once(h, "int dm_menu_audio_available(void);\n",
                 "int dm_menu_audio_available(void);\nint dm_menu_driver_available(void);\n", "availability declaration")
h = replace_once(h, "    if (item == OVM_AUDIO && !dm_menu_audio_available()) return -1;\n",
                 "    if (item == OVM_AUDIO && !dm_menu_audio_available()) return -1;\n    if (item == OVM_DRIVER && !dm_menu_driver_available()) return -1;\n", "availability gate")
layout.write_text(h, encoding="utf-8")

f = front.read_text(encoding="utf-8")
f = replace_once(f,
                 """JNIEXPORT void JNICALL Java_org_nx2a_GameFiles_losslessImported(JNIEnv *e, jclass cls) {
    (void)e; (void)cls; dm_overlay_redraw();
}""",
                 """void dm_framegen_imported(void);
JNIEXPORT void JNICALL Java_org_nx2a_GameFiles_losslessImported(JNIEnv *e, jclass cls) {
    (void)e; (void)cls; dm_framegen_imported();
}""",
                 "auto-enable frame generation after a validated DLL import")
f = replace_once(f, "static _Atomic int g_set_overlay = 1, g_set_rumble = 1, g_set_fps;",
                 "static _Atomic int g_set_overlay = 1, g_set_rumble = 1, g_set_fps = 1;",
                 "show FPS counter by default")
f = replace_once(f, "__attribute__((weak)) void dm_overlay_redraw(void) {}",
                 """__attribute__((weak)) void dm_overlay_redraw(void) {}
void dm_framegen_imported(void) { atomic_store(&g_set_framegen, 1); settings_save(); dm_overlay_redraw(); }""",
                 "enable LSFG immediately after validated import")
f = replace_once(f, "static jmethodID g_audio_menu_method;\n",
                 "static jmethodID g_audio_menu_method;\nstatic jmethodID g_driver_menu_method;\n", "JNI method field")
f = replace_once(f, "int dm_menu_audio_available(void) { return g_audio_menu_method != NULL; }\n",
                 "int dm_menu_audio_available(void) { return g_audio_menu_method != NULL; }\nint dm_menu_driver_available(void) { return g_driver_menu_method != NULL; }\n", "availability function")
audio_fn = """static void menu_audio(void) {
    if (!g_host.vm || !g_host.activity || !g_audio_menu_method) return;   JNIEnv *e = NULL; int attached = 0;
    if ((*g_host.vm)->GetEnv(g_host.vm, (void **)&e, JNI_VERSION_1_6) != JNI_OK) {
        if ((*g_host.vm)->AttachCurrentThread(g_host.vm, &e, NULL) != JNI_OK) return;
        attached = 1;
    }
    (*e)->CallVoidMethod(e, g_host.activity, g_audio_menu_method);
    if ((*e)->ExceptionCheck(e)) { (*e)->ExceptionClear(e); LOG("[menu] audio selection is unavailable"); }
    if (attached) (*g_host.vm)->DetachCurrentThread(g_host.vm);
}
"""
driver_fn = audio_fn.replace("menu_audio", "menu_driver").replace("g_audio_menu_method", "g_driver_menu_method").replace("openAudioMenu", "openDriverMenu").replace("audio selection", "driver selection")
f = replace_once(f, audio_fn, audio_fn + driver_fn, "menu callback")
f = replace_once(f, "    else if (item == OVM_AUDIO) { menu_audio(); }\n",
                 "    else if (item == OVM_AUDIO) { menu_audio(); }\n    else if (item == OVM_DRIVER) { menu_driver(); }\n", "menu action")
lookup = 'if (activity_class) g_audio_menu_method = (*env)->GetMethodID(env, activity_class, "openAudioMenu", "()V");'
replacement = lookup + '\n    if (activity_class) g_driver_menu_method = (*env)->GetMethodID(env, activity_class, "openDriverMenu", "()V");'
f = f.replace(lookup, replacement)
front.write_text(f, encoding="utf-8")

v = present.read_text(encoding="utf-8")
v = replace_once(v, "__attribute__((weak)) int dm_menu_audio_available(void) { return 0; }\n",
                 "__attribute__((weak)) int dm_menu_audio_available(void) { return 0; }\n__attribute__((weak)) int dm_menu_driver_available(void) { return 0; }\n", "weak availability")
v = replace_once(v, '    case OVM_AUDIO: return TR("Audio output", "音频输出");\n',
                 '    case OVM_AUDIO: return TR("Audio output", "音频输出");\n    case OVM_DRIVER: return TR("Vulkan driver", "Vulkan 驱动");\n', "menu label")
v = replace_once(v, '    case OVM_EXTERNAL_SIZE:\n    case OVM_AUDIO: return TR("Select", "选择");\n',
                 '    case OVM_EXTERNAL_SIZE:\n    case OVM_AUDIO:\n    case OVM_DRIVER: return TR("Select", "选择");\n', "menu button")
present.write_text(v, encoding="utf-8")

# Kotlin side: show the installed driver list and save the selected path to this game's env.txt.
g = activity.read_text(encoding="utf-8")
g = replace_once(g, "import com.nx.android.data.playback.PackEnvStore\n" if "import com.nx.android.data.playback.PackEnvStore\n" in g else "import com.nx.android.data.PrefsStore\n",
                 "import com.nx.android.data.PrefsStore\nimport com.nx.android.data.playback.PackEnvStore\n" if "import com.nx.android.data.playback.PackEnvStore\n" not in g else "import com.nx.android.data.playback.PackEnvStore\n",
                 "PackEnvStore import") if "import com.nx.android.data.playback.PackEnvStore\n" not in g else g
if "import com.nx.android.domain.drivers.DriverRepository\n" not in g:
    g = replace_once(g, "import com.nx.android.data.playback.PackEnvStore\n",
                     "import com.nx.android.data.playback.PackEnvStore\nimport com.nx.android.domain.drivers.DriverRepository\n",
                     "DriverRepository import")
g = replace_once(g, "    @Inject lateinit var compiler: RuntimeCompiler\n",
                 "    @Inject lateinit var compiler: RuntimeCompiler\n    @Inject lateinit var driverRepository: DriverRepository\n",
                 "driver repository injection")
g = replace_once(g, "    private var audioMenuOpen by mutableStateOf(false)\n",
                 "    private var audioMenuOpen by mutableStateOf(false)\n    private var driverMenuOpen by mutableStateOf(false)\n    private var driverSavedNotice by mutableStateOf(false)\n",
                 "driver dialog state")
# Draw the driver picker and the restart/shader notice beside the existing in-game overlay.
needle = """            // 宿主菜单的「声音输出」叫出来的对话框：列系统给的设备，选了经 JNI 送回宿主（立刻切换）
            if (audioMenuOpen) {
"""
dialog = """            if (driverMenuOpen) {
                val installed = driverRepository.drivers.value
                AlertDialog(
                    onDismissRequest = { driverMenuOpen = false },
                    title = { Text("Controlador Vulkan") },
                    text = {
                        Column {
                            Text("Elige el driver Vulkan para Dying Light: Platinum Edition. Se guarda para el siguiente inicio.")
                            Button(onClick = { saveGameDriver("") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Driver del sistema")
                            }
                            installed.forEach { driver ->
                                Button(onClick = { saveGameDriver(driver.library.absolutePath) },
                                    modifier = Modifier.fillMaxWidth()) {
                                    Text(driver.label)
                                }
                            }
                            if (installed.isEmpty()) Text("No hay drivers adicionales instalados.")
                        }
                    },
                    confirmButton = {
                        Button(onClick = { driverMenuOpen = false }) { Text("Cerrar") }
                    },
                )
            }
            if (driverSavedNotice) {
                AlertDialog(
                    onDismissRequest = { driverSavedNotice = false },
                    title = { Text("Driver guardado") },
                    text = { Text("Sal del juego y vuelve a iniciarlo para aplicar el driver. El motor podrá reconstruir los shaders y mostrar su progreso durante el arranque.") },
                    confirmButton = {
                        Button(onClick = { driverSavedNotice = false }) { Text("Entendido") }
                    },
                )
            }
            // 宿主菜单的「声音输出」叫出来的对话框：列系统给的设备，选了经 JNI 送回宿主（立刻切换）
            if (audioMenuOpen) {
"""
g = replace_once(g, needle, dialog, "driver picker dialog")
# Native pause menu calls this method on the UI thread.
needle = """    /** 宿主菜单的「声音输出」：宿主经 JNI 找到游戏页的这个方法（上游前端的约定），App 弹自己的选设备对话框 */
    fun openAudioMenu() {
        runOnUiThread { audioMenuOpen = true }
    }
"""
addition = needle + """
    /** The in-game pause menu's Vulkan-driver row opens this per-game selector. */
    fun openDriverMenu() {
        runOnUiThread {
            lifecycleScope.launch {
                driverRepository.refresh()
                driverMenuOpen = true
            }
        }
    }

    private fun saveGameDriver(driverPath: String) {
        val pack = packPath?.let(::File)
        if (pack == null || !pack.isDirectory) {
            driverMenuOpen = false
            Toast.makeText(this, "No se encontró el paquete del juego.", Toast.LENGTH_LONG).show()
            return
        }
        val (language, _) = PackEnvStore.current(pack)
        PackEnvStore.set(pack, language, driverPath)
        driverMenuOpen = false
        driverSavedNotice = true
    }
"""
g = replace_once(g, needle, addition, "driver callback methods")
activity.write_text(g, encoding="utf-8")

# Keep source-level menu layout tests in step with the new row.
for test in tests:
    if test.is_file():
        t = test.read_text(encoding="utf-8")
        t = t.replace("OVM_TABS == 4 && OVM_PER_TAB == 14 && OVM_ROWS == 16",
                      "OVM_TABS == 4 && OVM_PER_TAB == 15 && OVM_ROWS == 17")
        t = t.replace("ov_menu_item(3, 15) == OVM_RESUME", "ov_menu_item(3, 16) == OVM_RESUME")
        t = t.replace("fourteen logical rows each", "fifteen logical rows each")
        t = t.replace("fpso_pos(o) == FPSO_TL && fpso_colour(o) == FPSO_WHITE && fpso_outline(o) == FPSO_BOX && fpso_size(o) == FPSO_NORMAL",
                      "fpso_pos(o) == FPSO_TR && fpso_colour(o) == FPSO_CYAN && fpso_outline(o) == FPSO_THIN && fpso_size(o) == FPSO_LARGE")
        t = t.replace(
            "ov_menu_item(0, 9) == OVM_AUDIO && ov_menu_item(0, 10) == OVM_DRIVER && ov_menu_item(0, 11) == -1",
            "ov_menu_item(0, 9) == OVM_AUDIO && ov_menu_item(0, 10) == -1",
        )
        t = t.replace(
            "ov_menu_item(0, 8) == OVM_PAD && ov_menu_item(0, 9) == OVM_AUDIO && ov_menu_item(0, 10) == OVM_DRIVER && ov_menu_item(0, 11) == -1",
            "ov_menu_item(0, 8) == OVM_PAD && ov_menu_item(0, 9) == OVM_AUDIO && ov_menu_item(0, 10) == -1",
        )
        t = t.replace("ov_menu_item(1, 14) == OVM_EXTERNAL_SIZE",
                      "ov_menu_item(1, 14) == OVM_EXTERNAL_SIZE && ov_menu_item(1, 15) == OVM_DRIVER")
        test.write_text(t, encoding="utf-8")

print("WAA in-game Vulkan-driver picker applied.")


# Dying Light: keep native right-side camera control.
# Keep the native right-stick input path; only suppress its artwork when half-screen touch mode is active.
profile = nxroot / "nxnative/dm/games/01008C8012920000/android.tsv"
ptext = profile.read_text(encoding="utf-8")
# Dying Light keeps the standard right-stick camera control; no Odyssey swipe mode.

v = present.read_text(encoding="utf-8")
v = replace_once(
    v,
    'const ov_ctl *c = &L[t->sp[j].ctl]; if (ov_off(c)) continue;',
    'const ov_ctl *c = &L[t->sp[j].ctl]; if (ov_off(c) || (c->kind == OV_STICK_R && dm_overlay_stick_zone())) continue;',
    "hide right-stick theme decorations",
)
v = replace_once(
    v,
    'const ov_ctl *c = &L[i]; if (c->kind == OV_MENU || ov_off(c)) continue;',
    'const ov_ctl *c = &L[i]; if (c->kind == OV_MENU || ov_off(c) || (c->kind == OV_STICK_R && dm_overlay_stick_zone())) continue;',
    "hide right-stick themed sprites",
)
v = replace_once(
    v,
    'const ov_ctl *c = &OV_CTLS[i]; float b[4]; ov_box(c, W, H, b); if (ov_off(c)) continue;',
    'const ov_ctl *c = &OV_CTLS[i]; float b[4]; ov_box(c, W, H, b); if (ov_off(c) || (c->kind == OV_STICK_R && dm_overlay_stick_zone())) continue;',
    "hide right-stick fallback artwork",
)
present.write_text(v, encoding="utf-8")
print("Dying Light standard camera-stick controls preserved.")


# Dying Light controller theme: render translucent charcoal controls.
theme_dir = nxroot / "nxnative/dm/android/themes/smo"
glass_css = """
/* COMT_ODY_GLASS_BEGIN */
:root { color-scheme: dark; }
button[aria-label] {
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  background: linear-gradient(155deg, rgba(46,58,76,.88), rgba(10,15,25,.94)) !important;
  border: 1.5px solid rgba(221,236,255,.62) !important;
  border-radius: 22px !important;
  box-shadow: inset 0 1px 0 rgba(255,255,255,.24), inset 0 -5px 12px rgba(0,0,0,.22), 0 7px 18px rgba(0,0,0,.48) !important;
  color: #f4f7ff !important;
  text-shadow: 0 1px 4px rgba(0,0,0,.55);
  transition: filter .12s ease, transform .12s ease;
}
button[aria-label]:active {
  filter: brightness(1.2);
  box-shadow: inset 0 2px 8px rgba(0,0,0,.34), 0 2px 7px rgba(0,0,0,.4) !important;
}
button[aria-label] > span[aria-hidden="true"] {
  background: linear-gradient(135deg, rgba(255,255,255,.22), rgba(255,255,255,.015)) !important;
  opacity: .8 !important;
}
/* Shoulder buttons: compact metallic capsules with coral edge. */
button[aria-label="ZL trigger"], button[aria-label="ZR trigger"] {
  border-color: rgba(255,104,119,.94) !important;
  border-radius: 999px !important;
  background: linear-gradient(180deg, rgba(75,35,51,.96), rgba(25,17,29,.96)) !important;
}
button[aria-label="L button"], button[aria-label="R button"] {
  border-radius: 999px !important;
}
/* Face buttons: dark glass discs with restrained Nintendo-inspired accents. */
button[aria-label="A button"], button[aria-label="B button"],
button[aria-label="X button"], button[aria-label="Y button"] {
  border-radius: 50% !important;
  background: radial-gradient(circle at 35% 25%, rgba(74,91,117,.98), rgba(13,20,33,.98)) !important;
  border: 2px solid rgba(229,239,255,.78) !important;
  color: #f8fbff !important;
  box-shadow: inset 0 2px 4px rgba(255,255,255,.22), 0 6px 14px rgba(0,0,0,.52) !important;
}
button[aria-label="A button"] { outline: 2px solid rgba(255,91,105,.75); outline-offset: -5px; }
button[aria-label="B button"] { outline: 2px solid rgba(255,193,77,.75); outline-offset: -5px; }
button[aria-label="X button"] { outline: 2px solid rgba(90,176,255,.8); outline-offset: -5px; }
button[aria-label="Y button"] { outline: 2px solid rgba(91,215,161,.8); outline-offset: -5px; }
/* Left analog: clean dark ring and a bright, tactile center. */
button[aria-label="Left stick"] {
  border-radius: 50% !important;
  background: radial-gradient(circle, rgba(58,75,99,.66), rgba(8,13,23,.92)) !important;
  border: 2px solid rgba(214,230,255,.52) !important;
  box-shadow: inset 0 0 0 8px rgba(255,255,255,.035), inset 0 8px 20px rgba(0,0,0,.52), 0 8px 20px rgba(0,0,0,.5) !important;
}
button[aria-label="Left stick"] svg circle:first-of-type {
  fill: rgba(36,55,78,.9) !important;
  stroke: rgba(211,229,255,.36) !important;
}
button[aria-label="Left stick"] svg path { opacity: .16 !important; }
button[aria-label="Left stick"] > span:nth-of-type(3) {
  background: linear-gradient(145deg, #f5f8ff, #9eafc8) !important;
  border: 2px solid rgba(255,255,255,.9) !important;
  box-shadow: inset 0 0 0 4px rgba(255,91,105,.9), 0 5px 13px rgba(0,0,0,.55) !important;
}
/* D-pad: compact rounded keys with crisp symbols. */
button[aria-label^="D-pad"] {
  border-radius: 13px !important;
  background: linear-gradient(145deg, rgba(47,61,82,.96), rgba(12,18,30,.98)) !important;
  border: 1.5px solid rgba(225,237,255,.64) !important;
}
button[aria-label^="D-pad"] svg { filter: brightness(0) invert(1); }
/* Utility and menu keys. */
button[aria-label="Minus button"], button[aria-label="Plus button"],
button[aria-label^="Emulator settings"] {
  background: linear-gradient(145deg, rgba(47,61,82,.95), rgba(12,18,30,.98)) !important;
  border: 1.5px solid rgba(225,237,255,.7) !important;
  border-radius: 999px !important;
}
button[aria-label="L3, left stick click"], button[aria-label="R3, right stick click"] {
  border-radius: 50% !important;
  background: linear-gradient(145deg, rgba(57,78,107,.96), rgba(11,19,32,.98)) !important;
  border: 2px solid rgba(108,184,255,.9) !important;
}
/* COMT_ODY_GLASS_END */
"""
for artboard in (theme_dir / "phone.dc.html", theme_dir / "tablet.dc.html"):
    if not artboard.is_file():
        raise SystemExit(f"Missing Odyssey theme artboard: {artboard}")
    html = artboard.read_text(encoding="utf-8")
    if "COMT_ODY_GLASS_BEGIN" not in html:
        if "</style>" not in html:
            raise SystemExit(f"Theme style anchor missing: {artboard.name}")
        html = html.replace("</style>", glass_css + "\n</style>", 1)
    artboard.write_text(html, encoding="utf-8")
print("Controller artboards updated; atlases will be rendered in the workflow.")

# The upstream phone artboard is large; render its atlas at 2x instead of 3x
# in CI to avoid Chromium's 180-second screenshot timeout on hosted runners.
renderer = nxroot / "devtools/theme_render.py"
if renderer.is_file():
    renderer_text = renderer.read_text(encoding="utf-8")
    old_layouts = "LAYOUTS = {'tablet': 2, 'phone': 3}"
    new_layouts = "LAYOUTS = {'tablet': 2, 'phone': 2}"
    if old_layouts in renderer_text:
        renderer_text = renderer_text.replace(old_layouts, new_layouts, 1)
    elif new_layouts not in renderer_text:
        raise SystemExit("Could not set safe phone atlas render scale.")
    renderer.write_text(renderer_text, encoding="utf-8")
