#!//usr/bin/env bash
# Dying Light diagnostic build: include lifecycle and bounded logcat snapshots in the APK.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NX="$ROOT/vendor/nx2arm/android/app/src/main/java/com/nx/android"
SERVICE="$NX/PortService.kt"
RUNNER="$NX/data/PortRunner.kt"
[[ -f "$SERVICE" && -f "$RUNNER" ]] || { echo "Nx2Arm Android source is missing" >&2; exit 1; }

python3 - "$SERVICE" "$RUNNER" <<'PY'
from pathlib import Path
import sys

service = Path(sys.argv[1])
runner = Path(sys.argv[2])
s = service.read_text()
r = runner.read_text()
game = service.parent / "game" / "GameActivity.kt"
if not game.is_file():
    raise SystemExit(f"GameActivity source missing: {game}")
g = game.read_text()

# Diagnostics inside Nx2Arm's :play process, in its own AppLog.
game_patches = [
    ('        AppLog.init(this)\n',
     '        AppLog.init(this)\n        AppLog.line("[DLY-LAUNCH] GameActivity.onCreate process=:play savedState=${savedInstanceState != null}")\n'),
    ('        configChoice = intent.getStringExtra(EXTRA_CONFIG).orEmpty()\n',
     '        configChoice = intent.getStringExtra(EXTRA_CONFIG).orEmpty()\n        AppLog.line("[DLY-LAUNCH] intent pack=${packPath} titleId=${packTitleId} name=${packName} rebuild=${forceRebuild} config=${configChoice}")\n'),
    ('        if (hostRunning) { installGameUi(); setupExternalDisplay(); return }',
     '        if (hostRunning) { AppLog.line("[DLY-LAUNCH] hostRunning=true; restoring existing game UI"); installGameUi(); setupExternalDisplay(); return }'),
    ('        if (packPath.isNullOrEmpty()) {\n            toast(locale.str(R.string.game_no_game_to_run)); endProcess(); return\n        }',
     '        if (packPath.isNullOrEmpty()) {\n            AppLog.line("[DLY-LAUNCH][ERROR] empty pack path; finishing :play")\n            toast(locale.str(R.string.game_no_game_to_run)); endProcess(); return\n        }'),
    ('    private fun startPrepare() {\n        if (prepareJob?.isActive == true) return',
     '    private fun startPrepare() {\n        if (prepareJob?.isActive == true) { AppLog.line("[DLY-LAUNCH] startPrepare skipped: job already active"); return }'),
    ('        preparePhase = PreparePhase.RUNNING\n        prepareStep = ""',
     '        AppLog.line("[DLY-LAUNCH] Runtime preparation started pack=${pack} titleId=${packTitleId}")\n        preparePhase = PreparePhase.RUNNING\n        prepareStep = ""'),
    ('            val outcome = prepareRuntime(File(pack))\n            withContext(Dispatchers.Main) {',
     '            val outcome = prepareRuntime(File(pack))\n            AppLog.line("[DLY-LAUNCH] Runtime preparation finished ok=${outcome.ok} host=${outcome.hostPath} reason=${outcome.reason}")\n            withContext(Dispatchers.Main) {'),
    ('                    prepareReason = outcome.reason\n',
     '                    prepareReason = outcome.reason\n                    AppLog.line("[DLY-LAUNCH][ERROR] Runtime preparation failed: ${outcome.reason}")\n'),
    ('    private fun startGame(host: String) {\n        preparePhase = PreparePhase.IDLE\n        try {\n            System.load(host)',
     '    private fun startGame(host: String) {\n        AppLog.line("[DLY-LAUNCH] startGame host=${host} pack=${packPath} titleId=${packTitleId}")\n        preparePhase = PreparePhase.IDLE\n        try {\n            System.load(host)\n            AppLog.line("[DLY-LAUNCH] System.load succeeded: ${host}")'),
    ('        } catch (t: Throwable) {\n            preparePhase = PreparePhase.FAILED',
     '        } catch (t: Throwable) {\n            AppLog.line("[DLY-LAUNCH][ERROR] System.load failed: " + android.util.Log.getStackTraceString(t))\n            preparePhase = PreparePhase.FAILED'),
    ('        if (!Native.start(pack, filesDir.path, titleId, resources.displayMetrics.densityDpi, env, this)) {\n            endProcess()',
     '        AppLog.line("[DLY-LAUNCH] Calling Native.start pack=${pack} titleId=${titleId} dpi=${resources.displayMetrics.densityDpi} env=${env.contentToString()}")\n        if (!Native.start(pack, filesDir.path, titleId, resources.displayMetrics.densityDpi, env, this)) {\n            AppLog.line("[DLY-LAUNCH][ERROR] Native.start returned false; ending :play process")\n            endProcess()'),
    ('        hostRunning = true\n        setupExternalDisplay()',
     '        hostRunning = true\n        AppLog.line("[DLY-LAUNCH] Native.start succeeded; waiting for SurfaceView callbacks")\n        setupExternalDisplay()'),
    ('    override fun surfaceCreated(h: SurfaceHolder) { Native.setSurface(h.surface) }',
     '    override fun surfaceCreated(h: SurfaceHolder) { AppLog.line("[DLY-LAUNCH] surfaceCreated valid=${h.surface.isValid}"); Native.setSurface(h.surface) }'),
    ('    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) { Native.setSurface(h.surface) }',
     '    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) { launchDiag("[DLY-LAUNCH] surfaceChanged ${width}x${height} format=${format}"); Native.setSurface(h.surface) }'),
    ('    override fun surfaceDestroyed(h: SurfaceHolder) = Native.setSurface(null)',
     '    override fun surfaceDestroyed(h: SurfaceHolder) { launchDiag("[DLY-LAUNCH] surfaceDestroyed valid=${h.surface.isValid} gameUiReady=${gameUiReady} hostRunning=${hostRunning}"); Native.setSurface(null) }'),
    ('    override fun onPause() { super.onPause(); if (gameUiReady) Native.lifecycle(0) }',
     '    override fun onPause() { launchDiag("[DLY-LAUNCH] onPause gameUiReady=${gameUiReady} hostRunning=${hostRunning}"); super.onPause(); if (gameUiReady) Native.lifecycle(0) }'),
    ('    override fun onWindowFocusChanged(hasFocus: Boolean) {',
     '    override fun onWindowFocusChanged(hasFocus: Boolean) {\n        launchDiag("[DLY-LAUNCH] onWindowFocusChanged hasFocus=${hasFocus} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")'),
    ('    override fun onDestroy() {\n        gameFiles.close()',
     '    override fun onStop() {\n        launchDiag("[DLY-LAUNCH] onStop changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")\n        super.onStop()\n    }\n\n    override fun onDestroy() {\n        launchDiag("[DLY-LAUNCH] onDestroy changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")\n        gameFiles.close()'),

    ('    override fun onResume() {\n        super.onResume()',
     '    override fun onResume() {\n        launchDiag("[DLY-LAUNCH] onResume gameUiReady=${gameUiReady} hostRunning=${hostRunning}")\n        super.onResume()'),
]
for old, new in game_patches:
    if old not in g:
        if new in g:
            continue
        raise SystemExit(f"GameActivity diagnostic patch anchor missing: {old!r}")
    g = g.replace(old, new, 1)

# Mirror diagnostics to app-specific external storage so the user can attach the
# file without root or adb. AppLog remains populated for Nx2Arm's own log bundle.
g = g.replace('AppLog.line("[DLY-LAUNCH]', 'launchDiag("[DLY-LAUNCH]')
g = g.replace('AppLog.line("[DLY-LAUNCH][ERROR]', 'launchDiag("[DLY-LAUNCH][ERROR]')
if "private fun launchDiag(" not in g:
    toast_anchor = '    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()'
    helper = '''    private fun launchDiag(message: String) {
        AppLog.line(message)
        runCatching {
            val log = File(getExternalFilesDir("logs") ?: File(filesDir, "logs"), "dying-light-runtime.log")
            log.parentFile?.mkdirs()
            log.appendText(message + "\\n")
        }
    }

'''
    if toast_anchor not in g:
        raise SystemExit("GameActivity diagnostic helper anchor missing")
    g = g.replace(toast_anchor, helper + toast_anchor, 1)

# Full diagnostic capture: device/process context, lifecycle, Java crashes and a
# bounded logcat snapshot at app lifecycle exits. Native tombstones remain OS-protected.
if "private fun launchDiagSnapshot(" not in g:
    helper = '''    private fun launchDiagSnapshot(reason: String) {
        val target = File(getExternalFilesDir("logs") ?: File(filesDir, "logs"), "dying-light-logcat.txt")
        Thread {
            runCatching {
                val p = ProcessBuilder("logcat", "-d", "-v", "threadtime", "-t", "2500").redirectErrorStream(true).start()
                val output = p.inputStream.bufferedReader().use { it.readText() }
                p.waitFor()
                target.parentFile?.mkdirs()
                target.appendText("\\n===== LOGCAT SNAPSHOT: " + reason + " pid=" + android.os.Process.myPid() + " =====\\n" + output + "\\n")
            }.onFailure { launchDiag("[DLY-LAUNCH][LOGCAT-ERROR] " + it.toString()) }
        }.start()
    }

    private fun launchDiagDeviceContext() {
        launchDiag("[DLY-LAUNCH][DEVICE] package=" + packageName +
            " pid=" + android.os.Process.myPid() +
            " sdk=" + android.os.Build.VERSION.SDK_INT +
            " release=" + android.os.Build.VERSION.RELEASE +
            " fingerprint=" + android.os.Build.FINGERPRINT +
            " abi=" + android.os.Build.SUPPORTED_ABIS.contentToString() +
            " memory=" + (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).memoryClass + "MB")
    }

'''
    if toast_anchor not in g:
        raise SystemExit("toast helper anchor missing for full diagnostics")
    g = g.replace(toast_anchor, helper + toast_anchor, 1)

# Expand the existing diagnostic stream without changing engine behavior.
g = g.replace('''        AppLog.init(this)
''','''        AppLog.init(this)
        launchDiagDeviceContext()
        launchDiag("[DLY-LAUNCH][LIFECYCLE] onCreate savedState=" + (savedInstanceState != null) +
            " intentAction=" + intent.action + " intentFlags=0x" + intent.flags.toString(16))
''',1)
g = g.replace('''    override fun onPause() { launchDiag("[DLY-LAUNCH] onPause gameUiReady=${gameUiReady} hostRunning=${hostRunning}"); super.onPause(); if (gameUiReady) Native.lifecycle(0) }
''','''    override fun onStart() { super.onStart(); launchDiag("[DLY-LAUNCH][LIFECYCLE] onStart finishing=${isFinishing}") }
    override fun onPause() { launchDiag("[DLY-LAUNCH][LIFECYCLE] onPause gameUiReady=${gameUiReady} hostRunning=${hostRunning} finishing=${isFinishing}"); super.onPause(); if (gameUiReady) Native.lifecycle(0) }
''',1)
g = g.replace('''    override fun onDestroy() {
        launchDiag("[DLY-LAUNCH] onDestroy changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''','''    override fun onDestroy() {
        launchDiag("[DLY-LAUNCH][LIFECYCLE] onDestroy changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
        launchDiagSnapshot("GameActivity.onDestroy")
''',1)
g = g.replace('''        launchDiag("[DLY-LAUNCH] onStop changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''','''        launchDiag("[DLY-LAUNCH][LIFECYCLE] onStop changingConfigurations=${isChangingConfigurations} finishing=${isFinishing} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
        launchDiagSnapshot("GameActivity.onStop")
''',1)
g = g.replace('''    override fun surfaceCreated(h: SurfaceHolder) { launchDiag("[DLY-LAUNCH] surfaceCreated valid=${h.surface.isValid}"); Native.setSurface(h.surface) }
''','''    override fun surfaceCreated(h: SurfaceHolder) { launchDiag("[DLY-LAUNCH][SURFACE] created valid=${h.surface.isValid} frame=${h.surfaceFrame}"); Native.setSurface(h.surface) }
''',1)
g = g.replace('''    override fun onWindowFocusChanged(hasFocus: Boolean) {
        launchDiag("[DLY-LAUNCH] onWindowFocusChanged hasFocus=${hasFocus} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''','''    override fun onWindowFocusChanged(hasFocus: Boolean) {
        launchDiag("[DLY-LAUNCH][WINDOW] focus=${hasFocus} gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''',1)
g = g.replace('''        launchDiag("[DLY-LAUNCH] onResume gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''','''        launchDiag("[DLY-LAUNCH][LIFECYCLE] onResume gameUiReady=${gameUiReady} hostRunning=${hostRunning}")
''',1)
# Record explicit process termination path before Android kills :play.
g = g.replace('''    private fun endProcess() {
        finish()
''','''    private fun endProcess() {
        launchDiag("[DLY-LAUNCH][EXIT] endProcess invoked gameUiReady=${gameUiReady} hostRunning=${hostRunning} phase=${preparePhase} reason=${prepareReason}")
        launchDiagSnapshot("endProcess")
        finish()
''',1)
game.write_text(g)
game.write_text(g)

if 'const val DRIVER = "driver"' not in s:
    pairs = [
        ('        const val BUILD_CORE = "buildcore"\n',
         '        const val BUILD_CORE = "buildcore"\n        const val DRIVER = "driver"\n'),
        ('            buildCore: String = "",\n',
         '            buildCore: String = "",\n            vulkanDriver: String = "",\n'),
        ('            if (buildCore.isNotBlank()) i.putExtra(BUILD_CORE, buildCore)\n',
         '            if (buildCore.isNotBlank()) i.putExtra(BUILD_CORE, buildCore)\n            if (vulkanDriver.isNotBlank()) i.putExtra(DRIVER, vulkanDriver)\n'),
    ]
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"PortService patch anchor missing: {old!r}")
        s = s.replace(old, new, 1)
    lines = s.splitlines()
    for i, line in enumerate(lines):
        if 'intent.getStringExtra(BUILD_CORE) ?: "",' in line:
            indent = line[:len(line) - len(line.lstrip())]
            lines.insert(i + 1, indent + 'intent.getStringExtra(DRIVER) ?: "",')
            break
    else:
        raise SystemExit("PortService patch anchor missing: BUILD_CORE extra")
    s = "\n".join(lines) + "\n"
    service.write_text(s)

if 'vulkanDriver: String = ""' not in r:
    pairs = [
        ('        buildCore: String = "",\n        onEnd: () -> Unit,\n',
         '        buildCore: String = "",\n        vulkanDriver: String = "",\n        onEnd: () -> Unit,\n'),
        ('            sharedFont, firmware, mtReplay, lowMem, buildCore)\n',
         '            sharedFont, firmware, mtReplay, lowMem, buildCore, vulkanDriver)\n'),
        ('                     lowMem: Boolean = false, buildCore: String = ""): List<String> {\n',
         '                     lowMem: Boolean = false, buildCore: String = "", vulkanDriver: String = ""): List<String> {\n'),
        ('            if (buildCore.isNotBlank()) args += listOf("--config", buildCore.trim())\n',
         '            if (buildCore.isNotBlank()) args += listOf("--config", buildCore.trim())\n            if (vulkanDriver.isNotBlank()) args += listOf("--vulkan-driver", vulkanDriver.trim())\n'),
    ]
    for old, new in pairs:
        if old not in r:
            raise SystemExit(f"PortRunner patch anchor missing: {old!r}")
        r = r.replace(old, new, 1)
    runner.write_text(r)

print("Nx2Arm bridge patch applied.")
PY
