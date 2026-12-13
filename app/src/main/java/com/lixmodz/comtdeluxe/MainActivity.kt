package com.lixmodz.comtdeluxe

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("comt_deluxe", MODE_PRIVATE)
        setContent {
            MaterialTheme {
                ComTDeluxeApp(
                    savedFolder = prefs.getString("game_folder", null),
                    savedDriver = prefs.getString("driver_uri", null),
                    savedKeys = prefs.getString("keys_uri", null),
                    savedFirmware = prefs.getString("firmware_uri", null),
                    onSave = { key, value -> prefs.edit().putString(key, value).apply() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComTDeluxeApp(
    savedFolder: String?,
    savedDriver: String?,
    savedKeys: String?,
    savedFirmware: String?,
    onSave: (String, String) -> Unit
) {
    val context = LocalContext.current
    var folder by remember { mutableStateOf(savedFolder) }
    var driver by remember { mutableStateOf(savedDriver) }
    var keys by remember { mutableStateOf(savedKeys) }
    var firmware by remember { mutableStateOf(savedFirmware) }
    var notice by remember { mutableStateOf("Selecciona la carpeta de tu copia de Mario Kart 8 Deluxe para comenzar.") }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            keepPermission(context.contentResolver, uri)
            folder = uri.toString()
            onSave("game_folder", uri.toString())
            notice = "Folder Game guardada. La integración del proceso de recopilación todavía está pendiente."
        }
    }
    val driverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); driver = uri.toString(); onSave("driver_uri", uri.toString()) }
    }
    val keysPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); keys = uri.toString(); onSave("keys_uri", uri.toString()) }
    }
    val firmwarePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keepPermission(context.contentResolver, uri); firmware = uri.toString(); onSave("firmware_uri", uri.toString()) }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("ComT-Deluxe", fontWeight = FontWeight.Bold)
                    Text("Mario Kart 8 Deluxe · Android", style = MaterialTheme.typography.labelSmall)
                }
            })
        }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.background).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TU JUEGO", style = MaterialTheme.typography.labelMedium)
                    Text("Mario Kart 8 Deluxe", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Aplicación dedicada a un solo juego.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Text("  Seleccionar Folder Game")
                    }
                    Text(if (folder == null) "Ninguna carpeta seleccionada" else "Folder Game guardada en este dispositivo",
                        style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionTitle("Biblioteca del juego")
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(Icons.Rounded.SportsEsports, contentDescription = null)
                        Text("  Estado del juego", fontWeight = FontWeight.SemiBold)
                    }
                    Text(if (folder == null) "Primero selecciona Folder Game." else "Carpeta guardada. Falta conectar el importador/recopilador de DroidPlay Core.")
                    Text("El inicio automático y la preparación persistente se activarán cuando el runtime esté integrado; esta pantalla no simula que el juego ya está listo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SectionTitle("Recursos y configuración")
            ResourceCard("Drivers", "Importar un archivo de driver Vulkan compatible", driver != null) {
                driverPicker.launch(arrayOf("*/*"))
            }
            ResourceCard("Prod.keys", "Seleccionar tus propias claves locales", keys != null) {
                keysPicker.launch(arrayOf("*/*"))
            }
            ResourceCard("Firmware", "Importar un paquete de firmware propio", firmware != null) {
                firmwarePicker.launch(arrayOf("*/*"))
            }
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(Icons.Rounded.Settings, contentDescription = null)
                        Text("  Ajustes", fontWeight = FontWeight.SemiBold)
                    }
                    Text("Configuración dedicada para Mario Kart 8 Deluxe. Las opciones gráficas y de rendimiento aparecerán al integrar el runtime.")
                }
            }
            if (notice.isNotBlank()) {
                Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(12.dp))
            Text("ComT-Deluxe 0.1.0 · Interfaz inicial", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ResourceCard(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(if (selected) "Cambiar archivo" else "Importar $title")
            }
            Text(if (selected) "Archivo seleccionado y referencia guardada" else "Sin archivo seleccionado",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun keepPermission(resolver: android.content.ContentResolver, uri: Uri) {
    try {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) { }
}
