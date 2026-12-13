#!/usr/bin/env python3
"""Apply the ComT-Deluxe single-game customization to the pinned nx2Arm source."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "vendor" / "nx2arm"
TITLE_ID = "0100152000022000"

def replace_once(relative: str, old: str, new: str) -> None:
    path = ENGINE / relative
    if not path.is_file():
        raise SystemExit(f"Missing nx2Arm source file: {path}")
    source = path.read_text(encoding="utf-8")
    if new in source:
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one patch point in {relative}, found {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")

# Shared identity used by the library and the port screen.
identity = ENGINE / "android/app/src/main/java/com/nx/android/comt/ComTGame.kt"
identity.parent.mkdir(parents=True, exist_ok=True)
identity.write_text(
    """package com.nx.android.comt

/** The one and only game exposed by the ComT-Deluxe launcher. */
internal object ComTGame {
    const val TITLE_ID = "0100152000022000"
    const val DISPLAY_NAME = "Mario Kart 8 Deluxe"
}
""",
    encoding="utf-8",
)

replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "package com.nx.android.feature.library\n",
    "package com.nx.android.feature.library\n\nimport com.nx.android.comt.ComTGame\n",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "    val visible = uiState?.games ?: lib.visible()\n    val heroIndex = uiState?.heroIndex ?: lib.heroIndex",
    "    // ComT-Deluxe is intentionally a one-game launcher, not a multi-game catalogue.\n"
    "    val visible = (uiState?.games ?: lib.visible()).filter {\n"
    "        it.titleId.equals(ComTGame.TITLE_ID, ignoreCase = true)\n"
    "    }\n"
    "    val heroIndex = 0",
)

replace_once(
    "android/app/src/main/java/com/nx/android/feature/builds/BuildsScreen.kt",
    "package com.nx.android.feature.builds\n",
    "package com.nx.android.feature.builds\n\nimport com.nx.android.comt.ComTGame\n",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/builds/BuildsScreen.kt",
    "    val storageOk = actions.storageOk()\n"
    "    val canStart = f.isFile && f.canRead() && envReady && storageOk && !port.running && keys.isNotBlank() && status != GameStatus.PORTING\n"
    "    val info = viewModel.gameInfo.info",
    "    val storageOk = actions.storageOk()\n"
    "    val info = viewModel.gameInfo.info\n"
    "    val isComTGame = info?.titleId?.equals(ComTGame.TITLE_ID, ignoreCase = true) == true\n"
    "    // Do not let a different title be ported from this single-game app.\n"
    "    val canStart = f.isFile && f.canRead() && envReady && storageOk && !port.running && "
    "keys.isNotBlank() && status != GameStatus.PORTING && isComTGame",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/builds/BuildsScreen.kt",
    "            TargetIdentity(f, info, status, lib.portOf(f))",
    "            TargetIdentity(f, info, status, lib.portOf(f))\n"
    "            if (info != null && !isComTGame) {\n"
    "                Text(\n"
    "                    stringResource(R.string.comt_wrong_game),\n"
    "                    style = MaterialTheme.typography.bodySmall,\n"
    "                    color = NxPalette.Danger,\n"
    "                    fontSize = 11.sp,\n"
    "                )\n"
    "            }",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/builds/BuildsScreen.kt",
    "                        QuietButton(stringResource(R.string.builds_game_list), onClick = onOpenGameList)\n",
    "",
)

strings = ENGINE / "android/app/src/main/res/values/strings.xml"
xml = strings.read_text(encoding="utf-8")
xml = xml.replace(
    '<string name="app_name" translatable="false">nx2arm</string>',
    '<string name="app_name" translatable="false">ComT-Deluxe</string>',
    1,
)
if 'name="comt_wrong_game"' not in xml:
    anchor = '<string name="app_name" translatable="false">ComT-Deluxe</string>'
    if anchor not in xml:
        raise SystemExit("Could not find app_name resource to add ComT-Deluxe warning")
    xml = xml.replace(
        anchor,
        anchor + '\n    <string name="comt_wrong_game">ComT-Deluxe only supports Mario Kart 8 Deluxe (0100152000022000). Select your own copy of that game.</string>',
        1,
    )
strings.write_text(xml, encoding="utf-8")

gradle = ENGINE / "android/app/build.gradle.kts"
g = gradle.read_text(encoding="utf-8")
if 'applicationId = "com.nx.arm"' in g:
    g = g.replace('applicationId = "com.nx.arm"', 'applicationId = "com.lixmodz.comtdeluxe"', 1)
elif 'applicationId = "com.lixmodz.comtdeluxe"' not in g:
    raise SystemExit("Could not locate Android applicationId")
gradle.write_text(g, encoding="utf-8")

# The launcher shell is portrait; the separate game activity remains landscape.
replace_once(
    "android/app/src/main/AndroidManifest.xml",
    'android:name=".MainActivity"\n            android:launchMode="singleTop"\n            android:screenOrientation="sensorLandscape"',
    'android:name=".MainActivity"\n            android:launchMode="singleTop"\n            android:screenOrientation="portrait"',
)
replace_once(
    "android/app/src/main/java/com/nx/android/MainActivity.kt",
    "                    if (open) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT\n"
    "                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE",
    "                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT",
)

# Limit the separately imported profile archive to Mario Kart 8 Deluxe only.
# nx2Arm normally packages every supported title; ComT-Deluxe must ship a one-title profile.
assets_builder = ENGINE / "packaging/android-apk/build_assets.py"
builder_source = assets_builder.read_text(encoding="utf-8")
old_profiles = (
    "    profiles_manifest, profiles_zip = cut_profiles(tree_src / 'nxnative/dm/games', profiles_out(cache),\n"
    "                                                   revision=revision if revision.is_file() else None)"
)
new_profiles = (
    "    selected_profiles = cache / 'comt-selected-profiles'\n"
    "    if selected_profiles.exists():\n"
    "        shutil.rmtree(selected_profiles)\n"
    "    selected_profiles.mkdir(parents=True, exist_ok=True)\n"
    "    shutil.copytree(tree_src / 'nxnative/dm/games' / '0100152000022000', selected_profiles / '0100152000022000')\n"
    "    profiles_manifest, profiles_zip = cut_profiles(selected_profiles, profiles_out(cache),\n"
    "                                                   revision=revision if revision.is_file() else None)"
)
if old_profiles not in builder_source:
    raise SystemExit("Could not locate the upstream game-profile packaging step")
builder_source = builder_source.replace(old_profiles, new_profiles, 1)
assets_builder.write_text(builder_source, encoding="utf-8")

# ComT-Deluxe visual identity: a consistent violet palette across every launcher screen.
replace_once(
    "android/app/src/main/java/com/nx/android/core/ui/theme/Theme.kt",
    """object NxPalette {
    val Background = Color(0xFF0E0E0F)
    val Surface = Color(0xFF1A1A1C)
    val Cream = Color(0xFFFFF0D6)
    val Brand = Color(0xFFFF8A00)
    val Ready = Color(0xFF40D678)
    val Building = Color(0xFFFFC73D)
    val Unbuilt = Color(0xFF91949B)
    val Danger = Color(0xFFFF6B66)
}""",
    """object NxPalette {
    val Background = Color(0xFF100A1F)
    val Surface = Color(0xFF1B1230)
    val Cream = Color(0xFFE9D5FF)
    val Brand = Color(0xFF9B5DE5)
    val Ready = Color(0xFF55D6A2)
    val Building = Color(0xFFF5C26B)
    val Unbuilt = Color(0xFF9B91AA)
    val Danger = Color(0xFFFF6B81)
}""",
)

# Portrait settings: horizontal category chips, with full-width content below.
replace_once(
    "android/app/src/main/java/com/nx/android/feature/settings/SettingsScreen.kt",
    "import androidx.compose.foundation.verticalScroll\n",
    "import androidx.compose.foundation.horizontalScroll\nimport androidx.compose.foundation.rememberScrollState\nimport androidx.compose.foundation.verticalScroll\n",
)
settings_file = ENGINE / "android/app/src/main/java/com/nx/android/feature/settings/SettingsScreen.kt"
settings_source = settings_file.read_text(encoding="utf-8")
old_settings_layout = """            Row(Modifier.fillMaxSize()) {
                // 左栏：分区条目（圆角 10，选中是奶油底 + 深色字，与 App 里的选择药丸同一套）
                Column(
                    Modifier.width(150.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsSection.entries.forEach { s ->
                        RailItem(stringResource(s.title), s == section) { onSelectSection(s) }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when (section) {
                        SettingsSection.ENVIRONMENT -> EnvironmentSection(ob, build, actions, onRequest)
                        SettingsSection.STORAGE -> StorageSection(storageViewModel)
                        SettingsSection.BUILD_CORES -> BuildCoresSection(onOpenCommunity = onOpenCommunity)
                        SettingsSection.DRIVERS -> DriversSection(drivers, driverRepository, actions, onRequest, onDrivers)
                        SettingsSection.AGENT -> AgentSettingsSection(agentViewModel)
                        SettingsSection.ABOUT -> AboutSection(ob, update, actions)
                    }
                }
            }
"""
new_settings_layout = """            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsSection.entries.forEach { s ->
                        val label = when (s) {
                            SettingsSection.ENVIRONMENT -> "KEYS + FIRMWARE"
                            SettingsSection.STORAGE -> "STORAGE"
                            SettingsSection.DRIVERS -> "DRIVERS"
                            SettingsSection.BUILD_CORES -> "BUILD"
                            SettingsSection.AGENT -> "ASSISTANT"
                            SettingsSection.ABOUT -> "⚙ AJUSTES"
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (s == section) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (s == section) NxPalette.Brand else Color.Transparent)
                                .clickable { onSelectSection(s) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when (section) {
                        SettingsSection.ENVIRONMENT -> EnvironmentSection(ob, build, actions, onRequest)
                        SettingsSection.STORAGE -> StorageSection(storageViewModel)
                        SettingsSection.BUILD_CORES -> BuildCoresSection(onOpenCommunity = onOpenCommunity)
                        SettingsSection.DRIVERS -> DriversSection(drivers, driverRepository, actions, onRequest, onDrivers)
                        SettingsSection.AGENT -> AgentSettingsSection(agentViewModel)
                        SettingsSection.ABOUT -> AboutSection(ob, update, actions)
                    }
                }
            }
"""
if old_settings_layout not in settings_source:
    raise SystemExit("Could not locate portrait settings layout")
settings_file.write_text(settings_source.replace(old_settings_layout, new_settings_layout, 1), encoding="utf-8")

# The empty home screen gets a direct Folder Game button; it opens the real nx2Arm game-file picker.
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "package com.nx.android.feature.library\n",
    "package com.nx.android.feature.library\n\nimport androidx.compose.foundation.background\nimport androidx.compose.foundation.clickable\nimport androidx.compose.foundation.shape.RoundedCornerShape\nimport androidx.compose.ui.draw.clip\nimport androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.text.font.FontWeight\nimport com.nx.android.core.ui.theme.NxPalette\n",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    """internal fun LibraryContent(
    entries: List<GameEntry>,
    heroIndex: Int,
    statusOf: (GameEntry) -> GameStatus,
    profileOf: (String) -> GameProfile? = { null },
    portProgress: Float,
    actions: LibraryActions,
    navActive: Boolean = false,
    padConnected: Boolean = false,
    onOpenAgent: () -> Unit = {},
    agentVisible: Boolean = true,
) {""",
    """internal fun LibraryContent(
    entries: List<GameEntry>,
    heroIndex: Int,
    statusOf: (GameEntry) -> GameStatus,
    profileOf: (String) -> GameProfile? = { null },
    portProgress: Float,
    actions: LibraryActions,
    navActive: Boolean = false,
    padConnected: Boolean = false,
    onOpenAgent: () -> Unit = {},
    agentVisible: Boolean = true,
    onFolderGame: () -> Unit = {},
) {""",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "        onOpenAgent = onOpenAgent,\n        agentVisible = agentVisible,\n    )",
    "        onOpenAgent = onOpenAgent,\n        agentVisible = agentVisible,\n        onFolderGame = onGoBuilds,\n    )",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "                        EmptyCopy(Alignment.Start, TextAlign.Start)",
    """                        Column(horizontalAlignment = Alignment.Start) {
                            EmptyCopy(Alignment.Start, TextAlign.Start)
                            Spacer(Modifier.height(14.dp))
                            ComTFolderButton(onFolderGame)
                        }""",
)
replace_once(
    "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt",
    "                            EmptyCopy(Alignment.CenterHorizontally, TextAlign.Center)",
    """                            EmptyCopy(Alignment.CenterHorizontally, TextAlign.Center)
                            Spacer(Modifier.height(14.dp))
                            ComTFolderButton(onFolderGame)""",
)
library_screen = ENGINE / "android/app/src/main/java/com/nx/android/feature/library/LibraryScreen.kt"
library_source = library_screen.read_text(encoding="utf-8")
folder_button = """@Composable
private fun ComTFolderButton(onClick: () -> Unit) {
    Text(
        "FOLDER GAME  ·  SELECT GAME FILE",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(NxPalette.Brand)
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

"""
anchor = "/** 预览：有游戏的库页"
if folder_button not in library_source:
    if anchor not in library_source:
        raise SystemExit("Could not find LibraryScreen preview insertion point")
    library_source = library_source.replace(anchor, folder_button + anchor, 1)
    library_screen.write_text(library_source, encoding="utf-8")

# Purple in-game pause menu; expose the existing engine controls with clear labels.
replace_once(
    "nxnative/dm/android/gfx_vk_present.c",
    "static const uint8_t C_WHITE[4] = {255, 255, 255, 255}, C_ACCENT[4] = {255, 60, 142, 255}, C_HOT[4] = {255, 64, 48, 255};",
    "static const uint8_t C_WHITE[4] = {255, 255, 255, 255}, C_ACCENT[4] = {168, 85, 247, 255}, C_HOT[4] = {255, 64, 96, 255};",
)
replace_once(
    "nxnative/dm/android/gfx_vk_present.c",
    "static const uint8_t C_BG[4] = {14, 14, 20, 236}, C_LINE[4] = {255, 255, 255, 40}, C_HI[4] = {255, 255, 255, 34}, C_DIM[4] = {200, 200, 210, 255}, C_OFF[4] = {80, 80, 92, 255},\n                     C_KNOB_OFF[4] = {215, 215, 222, 255};",
    "static const uint8_t C_BG[4] = {22, 12, 38, 242}, C_LINE[4] = {168, 85, 247, 100}, C_HI[4] = {168, 85, 247, 58}, C_DIM[4] = {210, 195, 230, 255}, C_OFF[4] = {82, 62, 110, 255},\n                     C_KNOB_OFF[4] = {225, 210, 245, 255};",
)
replace_once("nxnative/dm/android/gfx_vk_present.c", 'case OVM_MODE: return TR("Mode", "模式");', 'case OVM_MODE: return TR("Resolution", "分辨率");')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'case OVM_ROW_SOC: return TR("SOC row", "SoC 行");', 'case OVM_ROW_SOC: return TR("CPU/GPU temp", "CPU/GPU 温度");')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'case OVM_ROW_BAT: return TR("BAT row", "电量行");', 'case OVM_ROW_BAT: return TR("Battery temp", "电池温度");')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'case OVM_DISPLAY: return TR("Display", "画面");', 'case OVM_DISPLAY: return TR("Screen mode", "画面模式");')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'static const char *ovm_mode(int i) { return i ? TR("Docked", "底座") : TR("Handheld", "掌机"); }', 'static const char *ovm_mode(int i) { return i ? "1080p" : "720p"; }')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'static const char *ovm_display(int i) { return i == OV_STRETCH ? TR("Stretch", "拉伸") : i == OV_FILL ? TR("Fill", "填充") : TR("Fit", "适应"); }', 'static const char *ovm_display(int i) { return i == OV_STRETCH ? TR("Stretched", "拉伸") : i == OV_FILL ? TR("Full screen", "全屏") : TR("Keep aspect", "保持比例"); }')
replace_once("nxnative/dm/android/gfx_vk_present.c", '#define OV_FPS_CHARS "0123456789 FPS-CBATOURNIQM.DELGVY渲染显示提交"', '#define OV_FPS_CHARS "0123456789 FPS-CBATOURNIQM.DELGVY/渲染显示提交"')
replace_once("nxnative/dm/android/gfx_vk_present.c", 'snprintf(rows[nr++], 32, "SOC %dC", soc);', 'snprintf(rows[nr++], 32, "CPU/GPU %dC", soc);')

# The optional shared ImGui menu uses the same violet accent if that backend is selected.
dmui = ENGINE / "nxnative/dm/menu/dmui.c"
dmui_source = dmui.read_text(encoding="utf-8")
dmui_old = "255u | 60u << 8 | 142u << 16"
if dmui_old in dmui_source:
    dmui.write_text(dmui_source.replace(dmui_old, "168u | 85u << 8 | 247u << 16"), encoding="utf-8")

# Launch the prepared Mario Kart port automatically after a successful first preparation,
# and return directly to it on later launcher-icon entries.
main_activity = ENGINE / "android/app/src/main/java/com/nx/android/MainActivity.kt"
main_source = main_activity.read_text(encoding="utf-8")
old_entry = "        if (isLauncherEntry(intent) && player.processAlive(this)) GameActivity.resume(this)"
new_entry = (
    "        if (isLauncherEntry(intent) && player.processAlive(this)) GameActivity.resume(this)\n"
    "        else if (isLauncherEntry(intent) && prefs.bool(PrefsStore.OB_COMPLETED)) autoLaunchComTGame()"
)
if old_entry not in main_source:
    raise SystemExit("Could not locate launcher-entry resume point")
main_source = main_source.replace(old_entry, new_entry, 1)
old_new_intent = "        if (isLauncherEntry(intent) && player.processAlive(this)) GameActivity.resume(this)"
if old_new_intent not in main_source:
    raise SystemExit("Could not locate onNewIntent launcher-entry point")
main_source = main_source.replace(old_new_intent, new_entry, 1)
shortcut_anchor = "    private fun onShortcut(titleId: String) {"
auto_method = """    private fun autoLaunchComTGame() {
        // A remembered, valid pack is the only trigger: a fresh install still opens Folder Game.
        if (!resolveShortcutByMemory("0100152000022000")) return
    }

"""
if auto_method not in main_source:
    if shortcut_anchor not in main_source:
        raise SystemExit("Could not find auto-launch method insertion point")
    main_source = main_source.replace(shortcut_anchor, auto_method + shortcut_anchor, 1)

old_start = """                PortService.start(this, file.absolutePath, prefs.keys,
                                  cfg.touch, cfg.fps60, cfg.experimental, cfg.aliasHeadroom,
                                  cfg.sharedFont, firmwareRepo.folder ?: "", cfg.mtReplay, packDir, cfg.lowMem,
                                  cfg.buildCore)"""
new_start = old_start + """
                lifecycleScope.launch {
                    snapshotFlow { port.running }.first { it }
                    snapshotFlow { port.running }.first { !it }
                    if (port.phase == PortPhase.DONE) {
                        library.rescan()
                        val games = snapshotFlow { library.scanning to library.games }
                            .filter { (scanning, games) -> scanning || games.isNotEmpty() }
                            .map { (scanning, games) -> if (scanning) null else games }
                            .filterNotNull()
                            .first()
                        val pack = games.firstOrNull {
                            it.titleId.equals("0100152000022000", ignoreCase = true)
                        }?.pack
                        if (pack != null) runGate(pack.pack, pack.name)
                    }
                }"""
if old_start not in main_source:
    raise SystemExit("Could not locate port start call for auto-launch")
main_source = main_source.replace(old_start, new_start, 1)
main_activity.write_text(main_source, encoding="utf-8")

print("ComT-Deluxe single-game portrait patch applied.")
print(f"Allowed Title ID: {TITLE_ID}")
print("Library filter, build validation, app label and package ID are customized.")

# Replace the generic multi-game header with a compact ComT-Deluxe portrait header.
app_root = ENGINE / "android/app/src/main/java/com/nx/android/app/AppRoot.kt"
source = app_root.read_text(encoding="utf-8")
start = source.index("@Composable\nprivate fun TopBar(")
end = source.index("/** The port's progress", start)
new_top_bar = r'''@Composable
private fun TopBar(
    selected: Int, onSelect: (Tab) -> Unit, onRefresh: () -> Unit,
    onImportPack: () -> Unit,
    onSettings: () -> Unit,
    onFaq: () -> Unit,
    chip: EnvCheck.Chip, onChip: () -> Unit
) {
    val time by produceState(initialValue = "") {
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            value = format.format(Date())
            delay(10_000)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NxPalette.Background)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_launcher_mark), null, Modifier.size(42.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    "ComT-Deluxe",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "MARIO KART 8 DELUXE",
                    style = MaterialTheme.typography.labelSmall,
                    color = NxPalette.Brand,
                    fontWeight = FontWeight.Bold,
                )
            }
            TopIcon(Icons.Filled.Refresh, stringResource(R.string.app_refresh_library), onRefresh)
            TopIcon(Icons.Filled.Settings, stringResource(R.string.app_tab_settings), onSettings)
            TopIcon(Icons.Filled.HelpOutline, stringResource(R.string.app_faq), onFaq)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEachIndexed { i, t ->
                val active = i == selected
                val label = if (t == Tab.LIBRARY) "FOLDER GAME" else "PREPARAR"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) NxPalette.Brand.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onSelect(t) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) NxPalette.Brand else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(time, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            EnvChip(chip, onChip)
            Spacer(Modifier.weight(1f))
            Text("UN SOLO JUEGO", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

'''
source = source[:start] + new_top_bar + source[end:]
app_root.write_text(source, encoding="utf-8")
