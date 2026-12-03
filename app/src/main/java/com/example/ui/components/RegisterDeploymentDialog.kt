package com.example.ui.components

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DeployedCameraEntity
import com.example.i18n.LocalAppStrings
import com.example.service.PickupReminderScheduler
import com.example.ui.theme.MonoMetricSmall

@Composable
fun RegisterFieldDeploymentDialog(
    defaultName: String,
    defaultDurationDays: Int,
    locationLabel: String,
    onCreateTempPhotoUri: () -> Uri,
    onDismiss: () -> Unit,
    onConfirm: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String, spotPhotoUri: String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var spotName by remember(defaultName) { mutableStateOf(defaultName) }
    var daysText by remember(defaultDurationDays) { mutableStateOf(defaultDurationDays.coerceIn(1, 730).toString()) }
    var notes by remember { mutableStateOf("") }
    var spotPhotoUri by remember { mutableStateOf("") }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var reminderChecked by remember { mutableStateOf(true) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCaptureUri?.let { spotPhotoUri = it.toString() }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            spotPhotoUri = uri.toString()
        }
    }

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
        title = { Text(strings.deployTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${strings.deployLocationPrefix}: $locationLabel",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = spotName,
                    onValueChange = { spotName = it },
                    label = { Text(strings.deploySpotLabel) },
                    placeholder = { Text(strings.deploySpotPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_spot_name_input")
                )

                Text(
                    text = strings.deployDurationHeader,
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
                            label = { Text("${presetDays}${strings.dayShortSuffix}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = daysText,
                    onValueChange = { raw ->
                        daysText = raw.filter { it.isDigit() }.take(3)
                    },
                    label = { Text(strings.deployDaysLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_days_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.deployNotesLabel) },
                    placeholder = { Text(strings.deployNotesPlaceholder) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deploy_notes_input")
                )

                SpotPhotoPickerSection(
                    photoUri = spotPhotoUri,
                    onTakePhoto = {
                        val temp = onCreateTempPhotoUri()
                        pendingCaptureUri = temp
                        takePictureLauncher.launch(temp)
                    },
                    onPickGallery = {
                        pickPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = { spotPhotoUri = "" }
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
                        text = strings.deployReminderCheck,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (permissionDeniedNote) {
                    Text(
                        text = strings.deployNotifDenied,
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
                    onConfirm(spotName, days, canRemind, notes, spotPhotoUri)
                },
                modifier = Modifier.testTag("deploy_confirm_btn")
            ) {
                Text(strings.deployConfirmBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.btnCancel)
            }
        }
    )
}

@Composable
fun EditFieldDeploymentDialog(
    deployment: DeployedCameraEntity,
    onCreateTempPhotoUri: () -> Uri,
    onDismiss: () -> Unit,
    onConfirm: (notes: String, spotPhotoUri: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var notes by remember(deployment.id) { mutableStateOf(deployment.notes) }
    var spotPhotoUri by remember(deployment.id) { mutableStateOf(deployment.spotPhotoUri) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCaptureUri?.let { spotPhotoUri = it.toString() }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            spotPhotoUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.fieldEditDialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = deployment.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.deployNotesLabel) },
                    placeholder = { Text(strings.deployNotesPlaceholder) },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_deploy_notes_input")
                )
                SpotPhotoPickerSection(
                    photoUri = spotPhotoUri,
                    onTakePhoto = {
                        val temp = onCreateTempPhotoUri()
                        pendingCaptureUri = temp
                        takePictureLauncher.launch(temp)
                    },
                    onPickGallery = {
                        pickPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = { spotPhotoUri = "" }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(notes, spotPhotoUri) },
                modifier = Modifier.testTag("edit_deploy_save_btn")
            ) {
                Text(strings.btnSave)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.btnCancel)
            }
        }
    )
}

@Composable
private fun SpotPhotoPickerSection(
    photoUri: String,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = strings.deploySpotPhotoLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (photoUri.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = strings.deploySpotPhotoLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                OutlinedButton(
                    onClick = onRemovePhoto,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("deploy_remove_photo_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.deploySpotPhotoRemove)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onTakePhoto,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("deploy_take_photo_btn")
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.deploySpotPhotoTake, maxLines = 1)
            }
            OutlinedButton(
                onClick = onPickGallery,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("deploy_gallery_photo_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.deploySpotPhotoGallery, maxLines = 1)
            }
        }
    }
}
