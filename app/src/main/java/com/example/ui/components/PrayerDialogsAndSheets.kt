package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.LocationOn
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.OfflineCitiesDirectory
import com.example.model.AdhanSound
import com.example.model.OfflineCity
import com.example.model.PrayerAlertConfig
import com.example.model.PrayerType
import com.example.model.SavedLocation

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
