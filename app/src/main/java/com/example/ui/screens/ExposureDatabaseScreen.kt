package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ExposurePresetEntity
import com.example.domain.AstronomicalWindowType
import com.example.domain.CaptureBoundaryPreset
import com.example.domain.CaptureDurationOffsetPreset
import com.example.domain.SolarAstronomyEngine
import com.example.i18n.DomainLocalizer
import com.example.i18n.ExposureCategoryKey
import com.example.i18n.ExposureSeedLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalizedExposureContent
import com.example.i18n.OpticsLocalizer
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.EstenopoUiState
import kotlin.math.roundToInt

@Composable
fun ExposureDatabaseScreen(
    state: EstenopoUiState,
    exposurePresets: List<ExposurePresetEntity>,
    onSelectWindowType: (AstronomicalWindowType) -> Unit,
    onApplyStartPreset: (CaptureBoundaryPreset) -> Unit,
    onApplyEndPreset: (CaptureBoundaryPreset) -> Unit,
    onApplyEndOffset: (CaptureDurationOffsetPreset) -> Unit,
    onSelectYear: (Int) -> Unit,
    onCustomRangeChange: (Int, Int) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onApplyPreset: (ExposurePresetEntity) -> Unit,
    onAddCustomExposure: (String, String, Int, Int, String, String, String) -> Unit,
    onDeleteCustomExposure: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }

    val localizedPairs = remember(exposurePresets, state.selectedExposureCategory, state.exposureSearchQuery, activeLang) {
        exposurePresets.mapNotNull { preset ->
            val catMatch = state.selectedExposureCategory == ExposureCategoryKey.ALL.spanishDbValue ||
                preset.category == state.selectedExposureCategory
            if (!catMatch) return@mapNotNull null

            val localized = ExposureSeedLocalizer.localize(preset, activeLang, strings)
            val q = state.exposureSearchQuery.trim()
            val queryMatch = q.isEmpty() ||
                localized.title.contains(q, ignoreCase = true) ||
                localized.recommendedPaper.contains(q, ignoreCase = true) ||
                localized.description.contains(q, ignoreCase = true) ||
                localized.durationLabel.contains(q, ignoreCase = true) ||
                preset.title.contains(q, ignoreCase = true) ||
                preset.recommendedPaper.contains(q, ignoreCase = true) ||
                preset.description.contains(q, ignoreCase = true)
            if (queryMatch) preset to localized else null
        }
    }

    @Composable
    fun WindowAndDaylightSection() {
        // Configurable Solstices, Equinoxes, Start & End Presets Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(strings.expWindowTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${state.window.durationDays} ${strings.daysUnit}",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSelectYear((state.window.year - 1).coerceAtLeast(2020)) },
                                enabled = state.window.year > 2020,
                                modifier = Modifier.size(40.dp).testTag("btn_year_prev")
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${state.window.year}",
                                style = MonoMetricMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp).testTag("exp_year_label")
                            )
                            IconButton(
                                onClick = { onSelectYear((state.window.year + 1).coerceAtMost(2040)) },
                                enabled = state.window.year < 2040,
                                modifier = Modifier.size(40.dp).testTag("btn_year_next")
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Seasonal presets
                Text(strings.expSeasonalLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val seasonal = listOf(
                    AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
                    AstronomicalWindowType.EQUINOX_TO_SOLSTICE,
                    AstronomicalWindowType.SUMMER_SOLSTICE,
                    AstronomicalWindowType.WINTER_SOLSTICE,
                    AstronomicalWindowType.SPRING_EQUINOX,
                    AstronomicalWindowType.AUTUMN_EQUINOX,
                    AstronomicalWindowType.FULL_YEAR
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasonal) { wType ->
                        FilterChip(
                            selected = state.window.type == wType,
                            onClick = { onSelectWindowType(wType) },
                            label = { Text(DomainLocalizer.windowShortLabel(wType, activeLang)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                // Start preset chips + fine slider
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.expStartLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        DomainLocalizer.formatDayOfYear(state.window.startDayOfYear, activeLang),
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CaptureBoundaryPreset.entries) { preset ->
                        val targetDay = preset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
                        FilterChip(
                            selected = state.window.startDayOfYear == targetDay,
                            onClick = { onApplyStartPreset(preset) },
                            label = { Text(DomainLocalizer.boundaryPresetLabel(preset, activeLang)) }
                        )
                    }
                }
                Slider(
                    value = state.window.startDayOfYear.toFloat(),
                    onValueChange = { onCustomRangeChange(it.roundToInt(), state.window.endDayOfYear) },
                    valueRange = 1f..365f,
                    modifier = Modifier.testTag("slider_window_start")
                )

                // End preset chips + fine slider
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.expEndLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        DomainLocalizer.formatDayOfYear(state.window.endDayOfYear, activeLang),
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CaptureDurationOffsetPreset.entries) { off ->
                        val expectedEnd = SolarAstronomyEngine.wrapDay(state.window.startDayOfYear + off.offsetDays)
                        FilterChip(
                            selected = state.window.endDayOfYear == expectedEnd,
                            onClick = { onApplyEndOffset(off) },
                            label = { Text(DomainLocalizer.durationOffsetLabel(off, activeLang)) }
                        )
                    }
                    items(CaptureBoundaryPreset.entries.filter { it != CaptureBoundaryPreset.TODAY }) { preset ->
                        val targetDay = preset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
                        FilterChip(
                            selected = state.window.endDayOfYear == targetDay,
                            onClick = { onApplyEndPreset(preset) },
                            label = { Text(DomainLocalizer.boundaryPresetLabel(preset, activeLang)) }
                        )
                    }
                }
                Slider(
                    value = state.window.endDayOfYear.toFloat(),
                    onValueChange = { onCustomRangeChange(state.window.startDayOfYear, it.roundToInt()) },
                    valueRange = 1f..365f,
                    modifier = Modifier.testTag("slider_window_end")
                )
            }
        }

        // Compact Daylight Sunny-16 + Reciprocity Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "${strings.expDaylightHeaderPrefix}${state.metrics.fStop.roundToInt()} · ${DomainLocalizer.paperShortName(state.cameraConfig.paperType, activeLang)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DaylightSlotBox(strings.expSlotSun, OpticsLocalizer.formatDuration(state.metrics.sunny16ReciprocitySeconds, activeLang), Modifier.weight(1f))
                    DaylightSlotBox(strings.expSlotOvercast, OpticsLocalizer.formatDuration(state.metrics.overcastReciprocitySeconds, activeLang), Modifier.weight(1f))
                    DaylightSlotBox(strings.expSlotGolden, OpticsLocalizer.formatDuration(state.metrics.goldenHourReciprocitySeconds, activeLang), Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    fun DatabaseListSection() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${strings.expDatabaseTitle} (${localizedPairs.size})", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(
                onClick = { showAddDialog = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("exp_add_custom_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.expAddBtn)
            }
        }

        OutlinedTextField(
            value = state.exposureSearchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(strings.expSearchPlaceholder) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("exp_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ExposureCategoryKey.entries) { catKey ->
                FilterChip(
                    selected = state.selectedExposureCategory == catKey.spanishDbValue,
                    onClick = { onSelectCategory(catKey.spanishDbValue) },
                    label = { Text(catKey.label(strings)) },
                    modifier = Modifier.testTag("exp_cat_${catKey.spanishDbValue}")
                )
            }
        }

        localizedPairs.forEach { (preset, localized) ->
            ExposurePresetCard(
                preset = preset,
                localized = localized,
                onApply = { onApplyPreset(preset) },
                onDelete = if (preset.isCustom) ({ onDeleteCustomExposure(preset.id) }) else null
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isLandscapeTwoPane = maxWidth >= 600.dp && maxWidth > maxHeight
        if (isLandscapeTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WindowAndDaylightSection()
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DatabaseListSection()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WindowAndDaylightSection()
                DatabaseListSection()
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showAddDialog) {
        AddCustomExposureDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, cat, startDay, endDay, fStop, paper, notes ->
                onAddCustomExposure(title, cat, startDay, endDay, fStop, paper, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun DaylightSlotBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ExposurePresetCard(
    preset: ExposurePresetEntity,
    localized: LocalizedExposureContent,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(localized.categoryLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(localized.title, style = MaterialTheme.typography.titleSmall)
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.expCdDelete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Text(localized.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${localized.durationLabel} · ${preset.idealFStopRange}", style = MonoMetricSmall, color = MaterialTheme.colorScheme.primary)
                    Text(localized.recommendedPaper, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onApply,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("apply_exp_${preset.id}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.expBtnSimulate)
                }
            }
        }
    }
}

@Composable
private fun AddCustomExposureDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, String, String, String) -> Unit
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var fStop by remember { mutableStateOf("f/180 – f/240") }
    var paper by remember { mutableStateOf("Fomaspeed Pan N 312 (RC)") }
    var notes by remember { mutableStateOf("") }
    var startDay by remember { mutableIntStateOf(79) }
    var endDay by remember { mutableIntStateOf(172) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.expAddDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.expAddNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fStop,
                    onValueChange = { fStop = it },
                    label = { Text(strings.expAddFStopLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = paper,
                    onValueChange = { paper = it },
                    label = { Text(strings.expAddPaperLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${DomainLocalizer.formatDayOfYear(startDay, activeLang)} → ${DomainLocalizer.formatDayOfYear(endDay, activeLang)}",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(value = startDay.toFloat(), onValueChange = { startDay = it.roundToInt() }, valueRange = 1f..365f)
                Slider(value = endDay.toFloat(), onValueChange = { endDay = it.roundToInt() }, valueRange = 1f..365f)
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.expAddNotesLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, ExposureCategoryKey.SOLARGRAPHY.spanishDbValue, startDay, endDay, fStop, paper, notes)
                    }
                },
                enabled = title.isNotBlank()
            ) { Text(strings.btnSave) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.btnCancel) }
        }
    )
}
