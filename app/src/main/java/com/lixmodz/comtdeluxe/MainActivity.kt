package com.lixmodz.comtdeluxe

import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.snapshotFlow
import com.nx.android.PortService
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
import kotlinx.coroutines.withTimeout
import java.io.File
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
                    savedFolder = prefs.getString("game_folder", null),
                    savedDriver = prefs.getString("driver_uri", null),
                    savedKeys = prefs.getString("keys_uri", null),
                    savedFirmware = prefs.getString("firmware_uri", null),
                    onSave = { key, value -> prefs.edit().putString(key, value).apply() },
                    onPrepare = { gameFolder, keysUri, report -> prepareAndLaunch(gameFolder, keysUri, report) }
                )
            }
        }
        val preparedPack = prefs.getString("prepared_pack_path", null)
        if (!preparedPack.isNullOrBlank() && File(preparedPack).isDirectory) {
            window.decorView.post {
                startActivity(Intent(this, Nx2MainActivity::class.java)
                    .setAction(GameShortcuts.ACTION)
                    .putExtra(GameShortcuts.EXTRA_TITLE_ID, MARIO_KART_TITLE_ID)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")))
                    status("Concede acceso a todos los archivos y vuelve a pulsar PREPARAR Y JUGAR.", true)
                    return@launch
                }
                val gameFolder = resolveStorageUri(gameFolderUri, tree = true)
                    ?: error("La carpeta debe estar en el almacenamiento local principal del teléfono.")
                val keysFile = resolveStorageUri(keysUri, tree = false)
                    ?: error("Prod.keys debe estar en el almacenamiento local principal del teléfono.")
                require(gameFolder.isDirectory) { "La selección de Folder Game no es una carpeta válida." }
                require(keysFile.isFile && keysFile.length() > 0L) { "El archivo Prod.keys no existe o está vacío." }
                check(!portState.running) { "Nx2Arm ya está preparando otro juego." }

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
                    val driverFile = resolveStorageUri(driverUri, tree = false)
                        ?: error("No se encontró el archivo de driver seleccionado.")
                    status("Instalando el driver Vulkan en el almacenamiento privado…")
                    driverRepository.install(driverFile).getOrThrow().library.absolutePath
                } else {
                    driverRepository.ensureShipped()
                    driverRepository.builtIn()?.library?.absolutePath.orEmpty()
                }

                val firmwareUri = resourcePrefs.getString("firmware_uri", null)
                val firmwarePath = if (!firmwareUri.isNullOrBlank()) {
                    val firmwareZip = resolveStorageUri(firmwareUri, tree = false)
                        ?: error("No se encontró el ZIP de firmware seleccionado.")
                    status("Importando firmware al almacenamiento privado…")
                    withContext(Dispatchers.IO) { firmwareRepository.unpack(firmwareZip) }
                    firmwareRepository.folder ?: error("El ZIP no contiene archivos .nca válidos.")
                } else {
                    firmwareRepository.folder.orEmpty()
                }

                status("Preparando Mario Kart 8 Deluxe localmente. Este proceso puede tardar bastante…")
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
                require(packPath.isNotBlank() && File(packPath).isDirectory) {
                    "Nx2Arm terminó sin un paquete de juego verificable."
                }
                getSharedPreferences("comt_deluxe", MODE_PRIVATE).edit()
                    .putString("prepared_pack_path", packPath).apply()
                status("Preparación verificada. Abriendo Mario Kart 8 Deluxe…")
                startActivity(Intent(this@MainActivity, Nx2MainActivity::class.java)
                    .setAction(GameShortcuts.ACTION)
                    .putExtra(GameShortcuts.EXTRA_TITLE_ID, MARIO_KART_TITLE_ID)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
                status("Paquete preparado. Se solicitó el inicio del juego.", true)
            } catch (error: Exception) {
                status("No se pudo preparar el juego: ${error.message ?: error.javaClass.simpleName}", true)
            }
        }
    }

    private fun resolveStorageUri(value: String, tree: Boolean): File? = runCatching {
        val uri = Uri.parse(value)
        val documentId = if (tree) DocumentsContract.getTreeDocumentId(uri)
                         else DocumentsContract.getDocumentId(uri)
        val split = documentId.split(":", limit = 2)
        if (split.size != 2) return@runCatching null
        val volume = split[0]
        val root = if (volume.equals("primary", ignoreCase = true)) {
            Environment.getExternalStorageDirectory()
        } else {
            File("/storage/$volume")
        }
        File(root, split[1]).canonicalFile.takeIf { it.exists() }
    }.getOrNull()

    companion object {
        private const val MARIO_KART_TITLE_ID = "0100152000022000"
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
    val profile = remember { runCatching { MarioKartProfile.load(context) }.getOrNull() }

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
                    Text("ComT-DELUXE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = RacingLime)
                    Text("MARIO KART 8 DELUXE  •  ANDROID", style = MaterialTheme.typography.labelSmall, color = RacingMuted)
                }
                Surface(shape = CircleShape, color = Color(0xFF26351B)) {
                    Text("MK8", modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = RacingLime, fontWeight = FontWeight.ExtraBold)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = RacingPanel), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = RacingLime)
                        Text("TU JUEGO", style = MaterialTheme.typography.labelMedium, color = RacingLime, fontWeight = FontWeight.Bold)
                    }
                    Text("Mario Kart 8\nDeluxe", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, lineHeight = MaterialTheme.typography.headlineMedium.lineHeight)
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
                        Text(if (preparing) "PREPARANDO MARIO KART 8 DELUXE…" else "PREPARAR Y JUGAR", fontWeight = FontWeight.Bold)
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
                    Text("Configuración de pantalla, rendimiento, controles y opciones gráficas. Los controles funcionales se conectarán con el motor.", color = RacingMuted, style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RacingMuted)
                        Text("  Perfil exclusivo de Mario Kart 8 Deluxe", color = RacingMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Text(notice, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Text("COMT-DELUXE  •  BUILD DE INTERFAZ 0.3", color = RacingMuted, style = MaterialTheme.typography.labelSmall)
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
