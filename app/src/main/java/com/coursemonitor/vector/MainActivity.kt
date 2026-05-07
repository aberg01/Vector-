package com.coursemonitor.vector

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coursemonitor.vector.ui.theme.CourseMonitorTheme
import android.content.pm.PackageManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CourseMonitorTheme {
                val vm: CourseViewModel = viewModel()
                CourseMonitorScreen(vm)
            }
        }
    }
}

private enum class TargetField {
    ALTITUDE, SPEED, BEARING
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseMonitorScreen(vm: CourseViewModel) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        vm.refreshPermissionState()
    }

    LaunchedEffect(Unit) {
        vm.refreshPermissionState()
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    var editField by remember { mutableStateOf<TargetField?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kurs & Bewegung") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MonitoringCard(
                active = state.isMonitoring,
                permissionOk = state.locationPermissionGranted,
                onToggle = { vm.toggleMonitoring() },
            )

            state.hint?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text(
                text = "Tippe auf einen Wert, um ein Ziel festzulegen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ValueRow(
                icon = { Icon(Icons.Outlined.Terrain, contentDescription = null) },
                label = "Höhe (GPS)",
                valueCurrent = state.altitudeMeters?.let { String.format("%.0f m", it) } ?: "—",
                valueTarget = state.targetAltitudeMeters?.let { String.format("Ziel %.0f m", it) }
                    ?: "Kein Ziel",
                onClick = { editField = TargetField.ALTITUDE },
            )
            ValueRow(
                icon = { Icon(Icons.Outlined.Speed, contentDescription = null) },
                label = "Geschwindigkeit",
                valueCurrent = state.speedMps?.let { String.format("%.1f km/h", it * 3.6f) } ?: "—",
                valueTarget = state.targetSpeedKmh?.let { String.format("Ziel %.1f km/h", it) }
                    ?: "Kein Ziel",
                onClick = { editField = TargetField.SPEED },
            )
            ValueRow(
                icon = { Icon(Icons.Outlined.Navigation, contentDescription = null) },
                label = "Kurs über Grund",
                valueCurrent = state.bearingDegrees?.let { String.format("%.0f°", it) } ?: "—",
                valueTarget = state.targetBearingDegrees?.let { String.format("Ziel %.0f°", it) }
                    ?: "Kein Ziel",
                onClick = { editField = TargetField.BEARING },
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kursabweichung", style = MaterialTheme.typography.titleMedium)
                    val err = state.courseErrorDegrees
                    when {
                        err == null -> Text("Setze einen Zielkurs und bewege dich, um die Abweichung zu sehen.")
                        state.onCourse -> Text(
                            "Im Korridor (±6°). Sanfte Vibration bestätigt den Kurs.",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        else -> Text(
                            "Abweichung: ${String.format("%.1f°", err)} — " +
                                if (err > 0) "Ziel rechts (Doppelpuls)" else "Ziel links (langer Puls)",
                        )
                    }
                    val vn = state.velocityNorthMps
                    val ve = state.velocityEastMps
                    if (vn != null && ve != null) {
                        Text(
                            "Bewegungsvektor (lokal): Nord ${String.format("%.2f", vn)} m/s, " +
                                "Ost ${String.format("%.2f", ve)} m/s",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    when (val field = editField) {
        null -> Unit
        TargetField.ALTITUDE -> TargetDialog(
            title = "Zielhöhe",
            hint = "Meter über dem Ellipsoid (wie GPS)",
            initial = state.targetAltitudeMeters?.toString() ?: "",
            onDismiss = { editField = null },
            onClear = {
                vm.setTargetAltitudeMeters(null)
                editField = null
            },
            onSave = { text ->
                val v = text.replace(',', '.').trim().toDoubleOrNull()
                vm.setTargetAltitudeMeters(v)
                editField = null
            },
        )
        TargetField.SPEED -> TargetDialog(
            title = "Zielgeschwindigkeit",
            hint = "Kilometer pro Stunde",
            initial = state.targetSpeedKmh?.toString() ?: "",
            onDismiss = { editField = null },
            onClear = {
                vm.setTargetSpeedKmh(null)
                editField = null
            },
            onSave = { text ->
                val v = text.replace(',', '.').trim().toFloatOrNull()
                vm.setTargetSpeedKmh(v)
                editField = null
            },
        )
        TargetField.BEARING -> TargetDialog(
            title = "Zielkurs",
            hint = "Grad (0° = Nord, im Uhrzeigersinn)",
            initial = state.targetBearingDegrees?.toString() ?: "",
            onDismiss = { editField = null },
            onClear = {
                vm.setTargetBearingDegrees(null)
                editField = null
            },
            onSave = { text ->
                val v = text.replace(',', '.').trim().toFloatOrNull()
                vm.setTargetBearingDegrees(v)
                editField = null
            },
        )
    }
}

@Composable
private fun MonitoringCard(
    active: Boolean,
    permissionOk: Boolean,
    onToggle: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() },
        colors = CardDefaults.cardColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (active) "Überwachung aktiv" else "Überwachung aus",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when {
                    !permissionOk -> "Standortfreigabe erforderlich — bitte in den Systemeinstellungen erlauben."
                    active -> "Vibration: im Kurs weicher Puls; zu weit links/rechts unterschiedliche Muster."
                    else -> "Tippe hier, um die Kursüberwachung ein- oder auszuschalten."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ValueRow(
    icon: @Composable () -> Unit,
    label: String,
    valueCurrent: String,
    valueTarget: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(valueCurrent, style = MaterialTheme.typography.titleMedium)
                Text(
                    valueTarget,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TargetDialog(
    title: String,
    hint: String,
    initial: String,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                TextButton(onClick = onClear) { Text("Ziel löschen") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) { Text("Speichern") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        },
    )
}
