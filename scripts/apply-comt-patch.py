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
old_profiles = "    profiles_manifest, profiles_zip = cut_profiles(REPO / 'nxnative/dm/games', profiles_out(cache))"
new_profiles = (
    "    selected_profiles = cache / 'comt-selected-profiles'\n"
    "    if selected_profiles.exists():\n"
    "        shutil.rmtree(selected_profiles)\n"
    "    selected_profiles.mkdir(parents=True, exist_ok=True)\n"
    "    shutil.copytree(REPO / 'nxnative/dm/games' / '0100152000022000', "
    "selected_profiles / '0100152000022000')\n"
    "    profiles_manifest, profiles_zip = cut_profiles(selected_profiles, profiles_out(cache))"
)
if old_profiles not in builder_source:
    raise SystemExit("Could not locate the upstream game-profile packaging step")
builder_source = builder_source.replace(old_profiles, new_profiles, 1)
assets_builder.write_text(builder_source, encoding="utf-8")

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
                val label = if (t == Tab.LIBRARY) "MI JUEGO" else "PREPARAR"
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
