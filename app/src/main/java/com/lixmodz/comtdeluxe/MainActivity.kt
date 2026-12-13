package com.lixmodz.comtdeluxe

import android.content.Intent
import android.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import dev.nxnative.android.AppStorage
import dev.nxnative.android.GameActivity as PeanutsGameActivity
import dev.nxnative.android.WaaPeanutsResourcesBridge
import dev.nxnative.android.WaaPeanutsGameBridge
import dev.nxnative.android.WaaPeanutsExitBridge
import dev.nxnative.android.WaaPeanutsSettingsBridge
import dev.peanuts.PeanutsPrefs
import dev.peanuts.build.BuildListener
import dev.peanuts.build.BuildPipeline
import dev.peanuts.build.BuildRequest
import dev.peanuts.ui.ImporterPort
import com.nx.android.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val RacingBg = Color(0xFF090D12)
private val RacingPanel = Color(0xFF151D26)
private val RacingLime = Color(0xFFB8F34A)
private val RacingMuted = Color(0xFF9AA7B5)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ComT uses the pinned Nx2Arm application runtime in this same APK.

        val prefs = getSharedPreferences("comt_deluxe", MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = RacingLime,
                onPrimary = Color(0xFF17200A),
                secondary = Color(0xFF8DD8FF),
                background = RacingBg,
                surface = RacingPanel,
                surfaceVariant = Color(0xFF202B36),
                onSurface = Color(0xFFF3F6F8),
                onSurfaceVariant = RacingMuted
            )) {
                ComTDeluxeApp(
                    activity = this@MainActivity,
                    savedFolder = prefs.getString("game_folder", null),
                    onSave = { key, value -> prefs.edit().putString(key, value).apply() },
                    onPrepare = { gameFolder, keysUri, report -> prepareAndLaunch(gameFolder, keysUri, report) },
                    onLaunch = { launchSavedMarioKart() }
                )
            }
        }
        BuildPipeline.resume(this)
        val appFiles = File(getExternalFilesDir(null) ?: filesDir, "comt-deluxe")
        val savedGameSource = File(appFiles, "game-source")
        val savedGame = prefs.getString("prepared_game_path", null)?.let(::File) ?: savedGameSource
        val pendingBuildId = prefs.getInt("pending_build_id", 0)
        if (pendingBuildId > 0) {
            val item = BuildPipeline.queue(this).get(pendingBuildId)
            when {
                item?.ready() == true && savedGameSource.isDirectory -> finishPeanutsBuild(savedGameSource) { message, done ->
                    if (done) android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
                }
                item != null && !item.stopped() && savedGameSource.isDirectory -> BuildPipeline.attach(
                    pendingBuildId,
                    buildListener(savedGameSource) { message, done ->
                        if (done) android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
                    }
                )
                else -> prefs.edit().remove("pending_build_id").apply()
            }
        } else {
            // A prepared pack is never an instruction to relaunch. After a crash, the player must tap Play.
            val preparedPack = prefs.getString("prepared_pack_path", null)
            val preparedGame = prefs.getString("prepared_game_path", null)
            if (!preparedPack.isNullOrBlank() && (!isValidMarioKartPack(File(preparedPack)) || preparedGame.isNullOrBlank() || !File(preparedGame).exists())) {
                prefs.edit().remove("prepared_pack_path").remove("prepared_game_path").apply()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WaaPeanutsResourcesBridge.onResume(this)
        val exit = WaaPeanutsExitBridge.pending(this)
        if (exit != null) {
            AlertDialog.Builder(this)
                .setTitle("Mario Kart se cerró")
                .setMessage("${exit[1]}\n\n${exit[2]}\n\nÚltimas líneas del registro:\n${exit[3]}")
                .setPositiveButton("Aceptar", null)
                .setCancelable(false)
                .show()
            WaaPeanutsExitBridge.markShown(this)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (WaaPeanutsResourcesBridge.onActivityResult(this, requestCode, resultCode, data)) return
    }

    private fun prepareAndLaunch(
        gameFolderUri: String,
        keysUri: String,
        report: (String, Boolean) -> Unit
    ) {
        lifecycleScope.launch {
            fun status(message: String, done: Boolean = false) {
                runOnUiThread { report(message, done) }
            }
            try {
                val appFiles = File(getExternalFilesDir(null) ?: filesDir, "comt-deluxe").apply {
                    if (!exists() && !mkdirs()) error("No se pudo crear el almacenamiento privado de WAA.")
                }
                val gameFolder = File(appFiles, "game-source")
                val stagingFolder = File(appFiles, "game-source.tmp")
                status("Copiando la carpeta del juego al almacenamiento privado…")
                withContext(Dispatchers.IO) {
                    stagingFolder.deleteRecursively()
                    copyDocumentTree(this@MainActivity, Uri.parse(gameFolderUri), stagingFolder) { copied ->
                        status("Copiando archivos del juego: $copied")
                    }
                    require(stagingFolder.listFiles()?.isNotEmpty() == true) {
                        "La carpeta seleccionada está vacía o no se pudo leer."
                    }
                    gameFolder.deleteRecursively()
                    check(stagingFolder.renameTo(gameFolder)) {
                        "No se pudo finalizar la copia local de la carpeta del juego."
                    }
                }

                status("Localizando el dump compatible de Mario Kart 8 Deluxe…")
                val inputs = withContext(Dispatchers.IO) { findPeanutsInputs(gameFolder) }
                val baseInput = inputs.first
                val updateInput = inputs.second
                val extension = baseInput.extension.lowercase()
                if (baseInput.isFile && extension in setOf("nsp", "xci", "nsz", "xcz")) {
                    require(PeanutsPrefs.hasKeys(this@MainActivity)) {
                        "Abre Keys · Peanuts Native e importa tu prod.keys antes de preparar este NSP/XCI."
                    }
                }
                val request = BuildRequest(
                    MARIO_KART_TITLE_ID,
                    "Mario Kart 8 Deluxe",
                    baseInput,
                    updateInput,
                    emptyList(),
                    appFiles,
                    null
                )
                val buildId = BuildPipeline.start(
                    this@MainActivity,
                    request,
                    buildListener(gameFolder, ::status)
                )
                if (buildId > 0) {
                    getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                        .putInt("pending_build_id", buildId)
                        .remove("prepared_pack_path")
                        .apply()
                }
                check(buildId > 0) {
                    "Peanuts Native rechazó los archivos seleccionados. Comprueba que sea un dump compatible y completo de Mario Kart 8 Deluxe."
                }
                status("Preparación Peanuts Native iniciada. Puedes dejar que termine; el proceso se reanuda si Android lo interrumpe.")
            } catch (error: Exception) {
                getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit().remove("build_started_at").apply()
                status("No se pudo preparar el juego: ${error.message ?: error.javaClass.simpleName}", true)
            }
        }
    }

    /**
     * Detects the game base and its optional update from one selected folder.
     * Prefer Peanuts Native's content probe (title_id/app_id/kind); filenames are
     * a fallback for devices where keys/importer probing is not available yet.
     */
    private fun findPeanutsInputs(gameFolder: File): Pair<File, File?> {
        val supported = setOf("nsp", "xci", "nsz", "xcz")
        val containers = gameFolder.walkTopDown()
            .filter { it.isFile && (it.extension.lowercase() in supported || it.extension.equals("nup", true)) }
            .toList()
        if (containers.isEmpty()) return gameFolder to null

        val nups = containers.filter { it.extension.equals("nup", ignoreCase = true) }
        require(nups.isEmpty() || containers.size == 1) {
            "No mezcles un .nup ya preparado con NSP/NSZ/XCI. Selecciona solo el paquete .nup."
        }
        if (nups.size == 1) return nups.single() to null

        fun filenameTitleId(file: File): String? =
            Regex("\\[([0-9A-Fa-f]{16})\\]").find(file.name)?.groupValues?.get(1)?.uppercase()

        // Peanuts Native can identify the actual content role even when filenames
        // do not include title IDs. Probe only after keys are loaded.
        val probed = linkedMapOf<File, List<Pair<Int, Pair<String, String>>>>()
        if (PeanutsPrefs.hasKeys(this) && ImporterPort.ensureKeys(this) && ImporterPort.get().available()) {
            for (file in containers) {
                val records = runCatching {
                    val json = ImporterPort.get().probe(file.absolutePath)
                    val array = org.json.JSONArray(json ?: "[]")
                    (0 until array.length()).mapNotNull { index ->
                        val item = array.optJSONObject(index) ?: return@mapNotNull null
                        val kind = item.optInt("kind", -1)
                        val titleId = item.optString("title_id").uppercase()
                        val appId = item.optString("app_id").uppercase()
                        if (kind < 0) null else kind to (titleId to appId)
                    }
                }.getOrDefault(emptyList())
                probed[file] = records
            }
        }

        fun hasBaseContent(file: File): Boolean = probed[file].orEmpty().any { (kind, ids) ->
            kind == 0 && (ids.first == MARIO_KART_TITLE_ID || ids.second == MARIO_KART_TITLE_ID)
        }
        fun hasUpdateContent(file: File): Boolean = probed[file].orEmpty().any { (kind, ids) ->
            kind == 1 && (ids.first == MARIO_KART_UPDATE_TITLE_ID || ids.first == MARIO_KART_TITLE_ID || ids.second == MARIO_KART_TITLE_ID)
        }

        val baseFiles = containers.filter { file ->
            file.extension.lowercase() in supported &&
                (filenameTitleId(file) == MARIO_KART_TITLE_ID || hasBaseContent(file))
        }
        val updateFiles = containers.filter { file ->
            file.extension.lowercase() in supported &&
                (filenameTitleId(file) == MARIO_KART_UPDATE_TITLE_ID || hasUpdateContent(file))
        }

        val base = when {
            baseFiles.size == 1 -> baseFiles.single()
            baseFiles.size > 1 -> error("Se detectaron varias bases de Mario Kart 8 Deluxe. Deja solo una base NSP/XCI.")
            containers.size == 1 && updateFiles.isEmpty() -> containers.single()
            else -> error("No se identificó una única base de Mario Kart 8 Deluxe (0100152000022000). Comprueba que la carpeta contiene la base y, opcionalmente, su actualización.")
        }
        val updates = updateFiles.filterNot { it == base }
        require(updates.size <= 1) {
            "Se detectaron varias actualizaciones de Mario Kart 8 Deluxe. Deja solo una actualización."
        }
        val extras = containers.filterNot { it == base || it in updates }
        require(extras.isEmpty()) {
            "Se encontraron archivos adicionales que no se pudieron identificar como la base o la actualización de Mario Kart 8 Deluxe. Revisa la carpeta seleccionada."
        }
        return base to updates.singleOrNull()
    }

    private fun buildListener(
        gameFolder: File,
        report: (String, Boolean) -> Unit
    ): BuildListener = object : BuildListener {
        override fun progress(step: String, percent: Int, detail: String) {
            getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                .putInt("build_percent", percent.coerceIn(0, 100))
                .putString("build_step", step)
                .putString("build_detail", detail)
                .apply()
            report("Peanuts Native · $step · $percent% · $detail", false)
        }

        override fun done(ok: Boolean, message: String, code: String) {
            if (!ok) {
                getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                    .remove("pending_build_id").remove("build_started_at").apply()
                report("Peanuts Native no pudo preparar el juego: $message", true)
                return
            }
            finishPeanutsBuild(gameFolder, report)
        }
    }

    private fun finishPeanutsBuild(gameFolder: File, report: (String, Boolean) -> Unit) {
        val pack = AppStorage.pack(this, MARIO_KART_TITLE_ID)
        val validation = PeanutsNativeArtifactValidator.validate(pack, File(applicationInfo.nativeLibraryDir))
        if (!validation.ready) {
            getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                .remove("pending_build_id").remove("prepared_pack_path").remove("prepared_game_path").apply()
            report("El pack no pasó la validación: ${validation.reason}", true)
            return
        }
        val resolvedGamePath = WaaPeanutsGameBridge.gamePath(this, MARIO_KART_TITLE_ID)
        val resolvedGame = resolvedGamePath?.let(::File)
        if (resolvedGame == null || !resolvedGame.exists()) {
            getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                .remove("pending_build_id")
                .remove("prepared_pack_path")
                .remove("prepared_game_path")
                .apply()
            report("El pack está listo, pero Peanuts Native no registró una ruta válida del dump para abrirlo.", true)
            return
        }
        getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
            .putString("prepared_pack_path", pack.absolutePath)
            .putString("prepared_game_path", resolvedGame.absolutePath)
            .remove("pending_build_id")
            .remove("build_started_at")
            .apply()
        report("Pack ARM64 de Peanuts Native validado. Iniciando Mario Kart…", false)
        launchMarioKart(pack, resolvedGame)
        report("Preparación completada. Se solicitó el inicio del juego.", true)
    }

    private fun launchSavedMarioKart() {
        val prefs = getSharedPreferences("comt_deluxe", MODE_PRIVATE)
        val packPath = prefs.getString("prepared_pack_path", null)
        val gamePath = prefs.getString("prepared_game_path", null)
        val pack = packPath?.let(::File)
        val game = gamePath?.let(::File)
        if (pack == null || game == null || !isValidMarioKartPack(pack) || !game.exists()) {
            android.widget.Toast.makeText(this, "El paquete preparado no está disponible. No se iniciará el juego.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        runCatching { launchMarioKart(pack, game) }.onFailure {
            android.widget.Toast.makeText(this, "No se pudo abrir Mario Kart: ${it.message ?: it.javaClass.simpleName}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun launchMarioKart(pack: File, gameFolder: File) {
        startActivity(
            Intent(this, PeanutsGameActivity::class.java)
                .putExtra("title_id", MARIO_KART_TITLE_ID)
                .putExtra("name", "Mario Kart 8 Deluxe")
                .putExtra("game", gameFolder.absolutePath)
                .putExtra("pack", pack.absolutePath)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    private fun isValidMarioKartPack(pack: File): Boolean =
        PeanutsNativeArtifactValidator.validate(pack, File(applicationInfo.nativeLibraryDir)).ready

    companion object {
        private const val MARIO_KART_TITLE_ID = "0100152000022000"
        private const val MARIO_KART_UPDATE_TITLE_ID = "0100152000022800"
    }
}

@Composable
private fun ComTDeluxeApp(
    activity: ComponentActivity,
    savedFolder: String?,
    onSave: (String, String) -> Unit,
    onPrepare: (String, String, (String, Boolean) -> Unit) -> Unit,
    onLaunch: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val appPrefs = remember(context) { context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE) }
    var pendingBuildId by remember { mutableIntStateOf(appPrefs.getInt("pending_build_id", 0)) }
    var preparedPackPath by remember { mutableStateOf(appPrefs.getString("prepared_pack_path", null)) }
    var preparedGamePath by remember { mutableStateOf(appPrefs.getString("prepared_game_path", null)) }
    DisposableEffect(appPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "pending_build_id") pendingBuildId = appPrefs.getInt("pending_build_id", 0)
            if (key == "prepared_pack_path") preparedPackPath = appPrefs.getString("prepared_pack_path", null)
            if (key == "prepared_game_path") preparedGamePath = appPrefs.getString("prepared_game_path", null)
        }
        appPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { appPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var folder by remember { mutableStateOf(savedFolder) }
    var selectedResolution by remember { mutableStateOf(WaaPeanutsSettingsBridge.resolution(context)) }
    var selectedFps by remember { mutableIntStateOf(WaaPeanutsSettingsBridge.fpsCap(context).let { if (it == 30 || it == 60) it else 60 }) }
    var keysReady by remember { mutableStateOf(PeanutsPrefs.hasKeys(context)) }
    var firmwareReady by remember { mutableStateOf(PeanutsPrefs.hasFonts(context)) }
    var buildPercent by remember { mutableIntStateOf(appPrefs.getInt("build_percent", 0)) }
    var buildStep by remember { mutableStateOf(appPrefs.getString("build_step", "import") ?: "import") }
    var buildDetail by remember { mutableStateOf(appPrefs.getString("build_detail", "") ?: "") }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var notice by remember { mutableStateOf("Selecciona la carpeta que contiene tu copia del juego.") }
    var startingPreparation by remember { mutableStateOf(false) }
    val preparing = startingPreparation || pendingBuildId > 0
    var preparationFailed by remember { mutableStateOf(false) }
    var lastAttempt by remember { mutableStateOf<String?>(null) }
    var folderSummary by remember { mutableStateOf("Aún no se ha analizado ninguna carpeta.") }
    val profile = remember { runCatching { MarioKartProfile.load(context) }.getOrNull() }

    LaunchedEffect(Unit) {
        if (WaaPeanutsSettingsBridge.fpsCap(context) != 30 && WaaPeanutsSettingsBridge.fpsCap(context) != 60) {
            WaaPeanutsSettingsBridge.fpsCap(context, 60)
            selectedFps = 60
        }
    }

    fun beginPreparation(gameFolderUri: String, keyUri: String?) {
        if (preparing) return
        startingPreparation = true
        preparationFailed = false
        appPrefs.edit().putLong("build_started_at", System.currentTimeMillis()).putInt("build_percent", 0).putString("build_step", "import").putString("build_detail", "Preparando archivos de entrada").apply()
        buildPercent = 0
        buildStep = "import"
        buildDetail = "Preparando archivos de entrada"
        notice = "Iniciando la preparación automática de Mario Kart 8 Deluxe…"
        onPrepare(gameFolderUri, keyUri.orEmpty()) { message, done ->
            notice = message
            if (done) {
                startingPreparation = false
                preparationFailed = !message.startsWith("Preparación completada")
            }
        }
    }

    LaunchedEffect(folder) {
        folderSummary = if (folder == null) {
            "Aún no se ha analizado ninguna carpeta."
        } else {
            withContext(Dispatchers.IO) { inspectGameFolder(context, Uri.parse(folder)) }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            keepPermission(context.contentResolver, uri)
            folder = uri.toString()
            context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE).edit()
                .remove("prepared_pack_path")
                .remove("prepared_game_path")
                .apply()
            preparedPackPath = null
            preparedGamePath = null
            onSave("game_folder", uri.toString())
            preparationFailed = false
            notice = "Carpeta guardada. La preparación de Peanuts Native comenzará automáticamente."
        }
    }
    LaunchedEffect(folder, pendingBuildId, lastAttempt) {
        val attempt = folder
        val prepared = appPrefs.getString("prepared_pack_path", null)
        if (attempt != null && attempt != lastAttempt && pendingBuildId == 0 && !preparing && prepared.isNullOrBlank()) {
            lastAttempt = attempt
            beginPreparation(folder!!, null)
        }
    }

    LaunchedEffect(preparing) {
        while (true) {
            val started = appPrefs.getLong("build_started_at", 0L)
            elapsedMillis = if (preparing && started > 0L) (System.currentTimeMillis() - started).coerceAtLeast(0L) else 0L
            buildPercent = appPrefs.getInt("build_percent", buildPercent).coerceIn(0, 100)
            buildStep = appPrefs.getString("build_step", buildStep) ?: buildStep
            buildDetail = appPrefs.getString("build_detail", buildDetail) ?: buildDetail
            keysReady = PeanutsPrefs.hasKeys(context)
            firmwareReady = PeanutsPrefs.hasFonts(context)
            delay(1000)
        }
    }

    Scaffold(containerColor = RacingBg) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).background(RacingBg)
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("WAA", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = RacingLime)
                    Text("MARIO KART 8 DELUXE  •  ANDROID", style = MaterialTheme.typography.labelSmall, color = RacingMuted)
                }
                Image(painter = painterResource(R.drawable.waa_hat), contentDescription = "Sombrero morado", modifier = Modifier.size(58.dp))
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = RacingLime)
                        Text("TU JUEGO", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                    }
                    Text("Mario Kart 8\nDeluxe", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, lineHeight = MaterialTheme.typography.headlineMedium.lineHeight)
                    Text("Una experiencia dedicada. Un solo juego. Tu biblioteca siempre lista.", color = RacingMuted, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { folderPicker.launch(null) }, enabled = !preparing, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RacingLime, contentColor = Color(0xFF17200A))) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Text("   FOLDER GAME", fontWeight = FontWeight.ExtraBold)
                    }
                    if (preparing) {
                        Text("PREPARANDO MARIO KART 8 DELUXE AUTOMÁTICAMENTE…", color = RacingLime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(progress = buildPercent / 100f, modifier = Modifier.fillMaxWidth())
                        val stageLabel = when (buildStep) { "import" -> "Importando NSP/XCI y creando el contenedor .nup"; "prepare" -> "Preparando módulos ARM64 y recopilando shaders"; "companion" -> "Finalizando el paquete"; else -> "Preparación Peanuts Native" }
                        Text("$stageLabel · $buildPercent%", color = RacingLime, style = MaterialTheme.typography.bodySmall)
                        if (buildDetail.isNotBlank()) Text(buildDetail, color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        val seconds = elapsedMillis / 1000L
                        Text("Tiempo transcurrido: %02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60), color = RacingMuted, style = MaterialTheme.typography.labelMedium)
                    } else if (preparationFailed && folder != null) {
                        Button(
                            onClick = { beginPreparation(folder!!, null) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26351B), contentColor = RacingLime)
                        ) {
                            Text("REINTENTAR PREPARACIÓN", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        if (!preparedPackPath.isNullOrBlank() && !preparedGamePath.isNullOrBlank()) {
                            Button(onClick = onLaunch, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RacingLime, contentColor = Color(0xFF17200A))) {
                                Text("INICIAR JUEGO", fontWeight = FontWeight.ExtraBold)
                            }
                            Text("Paquete preparado. Después de un cierre, el juego no se reinicia solo.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Al seleccionar la carpeta, WAA prepara el paquete y realiza el primer inicio. Los siguientes inicios son manuales.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (folder != null) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen, contentDescription = null, tint = if (folder != null) RacingLime else RacingMuted)
                        Text(if (folder != null) "Carpeta seleccionada y guardada" else "Aún no has seleccionado el juego", style = MaterialTheme.typography.bodySmall, color = RacingMuted)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("INICIO DIRECTO", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Inicio controlado de Mario Kart", fontWeight = FontWeight.Bold)
                        Text("Un paquete preparado no provoca un reinicio automático. Después de un cierre, el botón INICIAR JUEGO requiere una acción manual.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        Text(if (folder == null) "Estado: falta seleccionar Folder Game." else if (!preparedPackPath.isNullOrBlank()) "Estado: paquete preparado; espera el inicio manual." else "Estado: carpeta seleccionada; falta preparar el paquete local.",
                            color = RacingMuted, style = MaterialTheme.typography.labelSmall)
                        Text(folderSummary, color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        Text(
                            profile?.let {
                                val requirements = it.requirements.joinToString().ifBlank { "ninguno" }
                                "Perfil ${it.status.uppercase()} · ${it.orientation} · requisitos: $requirements"
                            } ?: "No se pudo cargar el perfil Android del juego.",
                            color = RacingMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Dispositivo de referencia: POCO F7 Ultra · Snapdragon 8 Elite · Adreno 830 (perfil objetivo; validación real pendiente).",
                            color = RacingMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "El perfil experimental requiere validación en este dispositivo; el resultado de la preparación se comprueba antes de abrir el juego.",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("RECURSOS", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                ResourceCard("Driver Peanuts Native", "Abrir el gestor de controladores Vulkan", false, Icons.Rounded.Build) { WaaPeanutsResourcesBridge.openDriver(activity, "0100152000022000", "Mario Kart 8 Deluxe") }
                ResourceCard("Keys · Peanuts Native", "Claves: ${if (keysReady) "instaladas" else "pendientes"}", keysReady, Icons.Rounded.Key) { WaaPeanutsResourcesBridge.openKeys(activity) }
                ResourceCard("Firmware · Peanuts Native", "Firmware: ${if (firmwareReady) "instalado" else "pendiente"}", firmwareReady, Icons.Rounded.UploadFile) { WaaPeanutsResourcesBridge.openFirmware(activity) }
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = RacingLime)
                        Text("AJUSTES", fontWeight = FontWeight.Bold)
                    }
                    Text("Estos ajustes se guardan en el motor Peanuts Native y también se comparten con su panel dentro del juego.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                    Text("RESOLUCIÓN", color = RacingLime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("720p" to "1280x720", "1080p" to "1920x1080", "1440p" to "2560x1440").forEach { (label, value) ->
                            OutlinedButton(onClick = {
                                selectedResolution = value
                                WaaPeanutsSettingsBridge.resolution(context, value)
                                notice = "Resolución $label guardada. Se aplica al siguiente inicio."
                            }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Text(if (selectedResolution == value) "✓ $label" else label)
                            }
                        }
                    }
                    Text("LÍMITE DE FPS", color = RacingLime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(60, 30).forEach { fps ->
                            OutlinedButton(onClick = {
                                selectedFps = fps
                                WaaPeanutsSettingsBridge.fpsCap(context, fps)
                                notice = if (fps == 0) "Límite de FPS: perfil del juego." else "Límite de FPS: $fps."
                            }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                val label = if (fps == 0) "Auto" else "$fps"
                                Text(if (selectedFps == fps) "✓ $label" else label)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RacingMuted)
                        Text("  Perfil exclusivo de Mario Kart 8 Deluxe", color = RacingMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Text(notice, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                Image(painter = painterResource(R.drawable.waa_hat), contentDescription = "Sombrero morado",
                    modifier = Modifier.size(28.dp))
                Text("Hecho por Al3x  •  Versión 1.1", color = RacingMuted,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ResourceCard(title: String, description: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF26351B)) {
                Icon(icon, contentDescription = null, tint = RacingLime, modifier = Modifier.padding(11.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(if (selected) "Seleccionado · acceso guardado" else description, style = MaterialTheme.typography.bodySmall, color = RacingMuted)
            }
            OutlinedButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) {
                Text(if (selected) "Cambiar" else "Añadir")
            }
        }
    }
}

private fun copyDocument(context: android.content.Context, uri: Uri, destination: File) {
    destination.parentFile?.mkdirs()
    val input = context.contentResolver.openInputStream(uri)
        ?: error("Android no pudo abrir el archivo seleccionado.")
    val temporary = File(destination.parentFile, destination.name + ".tmp")
    try {
        input.use { source -> FileOutputStream(temporary).use { output -> source.copyTo(output, 256 * 1024) } }
        if (destination.exists() && !destination.delete()) error("No se pudo reemplazar el archivo seleccionado.")
        check(temporary.renameTo(destination)) { "No se pudo guardar el archivo seleccionado." }
    } catch (error: Exception) { temporary.delete(); throw error }
}

private fun copyDocumentTree(context: android.content.Context, treeUri: Uri, destination: File, onFileCopied: (Int) -> Unit) {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: error("No se pudo abrir Folder Game. Vuelve a seleccionar la carpeta.")
    require(root.isDirectory) { "Folder Game no es una carpeta." }
    destination.mkdirs()
    var copied = 0
    fun copyChildren(source: DocumentFile, target: File, depth: Int) {
        require(depth <= 32) { "La carpeta contiene demasiados niveles anidados." }
        for (child in source.listFiles()) {
            val name = child.name?.takeIf { it.isNotBlank() && it != "." && it != ".." }
                ?: error("Se encontró un archivo sin nombre válido.")
            val output = File(target, name)
            if (child.isDirectory) {
                require(!output.exists() || output.isDirectory) { "Conflicto de nombres en Folder Game." }
                if (!output.exists()) check(output.mkdirs()) { "No se pudo crear una carpeta del juego." }
                copyChildren(child, output, depth + 1)
            } else if (child.isFile) {
                val input = context.contentResolver.openInputStream(child.uri)
                    ?: error("No se pudo leer un archivo de Folder Game.")
                val temp = File(target, "$name.tmp")
                try {
                    input.use { sourceStream -> FileOutputStream(temp).use { sink -> sourceStream.copyTo(sink, 256 * 1024) } }
                    if (output.exists() && !output.delete()) error("No se pudo reemplazar un archivo del juego.")
                    check(temp.renameTo(output)) { "No se pudo guardar un archivo del juego." }
                    copied++; if (copied % 25 == 0) onFileCopied(copied)
                } catch (error: Exception) { temp.delete(); throw error }
            }
        }
    }
    copyChildren(root, destination, 0)
    onFileCopied(copied)
    require(copied > 0) { "Folder Game no contiene archivos." }
}

private fun inspectGameFolder(context: android.content.Context, treeUri: Uri): String {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: return "No se pudo abrir la carpeta seleccionada. Vuelve a elegirla."
    var files = 0
    var containers = 0
    var extractedFiles = 0
    val stack = ArrayDeque<Pair<DocumentFile, Int>>()
    stack.add(root to 0)
    while (stack.isNotEmpty() && files < 20000) {
        val (directory, depth) = stack.removeLast()
        if (depth > 12) continue
        val children = try { directory.listFiles() } catch (_: Exception) { emptyArray() }
        for (child in children) {
            if (child.isDirectory) {
                stack.add(child to depth + 1)
            } else if (child.isFile) {
                files++
                val name = child.name?.lowercase().orEmpty()
                if (name.endsWith(".nsp") || name.endsWith(".xci") || name.endsWith(".nsz") || name.endsWith(".xcz") || name.endsWith(".nup")) containers++
                if (name.endsWith(".nca")) extractedFiles++
            }
            if (files >= 20000) break
        }
    }
    val limitNote = if (files >= 20000) " (revisión limitada a 20 000 archivos)" else ""
    return when {
        containers > 0 -> "Revisión: $files archivos; $containers contenedor(es) de juego detectado(s)$limitNote. Esto solo verifica nombres: todavía no prepara ni inicia el juego."
        extractedFiles > 0 -> "Revisión: $files archivos; $extractedFiles archivo(s) NCA detectado(s)$limitNote. Esto solo verifica nombres: todavía no prepara ni inicia el juego."
        else -> "Revisión: $files archivos; no se reconoció un contenedor compatible ni archivos NCA$limitNote. Comprueba que elegiste la carpeta correcta."
    }
}

private fun keepPermission(resolver: android.content.ContentResolver, uri: Uri) {
    try {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) { }
}
