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
    'android:name=".MainActivity"\\n            android:launchMode="singleTop"\\n            android:screenOrientation="sensorLandscape"',
    'android:name=".MainActivity"\\n            android:launchMode="singleTop"\\n            android:screenOrientation="portrait"',
)
replace_once(
    "android/app/src/main/java/com/nx/android/MainActivity.kt",
    "                    if (open) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT\\n"
    "                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE",
    "                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT",
)

print("ComT-Deluxe single-game portrait patch applied.")
print(f"Allowed Title ID: {TITLE_ID}")
print("Library filter, build validation, app label and package ID are customized.")
