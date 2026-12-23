package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OfflineCitiesDirectory
import com.example.data.RemoteVersionConfig
import com.example.domain.PrayerTimeCalculator
import com.example.model.AdhanSound
import com.example.model.DailyPrayerSchedule
import com.example.model.JamatConfig
import com.example.model.OfflineCity
import com.example.model.PrayerAlertConfig
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.model.SavedLocation
import com.example.ui.theme.TabularTimeStyle
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
  currentLocation: SavedLocation,
  isFetchingGps: Boolean,
  onUseGpsClick: () -> Unit,
  onSelectCity: (OfflineCity) -> Unit,
  onSaveManualCoords: (Double, Double, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var searchQuery by remember { mutableStateOf("") }
  var showManualCoords by remember { mutableStateOf(false) }
  var latText by remember { mutableStateOf(currentLocation.latitude.toString()) }
  var lonText by remember { mutableStateOf(currentLocation.longitude.toString()) }
  var labelText by remember { mutableStateOf("") }
  var coordError by remember { mutableStateOf<String?>(null) }

  val filteredCities =
    remember(searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) {
        OfflineCitiesDirectory.cities
      } else {
        OfflineCitiesDirectory.cities.filter {
          it.name.lowercase().contains(q) || it.country.lowercase().contains(q)
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text = "Location & Offline Cities",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Works 100% offline once set. Use GPS or pick a city below.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            onUseGpsClick()
            onDismiss()
          },
          enabled = !isFetchingGps,
          modifier = Modifier.weight(1f).testTag("sheet_gps_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (isFetchingGps) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.MyLocation,
              contentDescription = "Detect GPS Location",
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text("Use GPS")
        }

        OutlinedButton(
          onClick = { showManualCoords = !showManualCoords },
          modifier = Modifier.testTag("toggle_manual_coords_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(if (showManualCoords) "City List" else "Coordinates")
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (showManualCoords) {
        OutlinedTextField(
          value = labelText,
          onValueChange = { labelText = it },
          label = { Text("Location Name (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("manual_label_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = latText,
            onValueChange = {
              latText = it
              coordError = null
            },
            label = { Text("Latitude") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("manual_lat_input"),
          )
          OutlinedTextField(
            value = lonText,
            onValueChange = {
              lonText = it
              coordError = null
            },
            label = { Text("Longitude") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("manual_lon_input"),
          )
        }
        if (coordError != null) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = coordError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = {
            val lat = latText.toDoubleOrNull()
            val lon = lonText.toDoubleOrNull()
            if (lat == null || lon == null || lat !in -89.9..89.9 || lon !in -180.0..180.0) {
              coordError = "Enter valid latitude (-89.9..89.9) and longitude (-180..180)."
            } else {
              onSaveManualCoords(lat, lon, labelText)
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("save_manual_coords_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text("Save Offline Coordinates")
        }
      } else {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search offline cities...") },
          leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = "Search cities")
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("city_search_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        ) {
          items(filteredCities, key = { "${it.name}_${it.country}" }) { city ->
            val isSelected =
              city.name.equals(currentLocation.cityName, ignoreCase = true) &&
                city.country.equals(currentLocation.countryName, ignoreCase = true)
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    onSelectCity(city)
                    onDismiss()
                  }
                  .padding(vertical = 12.dp, horizontal = 4.dp)
                  .testTag("offline_city_${city.name.lowercase().replace(" ", "_")}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = city.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = city.country,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isSelected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Selected city",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrayerAlertEditorSheet(
  prayerType: PrayerType,
  config: PrayerAlertConfig,
  previewingSound: AdhanSound?,
  onConfigChanged: (PrayerAlertConfig) -> Unit,
  onPreviewSound: (AdhanSound) -> Unit,
  onStopPreview: () -> Unit,
  onSendTestNotification: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val offsets = listOf(0, 5, 10, 15, 30)

  ModalBottomSheet(
    onDismissRequest = {
      onStopPreview()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${prayerType.displayName} Alert",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Customize reminder timing & Adhan sound",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = config.enabled,
          onCheckedChange = { enabled -> onConfigChanged(config.copy(enabled = enabled)) },
          modifier = Modifier.testTag("sheet_prayer_enable_switch"),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Reminder Timing",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        offsets.forEach { offset ->
          val label = if (offset == 0) "At prayer time" else "$offset min before"
          FilterChip(
            selected = config.offsetMinutes == offset,
            onClick = { onConfigChanged(config.copy(offsetMinutes = offset)) },
            label = { Text(label) },
            modifier = Modifier.testTag("offset_chip_$offset"),
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Adhan Sound",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          AdhanSound.entries.forEachIndexed { idx, sound ->
            val isSelected = config.sound == sound
            val isPlaying = previewingSound == sound
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onConfigChanged(config.copy(sound = sound)) }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
                  .testTag("sound_option_${sound.id}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = isSelected,
                onClick = { onConfigChanged(config.copy(sound = sound)) },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = sound.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = sound.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (sound != AdhanSound.SILENT) {
                IconButton(
                  onClick = { onPreviewSound(sound) },
                  modifier = Modifier.testTag("preview_sound_${sound.id}"),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Stop preview" else "Preview ${sound.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            if (idx < AdhanSound.entries.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onSendTestNotification,
          modifier = Modifier.testTag("test_notification_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Test Alert")
        }

        Button(
          onClick = {
            onStopPreview()
            onDismiss()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("done_alert_sheet_button"),
        ) {
          Text("Done")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JamatEditorSheet(
  prayerType: PrayerType,
  config: JamatConfig,
  schedule: DailyPrayerSchedule?,
  use24HourFormat: Boolean,
  onConfigChanged: (JamatConfig) -> Unit,
  onResetDefault: () -> Unit,
  onDismiss: () -> Unit,
  customTitle: String? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val quickOffsets = listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 60)
  val minutePresets = listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55)
  val displayTitle = customTitle ?: "${prayerType.displayName} Jamat"

  val previewTime =
    if (schedule != null) {
      PrayerTimeCalculator.formatMinutes(
        PrayerTimeCalculator.jamatMinutesFor(schedule, prayerType, config),
        use24HourFormat,
      )
    } else {
      PrayerTimeCalculator.formatMinutes(
        (config.fixedHour * 60 + config.fixedMinute).toDouble(),
        use24HourFormat,
      )
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = displayTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Mosque congregation time · no notification sent",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = previewTime,
            style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !config.useFixedTime,
          onClick = { onConfigChanged(config.copy(useFixedTime = false)) },
          label = { Text("After Start (+min)", maxLines = 1, softWrap = false) },
          modifier = Modifier.testTag("jamat_mode_relative"),
        )
        FilterChip(
          selected = config.useFixedTime,
          onClick = {
            val baseMins =
              schedule?.let {
                PrayerTimeCalculator.jamatMinutesFor(it, prayerType, config).toInt()
              } ?: (config.fixedHour * 60 + config.fixedMinute)
            val norm = ((baseMins % 1440) + 1440) % 1440
            onConfigChanged(
              config.copy(
                useFixedTime = true,
                fixedHour = norm / 60,
                fixedMinute = norm % 60,
              )
            )
          },
          label = { Text("Fixed Mosque Time", maxLines = 1, softWrap = false) },
          modifier = Modifier.testTag("jamat_mode_fixed"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (!config.useFixedTime) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Select delay after ${prayerType.displayName} begins",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = if (config.offsetMinutes == 0) "Exact" else "+${config.offsetMinutes} min",
                style = TabularTimeStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              quickOffsets.forEach { mins ->
                FilterChip(
                  selected = config.offsetMinutes == mins,
                  onClick = { onConfigChanged(config.copy(offsetMinutes = mins)) },
                  label = {
                    Text(
                      text = if (mins == 0) "Exact" else "+${mins}m",
                      maxLines = 1,
                      softWrap = false,
                    )
                  },
                  modifier = Modifier.testTag("jamat_preset_$mins"),
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            androidx.compose.material3.Slider(
              value = config.offsetMinutes.toFloat().coerceIn(0f, 60f),
              onValueChange = {
                onConfigChanged(config.copy(offsetMinutes = it.toInt()))
              },
              valueRange = 0f..60f,
              modifier = Modifier.fillMaxWidth().testTag("jamat_offset_slider"),
            )
          }
        }
      } else {
        val isPm = config.fixedHour >= 12
        val selectedHour12 =
          when {
            config.fixedHour == 0 -> 12
            config.fixedHour > 12 -> config.fixedHour - 12
            else -> config.fixedHour
          }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Select Hour",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                  selected = !isPm,
                  onClick = {
                    if (isPm) {
                      onConfigChanged(config.copy(fixedHour = (config.fixedHour - 12).coerceAtLeast(0)))
                    }
                  },
                  label = { Text("AM", maxLines = 1, softWrap = false) },
                  modifier = Modifier.testTag("jamat_fixed_am"),
                )
                FilterChip(
                  selected = isPm,
                  onClick = {
                    if (!isPm) {
                      onConfigChanged(config.copy(fixedHour = (config.fixedHour + 12).coerceAtMost(23)))
                    }
                  },
                  label = { Text("PM", maxLines = 1, softWrap = false) },
                  modifier = Modifier.testTag("jamat_fixed_pm"),
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              (1..12).forEach { h12 ->
                val isSelected = selectedHour12 == h12
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    val newHour24 =
                      when {
                        isPm && h12 < 12 -> h12 + 12
                        !isPm && h12 == 12 -> 0
                        else -> h12
                      }
                    onConfigChanged(config.copy(fixedHour = newHour24))
                  },
                  label = {
                    Text(
                      text = h12.toString(),
                      style = TabularTimeStyle.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                      maxLines = 1,
                      softWrap = false,
                    )
                  },
                  modifier = Modifier.testTag("jamat_hour_$h12"),
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Select Minute",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = String.format(Locale.US, ":%02d", config.fixedMinute),
                style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
              )
            }

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              minutePresets.forEach { minVal ->
                val isSelected = config.fixedMinute == minVal
                FilterChip(
                  selected = isSelected,
                  onClick = { onConfigChanged(config.copy(fixedMinute = minVal)) },
                  label = {
                    Text(
                      text = String.format(Locale.US, ":%02d", minVal),
                      style = TabularTimeStyle.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                      maxLines = 1,
                      softWrap = false,
                    )
                  },
                  modifier = Modifier.testTag("jamat_min_$minVal"),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onResetDefault, modifier = Modifier.testTag("jamat_reset_single")) {
          Text("Reset Default")
        }
        Button(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("jamat_done_button"),
        ) {
          Text("Done")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MosqueJamatOverviewSheet(
  settings: PrayerSettings,
  schedule: DailyPrayerSchedule?,
  nowMillis: Long,
  onToggleShowJamat: (Boolean) -> Unit,
  onEditPrayerJamat: (PrayerType) -> Unit,
  onResetAllDefaults: () -> Unit,
  onDismiss: () -> Unit,
  onEditJumuahJamat: () -> Unit = {},
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val tz = remember(settings.location.timeZoneId) { TimeZone.getTimeZone(settings.location.timeZoneId) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 26.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Filled.Mosque,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Local Mosque Jamat",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Tap any prayer or Jumu'ah to customize your mosque timing",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = settings.showJamatTimings,
          onCheckedChange = onToggleShowJamat,
          modifier = Modifier.testTag("sheet_show_jamat_switch"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          PrayerType.obligatoryPrayers.forEach { prayer ->
            val cfg = settings.jamatFor(prayer)
            val jamatTimeStr =
              if (schedule != null) {
                PrayerTimeCalculator.formatMinutes(
                  PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, cfg),
                  settings.use24HourFormat,
                )
              } else {
                "--:--"
              }
            val remainingLabel =
              if (schedule != null) {
                val epoch = PrayerTimeCalculator.jamatEpochMillis(schedule, prayer, cfg, tz)
                val diff = epoch - nowMillis
                if (diff > 0L) {
                  val mins = diff / 60_000L
                  if (mins >= 60L) "in ${mins / 60}h ${mins % 60}m" else "in ${mins}m"
                } else {
                  "Passed"
                }
              } else {
                ""
              }

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onEditPrayerJamat(prayer) }
                  .padding(horizontal = 16.dp, vertical = 14.dp)
                  .testTag("overview_jamat_${prayer.name.lowercase()}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = prayer.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    when {
                      cfg.useFixedTime -> "Fixed mosque time"
                      cfg.offsetMinutes == 0 -> "Exact at start time"
                      else -> "+${cfg.offsetMinutes} min after start"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = jamatTimeStr,
                  style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                if (remainingLabel.isNotEmpty()) {
                  Text(
                    text = remainingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
          }

          // Jumu'ah (Friday Congregation) Row
          val jumuahCfg = settings.jumuahJamatConfig
          val jumuahTimeStr =
            if (schedule != null) {
              PrayerTimeCalculator.formatMinutes(
                PrayerTimeCalculator.jamatMinutesFor(schedule, PrayerType.DHUHR, jumuahCfg),
                settings.use24HourFormat,
              )
            } else {
              PrayerTimeCalculator.formatMinutes(
                (jumuahCfg.fixedHour * 60 + jumuahCfg.fixedMinute).toDouble(),
                settings.use24HourFormat,
              )
            }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onEditJumuahJamat() }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("overview_jamat_jumuah"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Jumu'ah (Friday) · الجمعة",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  when {
                    jumuahCfg.useFixedTime -> "Fixed Friday Jamat time"
                    jumuahCfg.offsetMinutes == 0 -> "Exact at Dhuhr start"
                    else -> "+${jumuahCfg.offsetMinutes} min after Dhuhr start"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = jumuahTimeStr,
                style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Fridays",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        TextButton(onClick = onResetAllDefaults, modifier = Modifier.testTag("overview_reset_jamat")) {
          Text("Reset Defaults (+15m / Maghrib Exact)")
        }
        Button(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) {
          Text("Done")
        }
      }
    }
  }
}

@Composable
fun HijriAdjustmentDialog(
  settings: PrayerSettings,
  currentHijriDisplay: String,
  onSelectAuto: () -> Unit,
  onSelectManualOffset: (Int) -> Unit,
  onDismiss: () -> Unit,
  isAfterMaghrib: Boolean = false,
  isHijriFromWeb: Boolean = false,
  isRefreshingHijri: Boolean = false,
  onRefreshHijri: () -> Unit = {},
  pakistanAnchorNote: String? = null,
) {
  val authority = settings.effectiveHijriAuthority()
  val options: List<Pair<Int?, String>> =
    listOf(
      null to "Auto by Location (${authority.displayName})",
      -2 to "Manual: -2 days",
      -1 to "Manual: -1 day (29/30 sighting shift)",
      0 to "Manual: 0 days (Umm al-Qura)",
      1 to "Manual: +1 day (29/30 sighting shift)",
      2 to "Manual: +2 days",
    )
  val selected: Int? = if (settings.autoHijriByLocation) null else settings.hijriDayOffset
  val maghribNote =
    if (isAfterMaghrib) "After Maghrib · Next Islamic day active"
    else "Advances automatically at Maghrib"
  val sourceNote =
    when {
      pakistanAnchorNote != null && settings.autoHijriByLocation -> pakistanAnchorNote
      isHijriFromWeb -> "Synced online (${authority.displayName})"
      else -> "Offline Umm al-Qura fallback"
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Hijri Date & Sighting",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column {
        Text(
          text = "Current: $currentHijriDisplay\n$maghribNote\nSource: $sourceNote",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Adjust ±1 day if your local moon-sighting committee announces a 29 or 30 day month. Manual adjustments always stay active.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        options.forEach { (value, label) ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  if (value == null) onSelectAuto() else onSelectManualOffset(value)
                  onDismiss()
                }
                .padding(vertical = 8.dp)
                .testTag("hijri_adjust_option_${value ?: "auto"}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = selected == value,
              onClick = {
                if (value == null) onSelectAuto() else onSelectManualOffset(value)
                onDismiss()
              },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onRefreshHijri,
        enabled = !isRefreshingHijri,
        modifier = Modifier.testTag("hijri_sync_button"),
      ) {
        if (isRefreshingHijri) {
          CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(6.dp))
        }
        Text(if (isRefreshingHijri) "Syncing..." else "Sync Online")
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrayerEndReminderEditorSheet(
  prayerType: PrayerType,
  config: com.example.model.PrayerEndReminderConfig,
  endTimeText: String?,
  previewingSound: AdhanSound?,
  onConfigChanged: (com.example.model.PrayerEndReminderConfig) -> Unit,
  onPreviewSound: (AdhanSound) -> Unit,
  onStopPreview: () -> Unit,
  onSendTestNotification: () -> Unit,
  onResetDefault: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val minuteOptions = listOf(5, 10, 15, 20, 30, 45, 60)
  val boundaryLabel =
    prayerType.endBoundaryLabel(ishaHanafiEnd = prayerType == PrayerType.ISHA && config.ishaHanafiEnd)

  ModalBottomSheet(
    onDismissRequest = {
      onStopPreview()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = "${prayerType.displayName} End Reminder",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              if (endTimeText != null) {
                "Alert before $boundaryLabel ($endTimeText) so ${prayerType.displayName} is not missed"
              } else {
                "Alert before $boundaryLabel so ${prayerType.displayName} is not missed"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = config.enabled,
          onCheckedChange = { newEnabled -> onConfigChanged(config.copy(enabled = newEnabled)) },
          modifier = Modifier.testTag("sheet_prayer_end_enable_switch"),
        )
      }

      if (prayerType == PrayerType.ISHA) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
          onClick = { onConfigChanged(config.copy(ishaHanafiEnd = !config.ishaHanafiEnd)) },
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = "Hanafi Isha End (Islamic Midnight)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "End time calculated at midpoint between Maghrib and Fajr (preferred Hanafi limit)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = config.ishaHanafiEnd,
              onCheckedChange = { checked -> onConfigChanged(config.copy(ishaHanafiEnd = checked)) },
              modifier = Modifier.testTag("sheet_isha_hanafi_end_switch"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Minutes Before $boundaryLabel",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${config.minutesBefore} min before",
          style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        minuteOptions.forEach { mins ->
          FilterChip(
            selected = config.minutesBefore == mins,
            onClick = { onConfigChanged(config.copy(minutesBefore = mins)) },
            label = { Text("${mins}m") },
            modifier = Modifier.testTag("prayer_end_offset_chip_$mins"),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      androidx.compose.material3.Slider(
        value = config.minutesBefore.toFloat().coerceIn(5f, 60f),
        onValueChange = { value ->
          onConfigChanged(config.copy(minutesBefore = value.roundToInt().coerceIn(5, 60)))
        },
        valueRange = 5f..60f,
        steps = 10,
        modifier = Modifier.fillMaxWidth().testTag("prayer_end_offset_slider"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Alert Sound",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          AdhanSound.entries.forEachIndexed { idx, option ->
            val isSelected = config.sound == option
            val isPlaying = previewingSound == option
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onConfigChanged(config.copy(sound = option)) }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
                  .testTag("prayer_end_sound_option_${option.id}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = isSelected,
                onClick = { onConfigChanged(config.copy(sound = option)) },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = option.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = option.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (option != AdhanSound.SILENT) {
                IconButton(
                  onClick = { onPreviewSound(option) },
                  modifier = Modifier.testTag("prayer_end_preview_sound_${option.id}"),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Stop preview" else "Preview ${option.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            if (idx < AdhanSound.entries.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = onSendTestNotification,
            modifier = Modifier.testTag("test_prayer_end_notification_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test Alert")
          }
          if (onResetDefault != null) {
            TextButton(onClick = onResetDefault) {
              Text("Reset")
            }
          }
        }

        Button(
          onClick = {
            onStopPreview()
            onDismiss()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("done_prayer_end_sheet_button"),
        ) {
          Text("Done")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IshraqReminderEditorSheet(
  enabled: Boolean,
  sound: AdhanSound,
  ishraqTimeText: String?,
  cityName: String,
  previewingSound: AdhanSound?,
  onChanged: (enabled: Boolean, sound: AdhanSound) -> Unit,
  onPreviewSound: (AdhanSound) -> Unit,
  onStopPreview: () -> Unit,
  onSendTestNotification: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = {
      onStopPreview()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Ishraq Time Reminder",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              if (ishraqTimeText != null) {
                "Dismissible notification at $ishraqTimeText (20 min after Sunrise)"
              } else {
                "Dismissible notification 20 min after Sunrise when prohibited time ends"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = enabled,
          onCheckedChange = { newEnabled -> onChanged(newEnabled, sound) },
          modifier = Modifier.testTag("sheet_ishraq_enable_switch"),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Ishraq Time Started · ${ishraqTimeText ?: "Sunrise + 20m"}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(
            text = "20 min after Sunrise in $cityName · Prohibited time ended, Ishraq & Qada prayers can now begin",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Alert Sound",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          AdhanSound.entries.forEachIndexed { idx, option ->
            val isSelected = sound == option
            val isPlaying = previewingSound == option
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onChanged(enabled, option) }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
                  .testTag("ishraq_sound_option_${option.id}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = isSelected,
                onClick = { onChanged(enabled, option) },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = option.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = option.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (option != AdhanSound.SILENT) {
                IconButton(
                  onClick = { onPreviewSound(option) },
                  modifier = Modifier.testTag("ishraq_preview_sound_${option.id}"),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Stop preview" else "Preview ${option.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            if (idx < AdhanSound.entries.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onSendTestNotification,
          modifier = Modifier.testTag("test_ishraq_notification_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Test Alert")
        }

        Button(
          onClick = {
            onStopPreview()
            onDismiss()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("done_ishraq_sheet_button"),
        ) {
          Text("Done")
        }
      }
    }
  }
}

@Composable
fun UpdateAvailableDialog(
  update: RemoteVersionConfig,
  installedVersion: String,
  installedBuild: Int,
  onOpenPlayStore: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = {
      if (!update.forceUpdate) onDismiss()
    },
    icon = {
      Icon(
        imageVector = Icons.Outlined.SystemUpdate,
        contentDescription = "Update available",
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "Update Available",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "New: v${update.version} (build ${update.build}) · Installed: v$installedVersion ($installedBuild)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
        if (update.whatsNew.isNotEmpty()) {
          Text(
            text = "What's New",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            update.whatsNew.forEach { note ->
              Row(verticalAlignment = Alignment.Top) {
                Text(
                  text = "• ",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          Text(
            text = "A newer version of Prayer Times is available on Google Play.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    dismissButton =
      if (!update.forceUpdate) {
        {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("update_later_button"),
          ) {
            Text("Later")
          }
        }
      } else {
        null
      },
    confirmButton = {
      Button(
        onClick = onOpenPlayStore,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("update_open_playstore_button"),
      ) {
        Text("Open Play Store")
      }
    },
  )
}
