package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.service.PickupReminderScheduler
import com.example.ui.theme.MonoMetricSmall

@Composable
fun RegisterFieldDeploymentDialog(
    defaultName: String,
    defaultDurationDays: Int,
    locationLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String) -> Unit
) {
    val context = LocalContext.current
    var spotName by remember(defaultName) { mutableStateOf(defaultName) }
    var daysText by remember(defaultDurationDays) { mutableStateOf(defaultDurationDays.coerceIn(1, 730).toString()) }
    var notes by remember { mutableStateOf("") }
    var reminderChecked by remember { mutableStateOf(true) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderChecked = true
            permissionDeniedNote = false
        } else {
            reminderChecked = false
            permissionDeniedNote = true
        }
    }

    fun requestReminderPermissionOrToggle(targetChecked: Boolean) {
        if (!targetChecked) {
            reminderChecked = false
            permissionDeniedNote = false
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PickupReminderScheduler.hasNotificationPermission(context)
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            reminderChecked = true
            permissionDeniedNote = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar cámara en campo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ubicación: $locationLabel",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = spotName,
                    onValueChange = { spotName = it },
                    label = { Text("Lugar / nombre de cámara") },
                    placeholder = { Text("Ej. Farola Sur Parque") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_spot_name_input")
                )

                Text(
                    text = "Duración prevista (días)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7, 30, 90, 180).forEach { presetDays ->
                        FilterChip(
                            selected = daysText.toIntOrNull() == presetDays,
                            onClick = { daysText = presetDays.toString() },
                            label = { Text("${presetDays}d") }
                        )
                    }
                }

                OutlinedTextField(
                    value = daysText,
                    onValueChange = { raw ->
                        daysText = raw.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Días hasta recogida") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_days_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas de ocultación (opcional)") },
                    placeholder = { Text("Ej. Con brida negra en poste oeste") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_notes_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { requestReminderPermissionOrToggle(!reminderChecked) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = reminderChecked,
                        onCheckedChange = { checked -> requestReminderPermissionOrToggle(checked) },
                        modifier = Modifier.testTag("deploy_reminder_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Programar aviso local de recogida",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (permissionDeniedNote) {
                    Text(
                        text = "Permiso de notificaciones denegado: la cámara se registrará sin alarma.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = (daysText.toIntOrNull() ?: defaultDurationDays).coerceIn(1, 730)
                    val canRemind = reminderChecked && PickupReminderScheduler.hasNotificationPermission(context)
                    onConfirm(spotName, days, canRemind, notes)
                },
                modifier = Modifier.testTag("deploy_confirm_btn")
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
