package com.lixmodz.comtdeluxe

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.snapshotFlow
import com.nx.android.PortService
import com.nx.android.R
import com.nx.android.MainActivity as Nx2MainActivity
import com.nx.android.data.Player
import com.nx.android.game.GameActivity
import com.nx.android.data.library.LibraryFileScanner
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
private val RacingLime = Color(0xFFE3A12F)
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
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFFB9C2C9),
                background = RacingBg,
                surface = RacingPanel,
                surfaceVariant = Color(0xFF202B36),
                onSurface = Color(0xFFF3F6F8),
                onSurfaceVariant = RacingMuted
            )) {
                ComTDeluxeApp(
                    savedFolder = prefs.getString("game_folder", null),
                    savedDriver = prefs.getString("driver_uri", null),
                    savedKeys = prefs.getString("keys_uri", null),
                    savedFirmware = prefs.getString("firmware_uri", null),
                    onSave = { key, value -> prefs.edit().putString(key, value).apply() },
                    onPrepare = { gameFolder, keysUri, report -> prepareAndLaunch(gameFolder, keysUri, report) }
                )
            }
        }
        // Restauración al abrir ComT: si el proceso :play sigue vivo, recuperar su pantalla
        // en vez de crear otra solicitud de lanzamiento. Solo restaurar en una creación nueva;
        // una recreación por configuración no debe duplicar el inicio.
        if (savedInstanceState == null) {
            if (Player.playProcessAlive(this)) {
                window.decorView.post { GameActivity.resume(this) }
            } else {
                val preparedPack = prefs.getString("prepared_pack_path", null)
                if (!preparedPack.isNullOrBlank() && isValidDyingLightPack(File(preparedPack))) {
                    window.decorView.post { launchDyingLight() }
                } else if (!preparedPack.isNullOrBlank()) {
                    prefs.edit().remove("prepared_pack_path").apply()
                }
            }
        }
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
                    gameFolder.deleteRecursively()
                    check(stagingFolder.renameTo(gameFolder)) {
                        "No se pudo finalizar la copia local de la carpeta del juego."
                    }
                }
                val baseGameFile = findBaseGameFile(gameFolder)
                status("Juego base detectado: ${baseGameFile.name}. Se enviará la carpeta completa a Nx2Arm para que examine e incorpore las actualizaciones y DLC vecinos.")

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

                status("Preparando Dying Light: Platinum Edition localmente. Este proceso puede tardar bastante…")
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
                require(packPath.isNotBlank() && isValidDyingLightPack(File(packPath))) {
                    "Nx2Arm terminó, pero el paquete no contiene un manifiesto válido para Dying Light: Platinum Edition."
                }
                getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                    .putString("prepared_pack_path", File(packPath).canonicalPath).apply()
                status("Paquete de Dying Light: Platinum Edition verificado. Abriendo el runtime…")
                launchDyingLight()
                status("Paquete preparado. Se solicitó el inicio de Dying Light: Platinum Edition.", true)
            } catch (error: Exception) {
                status("No se pudo preparar el juego: ${error.message ?: error.javaClass.simpleName}", true)
            }
        }
    }

    private fun launchDyingLight() {
        val logFile = File(getExternalFilesDir("logs") ?: File(filesDir, "logs"), "dying-light-launch.log")
        fun log(stage: String, detail: String, error: Throwable? = null) {
            val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date())
            val stack = if (error == null) "" else "\n" + android.util.Log.getStackTraceString(error)
            val line = "[$time][$stage] $detail$stack\n"
            android.util.Log.e("ComTDyingLight", line)
            runCatching { logFile.parentFile?.mkdirs(); logFile.appendText(line) }
        }
        log("LAUNCH", "Inicio de launchDyingLight()")
        try {
            val prefs = getSharedPreferences("comt_deluxe", MODE_PRIVATE)
            val packPath = prefs.getString("prepared_pack_path", null)
            log("PACK_PATH", "prepared_pack_path=$packPath")
            if (packPath.isNullOrBlank()) error("No se encontró el paquete preparado de Dying Light.")
            val pack = File(packPath)
            log("PACK_CHECK", "exists=${pack.exists()} directory=${pack.isDirectory} path=${pack.absolutePath}")
            if (!isValidDyingLightPack(pack)) error("El paquete no es válido o falta nx2a-data.json.")
            val ported = LibraryFileScanner.portFromPack(pack)
                ?: error("LibraryFileScanner.portFromPack devolvió null.")
            log("PORT_OK", "titleId=${ported.titleId}; pack=${ported.pack.absolutePath}")
            if (!ported.titleId.equals(DYING_LIGHT_TITLE_ID, ignoreCase = true)) {
                error("Title ID incorrecto: ${ported.titleId}; esperado=$DYING_LIGHT_TITLE_ID")
            }
            log("PLAYER_RUN", "Invocando Player.run()")
            Player.run(this, ported, "Dying Light: Platinum Edition") { ready ->
                log("PLAYER_CALLBACK", "ready=$ready (solo confirma startActivity)")
                if (!ready) android.widget.Toast.makeText(this, "Nx2Arm no pudo abrir Dying Light. Log: ${logFile.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
            }
            log("PLAYER_RUN", "Player.run terminó sin excepción")
        } catch (error: Throwable) {
            log("LAUNCH_ERROR", error.message ?: error.javaClass.name, error)
            android.widget.Toast.makeText(this, "Error al abrir: ${error.message ?: error.javaClass.simpleName}. Log: ${logFile.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun isValidDyingLightPack(pack: File): Boolean = runCatching {
        if (!pack.isDirectory) return@runCatching false
        val manifest = File(pack, "nx2a-data.json")
        if (!manifest.isFile || manifest.length() <= 0L) return@runCatching false
        JSONObject(manifest.readText()).optString("title_id")
            .equals(DYING_LIGHT_TITLE_ID, ignoreCase = true)
    }.getOrDefault(false)

    companion object {
        private const val DYING_LIGHT_TITLE_ID = "01008C8012920000"
    }
}

@Composable
private fun ComTDeluxeApp(
    savedFolder: String?,
    savedDriver: String?,
    savedKeys: String?,
    savedFirmware: String?,
    onSave: (String, String) -> Unit,
    onPrepare: (String, String, (String, Boolean) -> Unit) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var folder by remember { mutableStateOf(savedFolder) }
    var driver by remember { mutableStateOf(savedDriver) }
    var keys by remember { mutableStateOf(savedKeys) }
    var firmware by remember { mutableStateOf(savedFirmware) }
    var notice by remember { mutableStateOf("Selecciona la carpeta que contiene tu copia del juego.") }
    var preparing by remember { mutableStateOf(false) }
    var folderSummary by remember { mutableStateOf("Aún no se ha analizado ninguna carpeta.") }
    val profile = remember { runCatching { DyingLightProfile.load(context) }.getOrNull() }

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
                .remove("prepared_pack_path").apply()
            onSave("game_folder", uri.toString())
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
                    Text("DYING LIGHT: PLATINUM EDITION", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = RacingLime)
                    Text("DYING LIGHT: PLATINUM EDITION  •  ANDROID", style = MaterialTheme.typography.labelSmall, color = RacingMuted)
                }
                Image(painter = painterResource(R.drawable.waa_hat), contentDescription = "Dying Light", modifier = Modifier.size(58.dp))
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = RacingLime)
                        Text("TU JUEGO", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                    }
                    Text("Dying Light:\nPlatinum Edition", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, lineHeight = MaterialTheme.typography.headlineMedium.lineHeight)
                    Text("Una experiencia dedicada. Un solo juego. Tu biblioteca siempre lista.", color = RacingMuted, style = MaterialTheme.typography.bodyMedium)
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
                                onPrepare(gameFolder, keyFile) { message, done ->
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
                        Text(if (preparing) "PREPARANDO DYING LIGHT: PLATINUM EDITION…" else "PREPARAR Y JUGAR", fontWeight = FontWeight.Bold)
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
                            } ?: "No se pudo cargar el perfil Android del juego.",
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
                            "El perfil de referencia figura como jugable en Adreno 830; el paquete se valida antes de abrirlo.",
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
                    Text("Configuración de pantalla, rendimiento, controles y opciones gráficas. Los controles funcionales se conectarán con el motor.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RacingMuted)
                        Text("  Perfil exclusivo de Dying Light: Platinum Edition", color = RacingMuted, style = MaterialTheme.typography.labelMedium)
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

/**
 * Nx2Arm's phone porter accepts the base game file, not its containing directory.
 * Updates/DLC stay beside it in the copied folder so the upstream pipeline can discover them.
 */
private fun findBaseGameFile(gameFolder: File): File {
    val extensions = setOf(".nsp", ".xci", ".nsz", ".xcz")
    val candidates = gameFolder.walkTopDown()
        .maxDepth(3)
        .filter { it.isFile && extensions.any { ext -> it.name.endsWith(ext, ignoreCase = true) } }
        .toList()
    require(candidates.isNotEmpty()) {
        "No se encontró el archivo base del juego (.NSP, .XCI, .NSZ o .XCZ). Selecciona la carpeta que contiene tu copia."
    }
    // Separate update/DLC files commonly carry a [vNNNN] version marker. Prefer the
    // untagged base title; if there is no unambiguous choice, ask for a cleaner folder.
    val untaggedOrBaseVersion = candidates.filter {
        !Regex("(?i)\\[v\\d+]").containsMatchIn(it.name) ||
            Regex("(?i)\\[v0+]").containsMatchIn(it.name)
    }
    val baseCandidates = if (untaggedOrBaseVersion.isNotEmpty()) untaggedOrBaseVersion else candidates
    require(baseCandidates.size == 1) {
        "Se encontraron varios archivos que podrían ser el juego base. Deja un único archivo base sin etiqueta [vNNNN] en la carpeta y conserva las actualizaciones/DLC junto a él."
    }
    return baseCandidates.single()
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
