package com.lixmodz.comtdeluxe

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.snapshotFlow
import com.nx.android.PortService
import com.nx.android.R
import com.nx.android.MainActivity as Nx2MainActivity
import com.nx.android.app.GameShortcuts
import com.nx.android.appstate.PortState
import com.nx.android.data.PrefsStore
import com.nx.android.data.firmware.FirmwareRepository
import com.nx.android.domain.drivers.DriverRepository
import com.nx.android.domain.environment.EnvironmentSetup
import com.nx.android.domain.porting.PortPhase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject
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

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var environmentSetup: EnvironmentSetup
    @Inject lateinit var portState: PortState
    @Inject lateinit var nxPrefs: PrefsStore
    @Inject lateinit var driverRepository: DriverRepository
    @Inject lateinit var firmwareRepository: FirmwareRepository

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
                    savedFolder = prefs.getString("game_folder_" + (prefs.getString("selected_title_id", MARIO_KART_TITLE_ID) ?: MARIO_KART_TITLE_ID), prefs.getString("game_folder", null)),
                    selectedTitleId = prefs.getString("selected_title_id", MARIO_KART_TITLE_ID) ?: MARIO_KART_TITLE_ID,
                    savedDriver = prefs.getString("driver_uri", null),
                    savedKeys = prefs.getString("keys_uri", null),
                    savedFirmware = prefs.getString("firmware_uri", null),
                    savedResolution = prefs.getString("resolution_mode", "720p") ?: "720p",
                    portState = portState,
                    onSave = { key, value -> prefs.edit().putString(key, value).apply() },
                    onPrepare = { titleId, gameFolder, keysUri, resolutionMode, report -> prepareAndLaunch(titleId, gameFolder, keysUri, resolutionMode, report) }
                )
            }
        }
        val selectedTitleId = prefs.getString("selected_title_id", MARIO_KART_TITLE_ID) ?: MARIO_KART_TITLE_ID
        val packKey = "prepared_pack_path_$selectedTitleId"
        val preparedPack = prefs.getString(packKey, if (selectedTitleId == MARIO_KART_TITLE_ID) prefs.getString("prepared_pack_path", null) else null)
        if (!preparedPack.isNullOrBlank() && isValidPack(File(preparedPack), selectedTitleId)) {
            window.decorView.post { applyDisplayMode(prefs.getString("resolution_mode", "720p") ?: "720p"); launchGame(selectedTitleId) }
        } else if (!preparedPack.isNullOrBlank()) prefs.edit().remove(packKey).apply()
    }

    private fun prepareAndLaunch(
        titleId: String,
        gameFolderUri: String,
        keysUri: String,
        resolutionMode: String,
        report: (String, Boolean) -> Unit
    ) {
        lifecycleScope.launch {
            fun status(message: String, done: Boolean = false) {
                runOnUiThread { report(message, done) }
            }
            try {
                check(!portState.running) { "Nx2Arm ya está preparando otro juego." }
                val appFiles = File(getExternalFilesDir(null) ?: filesDir, "comt-deluxe").apply {
                    if (!exists() && !mkdirs()) error("No se pudo crear el almacenamiento privado de ComT.")
                }
                val gameFolder = File(appFiles, "game-source")
                val stagingFolder = File(appFiles, "game-source.tmp")
                status("Copiando tu carpeta de juego al espacio privado de ComT…")
                withContext(Dispatchers.IO) {
                    stagingFolder.deleteRecursively()
                    copyDocumentTree(this@MainActivity, Uri.parse(gameFolderUri), stagingFolder) { copied ->
                        status("Copiando archivos del juego: $copied")
                    }
                    require(stagingFolder.listFiles()?.isNotEmpty() == true) {
                        "La carpeta seleccionada está vacía o no se pudo leer."
                    }
                    verifyDocumentTreeCopy(this@MainActivity, Uri.parse(gameFolderUri), stagingFolder)
                    gameFolder.deleteRecursively()
                    check(stagingFolder.renameTo(gameFolder)) {
                        "No se pudo finalizar la copia local de la carpeta del juego."
                    }
                }
                val resourcesDir = File(appFiles, "resources").apply { mkdirs() }
                val keysFile = File(resourcesDir, "Prod.keys")
                status("Importando Prod.keys al almacenamiento privado…")
                withContext(Dispatchers.IO) {
                    copyDocument(this@MainActivity, Uri.parse(keysUri), keysFile)
                }
                require(keysFile.isFile && keysFile.length() > 0L) {
                    "Prod.keys no existe o está vacío."
                }

                status("Comprobando el entorno Nx2Arm…")
                withContext(Dispatchers.IO) {
                    if (!environmentSetup.ready || environmentSetup.needsRebuild()) {
                        environmentSetup.rebuild { percent ->
                            status("Preparando el entorno Nx2Arm: $percent%")
                        }
                    }
                }
                nxPrefs.writeKeys(keysFile.absolutePath)

                val resourcePrefs = getSharedPreferences("comt_deluxe", MODE_PRIVATE)
                val driverUri = resourcePrefs.getString("driver_uri", null)
                val driverPath = if (!driverUri.isNullOrBlank()) {
                    val selectedUri = Uri.parse(driverUri)
                    val originalName = DocumentFile.fromSingleUri(this@MainActivity, selectedUri)?.name
                        ?.substringAfterLast('/') ?: "driver.zip"
                    val safeName = originalName.takeIf {
                        it.endsWith(".zip", ignoreCase = true) || it.endsWith(".so", ignoreCase = true)
                    } ?: error("El driver debe ser un ZIP de Turnip o una biblioteca .so.")
                    val driverFile = File(resourcesDir, "driver-$safeName")
                    status("Importando el driver Vulkan al almacenamiento privado…")
                    withContext(Dispatchers.IO) {
                        copyDocument(this@MainActivity, selectedUri, driverFile)
                    }
                    status("Instalando el driver Vulkan…")
                    driverRepository.install(driverFile).getOrThrow().library.absolutePath
                } else {
                    driverRepository.ensureShipped()
                    driverRepository.builtIn()?.library?.absolutePath.orEmpty()
                }

                val firmwareUri = resourcePrefs.getString("firmware_uri", null)
                val firmwarePath = if (!firmwareUri.isNullOrBlank()) {
                    val firmwareZip = File(resourcesDir, "firmware.zip")
                    status("Importando firmware al almacenamiento privado…")
                    withContext(Dispatchers.IO) {
                        copyDocument(this@MainActivity, Uri.parse(firmwareUri), firmwareZip)
                        require(firmwareZip.isFile && firmwareZip.length() > 0L) {
                            "El archivo de firmware está vacío."
                        }
                        firmwareRepository.unpack(firmwareZip)
                    }
                    firmwareRepository.folder ?: error("El ZIP no contiene archivos .nca válidos.")
                } else {
                    firmwareRepository.folder.orEmpty()
                }
                require(firmwarePath.isNotBlank() && File(firmwarePath).isDirectory) {
                    "Selecciona e importa tu firmware antes de preparar el juego."
                }

                status("Preparando ${gameDisplayName(titleId)} mediante nx2ARM. Este proceso puede tardar bastante…")
                PortService.start(
                    this@MainActivity,
                    gameFolder.absolutePath,
                    keysFile.absolutePath,
                    touch = false,
                    fps60 = false,
                    exp = true,
                    aliasHeadroom = -1,
                    firmware = firmwarePath,
                    mtReplay = true,
                    packDir = null,
                    lowMem = false,
                    vulkanDriver = driverPath
                )
                withTimeout(30_000L) {
                    snapshotFlow { portState.phase }.first { it == PortPhase.RUNNING }
                }
                val terminal = withTimeout(6 * 60 * 60 * 1000L) {
                    snapshotFlow { portState.phase }.first {
                        it == PortPhase.DONE || it == PortPhase.FAILED ||
                            it == PortPhase.CANCELLED || it == PortPhase.INTERRUPTED
                    }
                }
                if (terminal != PortPhase.DONE) {
                    val detail = portState.log.takeLast(8).joinToString("\n")
                    error("Nx2Arm no pudo preparar el juego ($terminal). $detail")
                }
                val packPath = portState.dataPath
                require(packPath.isNotBlank() && isValidPack(File(packPath), titleId)) {
                    "Nx2ARM terminó, pero el paquete no contiene un manifiesto válido para ${gameDisplayName(titleId)}."
                }
                status("Recopilación completada y paquete verificado. Comprobando la copia antes de limpiar los originales…")
                withContext(Dispatchers.IO) {
                    verifyDocumentTreeCopy(this@MainActivity, Uri.parse(gameFolderUri), gameFolder)
                    deleteCopiedSourceFiles(this@MainActivity, Uri.parse(gameFolderUri), gameFolder)
                }
                getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                    .putString("prepared_pack_path_$titleId", File(packPath).canonicalPath).apply()
                applyDisplayMode(resolutionMode)
                status("Paquete de ${gameDisplayName(titleId)} verificado. Modo ${resolutionMode.uppercase()} aplicado. Abriendo el runtime…")
                launchGame(titleId)
                status("Paquete preparado. Se solicitó el inicio de ${gameDisplayName(titleId)}.", true)
            } catch (error: Exception) {
                val message = error.message ?: error.javaClass.simpleName
                runCatching { persistRunLog(titleId, portState.phase.name, message) }
                status("No se pudo preparar el juego: $message · LOG guardado en el almacenamiento privado de ComT.", true)
            }
        }
    }

    private fun persistRunLog(titleId: String, terminal: String, message: String) {
        val directory = File(filesDir, "comt-logs").apply { mkdirs() }
        val body = buildString {
            appendLine("ComT-Deluxe run log")
            appendLine("Game: ${gameDisplayName(titleId)}")
            appendLine("Title ID: $titleId")
            appendLine("Terminal state: $terminal")
            appendLine("Time: ${java.time.Instant.now()}")
            appendLine("Result: $message")
            appendLine()
            appendLine("=== Nx2ARM log ===")
            portState.log.forEach { appendLine(it) }
        }
        File(directory, "latest-$titleId.txt").writeText(body)
        File(directory, "$titleId-${System.currentTimeMillis()}.txt").writeText(body)
    }
    private fun applyDisplayMode(mode: String) {
        // Nx2Arm reads DM_OPMODE at game startup: 0 = handheld (720p), 1 = docked (1080p).
        // Nx2Arm exports HOME as filesDir/home; its Android override is HOME/Documents/env.txt.
        val envFile = File(File(filesDir, "home/Documents"), "env.txt")
        val existing = if (envFile.isFile) envFile.readLines() else emptyList()
        val updated = existing.filterNot { it.substringBefore('=').trim() == "DM_OPMODE" }.toMutableList()
        updated.add("DM_OPMODE=" + if (mode == "1080p") "1" else "0")
        envFile.parentFile?.mkdirs()
        envFile.writeText(updated.joinToString("\n", postfix = "\n"))
    }

    private fun launchGame(titleId: String) {
        require(titleId == MARIO_KART_TITLE_ID || titleId == SPARKING_ZERO_TITLE_ID) { "Juego no registrado: $titleId" }
        startActivity(Intent(this, Nx2MainActivity::class.java)
            .setAction(GameShortcuts.ACTION)
            .putExtra(GameShortcuts.EXTRA_TITLE_ID, titleId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }

    private fun isValidPack(pack: File, expectedTitleId: String): Boolean = runCatching {
        if (!pack.isDirectory) return@runCatching false
        val manifest = File(pack, "nx2a-data.json")
        if (!manifest.isFile || manifest.length() <= 0L) return@runCatching false
        JSONObject(manifest.readText()).optString("title_id").equals(expectedTitleId, ignoreCase = true)
    }.getOrDefault(false)

    private fun gameDisplayName(titleId: String): String = when (titleId) {
        MARIO_KART_TITLE_ID -> "Mario Kart 8 Deluxe"
        SPARKING_ZERO_TITLE_ID -> "DRAGON BALL: Sparking! ZERO"
        else -> "juego desconocido"
    }

    companion object {
        private const val MARIO_KART_TITLE_ID = "0100152000022000"
        private const val SPARKING_ZERO_TITLE_ID = "010035F022078000"
    }
}

@Composable
private fun ComTDeluxeApp(
    savedFolder: String?,
    selectedTitleId: String,
    savedDriver: String?,
    savedKeys: String?,
    savedFirmware: String?,
    savedResolution: String,
    portState: PortState,
    onSave: (String, String) -> Unit,
    onPrepare: (String, String, String, String, (String, Boolean) -> Unit) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var activeTitleId by remember { mutableStateOf(selectedTitleId) }
    var folder by remember { mutableStateOf(savedFolder) }
    var driver by remember { mutableStateOf(savedDriver) }
    var keys by remember { mutableStateOf(savedKeys) }
    var firmware by remember { mutableStateOf(savedFirmware) }
    var resolutionMode by remember { mutableStateOf(savedResolution) }
    var notice by remember { mutableStateOf("Selecciona la carpeta que contiene tu copia del juego.") }
    var preparing by remember { mutableStateOf(false) }
    var folderSummary by remember { mutableStateOf("Aún no se ha analizado ninguna carpeta.") }
    var clockNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(portState.startedAt, portState.running) {
        while (portState.running) {
            clockNow = System.currentTimeMillis()
            delay(1000)
        }
    }
    val profile = remember(activeTitleId) { if (activeTitleId == "0100152000022000") runCatching { MarioKartProfile.load(context) }.getOrNull() else null }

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
                .remove("prepared_pack_path_$activeTitleId").apply()
            onSave("game_folder_$activeTitleId", uri.toString())
            notice = "Carpeta guardada. Lista para el preparador Nx2Arm."
        }
    }
    val driverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); driver = uri.toString(); onSave("driver_uri", uri.toString()); notice = "Referencia del driver guardada." }
    }
    val keysPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); keys = uri.toString(); onSave("keys_uri", uri.toString()); notice = "Referencia de Prod.keys guardada." }
    }
    val firmwarePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); firmware = uri.toString(); onSave("firmware_uri", uri.toString()); notice = "Referencia del firmware guardada." }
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
                    Text("${if (activeTitleId == "0100152000022000") "MARIO KART 8 DELUXE" else "DRAGON BALL: SPARKING! ZERO"}  •  ANDROID", style = MaterialTheme.typography.labelSmall, color = RacingMuted)
                }
                Image(painter = painterResource(R.drawable.waa_hat), contentDescription = "Sombrero morado", modifier = Modifier.size(58.dp))
            }

            if (portState.running || portState.phase == PortPhase.FAILED ||
                portState.phase == PortPhase.INTERRUPTED || portState.phase == PortPhase.CANCELLED) {
                Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("RECOPILACIÓN DE ${if (activeTitleId == "0100152000022000") "MARIO KART 8 DELUXE" else "SPARKING! ZERO"}", color = RacingLime, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                portState.running -> if (portState.stageName.isBlank()) "Preparando el juego…" else portState.stageName
                                portState.phase == PortPhase.INTERRUPTED -> "Preparación interrumpida"
                                portState.phase == PortPhase.CANCELLED -> "Preparación cancelada"
                                else -> "No se pudo completar la preparación"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                        if (portState.stages > 0) {
                            Text("Etapa ${portState.stageOf} de ${portState.stages}", color = RacingMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        LinearProgressIndicator(
                            progress = { portState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = RacingLime,
                            trackColor = Color(0xFF34404B)
                        )
                        val elapsed = if (portState.startedAt > 0L) ((clockNow - portState.startedAt).coerceAtLeast(0L) / 1000L) else 0L
                        val elapsedText = "%02d:%02d:%02d".format(elapsed / 3600, (elapsed % 3600) / 60, elapsed % 60)
                        val progressNow = portState.progress.coerceIn(0f, 1f)
                        val remainingSeconds = if (progressNow > 0.01f && progressNow < 1f) {
                            (elapsed * (1f - progressNow) / progressNow).toLong()
                        } else null
                        val remainingText = remainingSeconds?.let {
                            "%02d:%02d:%02d".format(it / 3600, (it % 3600) / 60, it % 60)
                        } ?: "calculando…"
                        Text("Progreso: ${(progressNow * 100).toInt()}%  ·  Tiempo transcurrido: $elapsedText",
                            color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        Text("Tiempo restante estimado: $remainingText (aproximado según el progreso actual)",
                            color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        if (portState.stageStep.isNotBlank()) Text(portState.stageStep, color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        if (portState.log.isNotEmpty()) {
                            Text(portState.log.takeLast(4).joinToString("\\n"), color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!portState.running && portState.phase != PortPhase.DONE) {
                            Text("Revisa el registro de preparación antes de volver a intentarlo.", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = RacingLime)
                        Text("TU JUEGO", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                    }
                    Text(if (activeTitleId == "0100152000022000") "Mario Kart 8\nDeluxe" else "DRAGON BALL:\nSparking! ZERO", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, lineHeight = MaterialTheme.typography.headlineMedium.lineHeight)
                    Text("Elige el juego. ComT utilizará el mismo motor nx2ARM y el perfil correspondiente al Title ID.", color = RacingMuted, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (activeTitleId == "0100152000022000") Button(onClick = { activeTitleId = "0100152000022000"; folder = context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE).getString("game_folder_" + "0100152000022000", null); onSave("selected_title_id", activeTitleId) }, modifier = Modifier.weight(1f)) { Text("MK8 Deluxe") }
                        else OutlinedButton(onClick = { activeTitleId = "0100152000022000"; folder = context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE).getString("game_folder_" + "0100152000022000", null); onSave("selected_title_id", activeTitleId) }, modifier = Modifier.weight(1f)) { Text("MK8 Deluxe") }
                        if (activeTitleId == "010035F022078000") Button(onClick = { activeTitleId = "010035F022078000"; folder = context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE).getString("game_folder_" + "010035F022078000", null); onSave("selected_title_id", activeTitleId) }, modifier = Modifier.weight(1f)) { Text("Sparking! ZERO") }
                        else OutlinedButton(onClick = { activeTitleId = "010035F022078000"; folder = context.getSharedPreferences("comt_deluxe", android.content.Context.MODE_PRIVATE).getString("game_folder_" + "010035F022078000", null); onSave("selected_title_id", activeTitleId) }, modifier = Modifier.weight(1f)) { Text("Sparking! ZERO") }
                    }
                    Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RacingLime, contentColor = Color(0xFF17200A))) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Text("   FOLDER GAME", fontWeight = FontWeight.ExtraBold)
                    }
                    Button(
                        onClick = {
                            val gameFolder = folder
                            val keyFile = keys
                            if (gameFolder != null && keyFile != null && !preparing) {
                                preparing = true
                                onPrepare(activeTitleId, gameFolder, keyFile, resolutionMode) { message, done ->
                                    notice = message
                                    if (done) preparing = false
                                }
                            }
                        },
                        enabled = folder != null && keys != null && !preparing,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26351B), contentColor = RacingLime)
                    ) {
                        Text(if (preparing) "PREPARANDO ${if (activeTitleId == "0100152000022000") "MARIO KART 8 DELUXE" else "SPARKING! ZERO"}…" else "PREPARAR Y JUGAR", fontWeight = FontWeight.Bold)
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
                        Text("Comprobación automática al abrir ComT-Deluxe", fontWeight = FontWeight.Bold)
                        Text("Cuando exista un paquete preparado y validado, ComT-Deluxe solicitará su apertura directa al iniciar.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        Text(if (folder == null) "Estado: falta seleccionar Folder Game." else "Estado: carpeta seleccionada; falta preparar el paquete local.",
                            color = RacingMuted, style = MaterialTheme.typography.labelSmall)
                        Text(folderSummary, color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                        Text(
                            profile?.let {
                                val requirements = it.requirements.joinToString().ifBlank { "ninguno" }
                                "Perfil ${it.status.uppercase()} · ${it.orientation} · requisitos: $requirements"
                            } ?: if (activeTitleId == "010035F022078000") "Sparking! ZERO usa el perfil game.tsv de nx2ARM y preparación experimental automática." else "No se pudo cargar el perfil Android del juego.",
                            color = RacingMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            profile?.tested?.let { "Dispositivo de referencia del perfil: $it" }
                                ?: "Perfil sin datos de prueba.",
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
                ResourceCard("Drivers", "Controlador gráfico Vulkan", driver != null, Icons.Rounded.Build) { driverPicker.launch(arrayOf("*/*")) }
                ResourceCard("Prod.keys", "Archivo de claves local", keys != null, Icons.Rounded.Key) { keysPicker.launch(arrayOf("*/*")) }
                ResourceCard("Firmware", "Paquete de firmware local", firmware != null, Icons.Rounded.UploadFile) { firmwarePicker.launch(arrayOf("*/*")) }
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = RacingLime)
                        Text("AJUSTES", fontWeight = FontWeight.Bold)
                    }
                    Text("Resolución de salida del modo de juego. 720p usa modo portátil; 1080p usa modo acoplado.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (resolutionMode == "720p") Button(onClick = { resolutionMode = "720p"; onSave("resolution_mode", "720p") }, modifier = Modifier.weight(1f)) { Text("720p · 1280×720") }
                        else OutlinedButton(onClick = { resolutionMode = "720p"; onSave("resolution_mode", "720p") }, modifier = Modifier.weight(1f)) { Text("720p · 1280×720") }
                        if (resolutionMode == "1080p") Button(onClick = { resolutionMode = "1080p"; onSave("resolution_mode", "1080p") }, modifier = Modifier.weight(1f)) { Text("1080p · 1920×1080") }
                        else OutlinedButton(onClick = { resolutionMode = "1080p"; onSave("resolution_mode", "1080p") }, modifier = Modifier.weight(1f)) { Text("1080p · 1920×1080") }
                    }
                    Text("Seleccionado: $resolutionMode. Se aplicará en el próximo proceso de preparación/inicio.", color = RacingMuted, style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RacingMuted)
                        Text(if (activeTitleId == "0100152000022000") "  Perfil exclusivo de Mario Kart 8 Deluxe" else "  Perfil nx2ARM de Sparking! ZERO · experimental", color = RacingMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            val logExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                if (uri != null) {
                    runCatching {
                        val savedLog = File(context.filesDir, "comt-logs/latest-$activeTitleId.txt")
                        val content = if (savedLog.isFile) savedLog.readText() else buildString {
                            appendLine("ComT-Deluxe live log")
                            appendLine("Title ID: $activeTitleId")
                            portState.log.forEach { appendLine(it) }
                        }
                        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                            ?: error("Android no pudo guardar el archivo.")
                    }.onSuccess { notice = "LOG exportado correctamente." }
                     .onFailure { notice = "No se pudo exportar el LOG: ${it.message}" }
                }
            }
            OutlinedButton(onClick = { logExporter.launch("ComT-Deluxe-$activeTitleId-log.txt") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text("EXPORTAR LOG COMPLETO")
            }
            Text("El registro se guarda automáticamente cuando falla una preparación.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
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


private fun verifyDocumentTreeCopy(context: android.content.Context, treeUri: Uri, destination: File) {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: error("No se pudo volver a abrir la carpeta original para verificar la copia.")
    var checkedFiles = 0
    fun sha256(input: java.io.InputStream): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        input.use { stream ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    fun verify(source: DocumentFile, target: File, depth: Int) {
        require(depth <= 32) { "La carpeta contiene demasiados niveles anidados." }
        val children = source.listFiles()
        for (child in children) {
            val name = child.name?.takeIf { it.isNotBlank() && it != "." && it != ".." }
                ?: error("No se pudo verificar un nombre de archivo.")
            val copied = File(target, name)
            if (child.isDirectory) {
                require(copied.isDirectory) { "Falta una carpeta en la copia: $name" }
                verify(child, copied, depth + 1)
            } else if (child.isFile) {
                require(copied.isFile && copied.length() == child.length()) {
                    "La copia no coincide en tamaño: $name"
                }
                val sourceHash = context.contentResolver.openInputStream(child.uri)?.let { sha256(it) }
                    ?: error("No se pudo leer el original para verificar: $name")
                val copiedHash = sha256(copied.inputStream())
                require(sourceHash == copiedHash) { "La verificación SHA-256 falló: $name" }
                checkedFiles++
            }
        }
    }
    verify(root, destination, 0)
    require(checkedFiles > 0) { "No se encontraron archivos para verificar." }
}

private fun deleteCopiedSourceFiles(context: android.content.Context, treeUri: Uri, verifiedCopy: File) {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: error("La copia está segura, pero no se pudo abrir la carpeta original para limpiarla.")
    var deleted = 0
    fun sha256(input: java.io.InputStream): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        input.use { stream ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    fun remove(source: DocumentFile, target: File, depth: Int) {
        require(depth <= 32) { "La carpeta contiene demasiados niveles anidados." }
        for (child in source.listFiles()) {
            val name = child.name ?: error("Se encontró un archivo original sin nombre.")
            val copied = File(target, name)
            if (child.isDirectory) {
                remove(child, copied, depth + 1)
                if (child.listFiles().isEmpty() && !child.delete()) {
                    error("La copia está verificada, pero Android no permitió eliminar una carpeta vacía.")
                }
            } else if (child.isFile) {
                require(copied.isFile) {
                    "Se canceló la limpieza: falta el archivo correspondiente en la copia."
                }
                val originalHash = context.contentResolver.openInputStream(child.uri)?.let { sha256(it) }
                    ?: error("Se canceló la limpieza: no se pudo releer el original.")
                val copiedHash = sha256(copied.inputStream())
                require(originalHash == copiedHash) {
                    "Se canceló la limpieza: el original cambió después de verificar la copia."
                }
                if (!child.delete()) {
                    error("La copia está verificada, pero Android no permitió eliminar el original: $name")
                }
                deleted++
            }
        }
    }
    remove(root, verifiedCopy, 0)
    require(deleted > 0) { "No se eliminaron originales; se conservaron por seguridad." }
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
        resolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    } catch (_: SecurityException) {
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) { }
    }
}
