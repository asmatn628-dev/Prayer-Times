package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.PrayerTimeCalculator
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.HadithLanguage
import com.example.model.HighLatitudeMethod
import com.example.model.PrayerType
import com.example.model.ThemeMode
import com.example.ui.theme.formatHadithLanguageLabel
import com.example.ui.viewmodel.PrayerUiState
import com.example.widget.PrayerCompactWidgetProvider
import com.example.widget.PrayerWidgetProvider

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  uiState: PrayerUiState,
  onOpenLocationPicker: () -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  onUse24HourChange: (Boolean) -> Unit,
  onAutoSelectMethodChange: (Boolean) -> Unit,
  onCalculationMethodChange: (CalculationMethod) -> Unit,
  onAsrMethodChange: (AsrJuristicMethod) -> Unit,
  onHighLatMethodChange: (HighLatitudeMethod) -> Unit,
  onAutoHijriChange: (Boolean) -> Unit,
  onHijriDayOffsetChange: (Int) -> Unit,
  onHadithLanguageChange: (HadithLanguage) -> Unit,
  onPersistentPanelChange: (Boolean) -> Unit,
  onShowJamatChange: (Boolean) -> Unit,
  onEditPrayerJamat: (PrayerType) -> Unit,
  onEditPrayerAlert: (PrayerType) -> Unit,
  onTogglePrayerEndReminder: (PrayerType) -> Unit = {},
  onEditPrayerEndReminder: (PrayerType) -> Unit = {},
  onResetEndRemindersDefaults: () -> Unit = {},
  onToggleIshraqReminder: (Boolean) -> Unit = {},
  onEditIshraqReminder: () -> Unit = {},
  onEditJumuahJamat: () -> Unit = {},
  onRequestExactAlarmPermission: () -> Unit = {},
  onCheckForUpdates: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val settings = uiState.settings

  var showCalcMethodDialog by remember { mutableStateOf(false) }
  var showAsrDialog by remember { mutableStateOf(false) }
  var showHighLatDialog by remember { mutableStateOf(false) }
  var showHijriDialog by remember { mutableStateOf(false) }
  var showHadithLangDialog by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Customize calculation precision, appearance, and Adhan alerts",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Appearance & Time Format
      item {
        SectionLabel("Appearance & Format")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.DarkMode,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Theme",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ThemeMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.themeMode == mode,
                  onClick = { onThemeModeChange(mode) },
                  label = { Text(mode.displayName) },
                  modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                )
              }
            }

            HorizontalDivider(
              modifier = Modifier.padding(vertical = 12.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "24-Hour Time",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Display timings in 24h format (e.g. 17:42)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.use24HourFormat,
                onCheckedChange = onUse24HourChange,
                modifier = Modifier.testTag("settings_24h_switch"),
              )
            }
          }
        }
      }

      // Location & Calculation Rules
      item {
        SectionLabel("Calculation & Offline Location")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            SettingsNavRow(
              icon = Icons.Outlined.LocationOn,
              title = "Location",
              subtitle = "${settings.location.displayLabel} (${if (settings.location.isGps) "GPS" else "Saved Offline"})",
              onClick = onOpenLocationPicker,
              testTag = "settings_location_row",
            )
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Auto-Select by Location",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Automatically match method & madhab to your region",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.autoSelectMethodByLocation,
                onCheckedChange = onAutoSelectMethodChange,
                modifier = Modifier.testTag("settings_auto_method_switch"),
              )
            }
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingsNavRow(
              icon = Icons.Outlined.Tune,
              title = "Calculation Method",
              subtitle = settings.calculationMethod.displayName,
              onClick = { showCalcMethodDialog = true },
              testTag = "settings_calc_method_row",
            )
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingsNavRow(
              icon = Icons.Outlined.Tune,
              title = "Asr Juristic Method",
              subtitle = settings.asrMethod.displayName,
              onClick = { showAsrDialog = true },
              testTag = "settings_asr_method_row",
            )
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingsNavRow(
              icon = Icons.Outlined.Tune,
              title = "High-Latitude Adjustment",
              subtitle = settings.highLatitudeMethod.displayName,
              onClick = { showHighLatDialog = true },
              testTag = "settings_high_lat_row",
            )
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            val hijriAdj = settings.effectiveHijriAdjustment()
            val hijriAuthority = settings.effectiveHijriAuthority()
            val offsetLabel =
              when {
                hijriAdj > 0 -> "+$hijriAdj day"
                hijriAdj < 0 -> "$hijriAdj day"
                else -> "Standard (0d)"
              }
            val syncLabel = if (uiState.isHijriFromWeb) "Online" else "Offline"
            SettingsNavRow(
              icon = Icons.Outlined.AccessTime,
              title = "Hijri Calendar",
              subtitle =
                if (settings.autoHijriByLocation) {
                  "Auto · ${hijriAuthority.displayName} ($offsetLabel) · $syncLabel · Changes at Maghrib"
                } else {
                  "Manual · $offsetLabel · $syncLabel · Changes at Maghrib"
                },
              onClick = { showHijriDialog = true },
              testTag = "settings_hijri_offset_row",
            )
            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingsNavRow(
              icon = Icons.Outlined.Tune,
              title = "Daily Hadith Language",
              subtitle = "${settings.hadithLanguage.displayName} (${settings.hadithLanguage.nativeLabel})",
              subtitleAnnotated = formatHadithLanguageLabel(settings.hadithLanguage),
              onClick = { showHadithLangDialog = true },
              testTag = "settings_hadith_language_row",
            )
          }
        }
      }

      // Local Mosque (Jamat) Timings
      item {
        SectionLabel("Local Mosque (Jamat) Timings")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Mosque,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Show Mosque Jamat Timings",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Display Jamat schedule & remaining time (no alerts sent)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.showJamatTimings,
                onCheckedChange = onShowJamatChange,
                modifier = Modifier.testTag("settings_show_jamat_switch"),
              )
            }

            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            PrayerType.obligatoryPrayers.forEachIndexed { idx, prayer ->
              val jamat = settings.jamatFor(prayer)
              val todayFormatted =
                uiState.todaySchedule?.let { schedule ->
                  PrayerTimeCalculator.formatMinutes(
                    PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, jamat),
                    settings.use24HourFormat,
                  )
                }
              val ruleText =
                when {
                  jamat.useFixedTime -> "Fixed mosque time"
                  jamat.offsetMinutes == 0 -> "Exact at start time"
                  else -> "+${jamat.offsetMinutes} min after start"
                }
              val subtitleText =
                if (todayFormatted != null) "$ruleText · $todayFormatted" else ruleText

              SettingsNavRow(
                icon = Icons.Outlined.Mosque,
                title = "${prayer.displayName} Jamat",
                subtitle = subtitleText,
                onClick = { onEditPrayerJamat(prayer) },
                testTag = "settings_jamat_${prayer.name.lowercase()}",
              )
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }

            // Jumu'ah (Friday) Jamat Timing Row
            val jumuah = settings.jumuahJamatConfig
            val jumuahFormatted =
              uiState.todaySchedule?.let { schedule ->
                PrayerTimeCalculator.formatMinutes(
                  PrayerTimeCalculator.jamatMinutesFor(schedule, PrayerType.DHUHR, jumuah),
                  settings.use24HourFormat,
                )
              }
            val jumuahRuleText =
              when {
                jumuah.useFixedTime -> "Fixed Friday time"
                jumuah.offsetMinutes == 0 -> "Exact at Dhuhr start"
                else -> "+${jumuah.offsetMinutes} min after Dhuhr start"
              }
            val jumuahSubtitle =
              if (jumuahFormatted != null) "$jumuahRuleText · $jumuahFormatted" else jumuahRuleText

            SettingsNavRow(
              icon = Icons.Outlined.Mosque,
              title = "Jumu'ah (Friday) Jamat · الجمعة",
              subtitle = jumuahSubtitle,
              onClick = onEditJumuahJamat,
              testTag = "settings_jamat_jumuah",
            )
          }
        }
      }

      // Notification Panel & Per-Prayer Customizable Adhan Alerts
      item {
        SectionLabel("Adhan Sound & Notification Panel")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "All-Time 5-Prayer Panel",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Persistent notification showing all 5 timings",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.persistentPanelEnabled,
                onCheckedChange = onPersistentPanelChange,
                modifier = Modifier.testTag("settings_persistent_panel_switch"),
              )
            }

            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !uiState.exactAlarmsAllowed) {
              SettingsNavRow(
                icon = Icons.Outlined.NotificationsActive,
                title = "Allow Exact Prayer Alarms",
                subtitle = "Required by Android so Adhan alerts fire at exact prayer time",
                onClick = onRequestExactAlarmPermission,
                testTag = "settings_exact_alarm_row",
              )
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
              )
            }

            PrayerType.obligatoryPrayers.forEachIndexed { idx, prayer ->
              val alert = settings.alertFor(prayer)
              val timingStr =
                if (!alert.enabled) {
                  "Disabled"
                } else if (alert.offsetMinutes == 0) {
                  "At prayer time · ${alert.sound.displayName}"
                } else {
                  "${alert.offsetMinutes}m before · ${alert.sound.displayName}"
                }
              SettingsNavRow(
                icon = Icons.Outlined.MusicNote,
                title = "${prayer.displayName} Adhan",
                subtitle = timingStr,
                onClick = { onEditPrayerAlert(prayer) },
                testTag = "settings_adhan_${prayer.name.lowercase()}",
              )
              if (idx < PrayerType.obligatoryPrayers.lastIndex) {
                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 16.dp),
                  color = MaterialTheme.colorScheme.outlineVariant,
                )
              }
            }
          }
        }
      }

      // Prayer End Reminders Table & Ishraq Notification
      item {
        SectionLabel("Prayer End & Ishraq Reminders")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("settings_end_reminders_card"),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            // Table Header
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                  .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Prayer",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "Before End",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(88.dp),
              )
              Text(
                text = "Alert",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(56.dp),
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PrayerType.obligatoryPrayers.forEachIndexed { idx, prayer ->
              val endCfg = settings.endReminderFor(prayer)
              val ishaHanafiEnd = prayer == PrayerType.ISHA && endCfg.ishaHanafiEnd
              val endTimeStr =
                uiState.todaySchedule?.let { sched ->
                  if (prayer == PrayerType.ISHA) {
                    val tz = java.util.TimeZone.getTimeZone(settings.location.timeZoneId)
                    val yesterdayEnd =
                      uiState.yesterdaySchedule?.let { yesterday ->
                        PrayerTimeCalculator.prayerEndEpochMillis(
                          schedule = yesterday,
                          prayer = PrayerType.ISHA,
                          tz = tz,
                          nextDaySchedule = sched,
                          ishaHanafiEnd = ishaHanafiEnd,
                        )
                      }
                    val endEpoch =
                      if (yesterdayEnd != null && yesterdayEnd > uiState.nowEpochMillis) {
                        yesterdayEnd
                      } else {
                        PrayerTimeCalculator.prayerEndEpochMillis(
                          schedule = sched,
                          prayer = PrayerType.ISHA,
                          tz = tz,
                          nextDaySchedule = uiState.tomorrowSchedule,
                          ishaHanafiEnd = ishaHanafiEnd,
                        )
                      }
                    endEpoch?.let { epoch ->
                      PrayerTimeCalculator.formatEpochTime(epoch, tz, settings.use24HourFormat)
                    }
                  } else {
                    PrayerTimeCalculator.endMinutesFor(
                      schedule = sched,
                      prayer = prayer,
                      nextDaySchedule = uiState.tomorrowSchedule,
                      ishaHanafiEnd = false,
                    )?.let { mins ->
                      PrayerTimeCalculator.formatMinutes(mins, settings.use24HourFormat)
                    }
                  }
                }
              val boundarySubtitle =
                buildString {
                  append("Ends at ${prayer.endBoundaryLabel(ishaHanafiEnd = ishaHanafiEnd)}")
                  if (endTimeStr != null) {
                    append(" · $endTimeStr")
                  }
                  append(" · ${endCfg.sound.displayName}")
                }

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { onEditPrayerEndReminder(prayer) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("end_reminder_row_${prayer.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  Text(
                    text = prayer.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = boundarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Box(
                  modifier = Modifier.width(88.dp),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  Surface(
                    onClick = { onEditPrayerEndReminder(prayer) },
                    shape = RoundedCornerShape(12.dp),
                    color =
                      if (endCfg.enabled) {
                        MaterialTheme.colorScheme.primaryContainer
                      } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                      },
                    modifier =
                      Modifier.heightIn(min = 48.dp)
                        .testTag("end_reminder_time_${prayer.name.lowercase()}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = "${endCfg.minutesBefore}m",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (endCfg.enabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                          } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                          },
                      )
                      Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Adjust ${prayer.displayName} end reminder minutes",
                        tint =
                          if (endCfg.enabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                          } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                          },
                        modifier = Modifier.size(14.dp),
                      )
                    }
                  }
                }

                Box(
                  modifier = Modifier.width(56.dp),
                  contentAlignment = Alignment.CenterEnd,
                ) {
                  Switch(
                    checked = endCfg.enabled,
                    onCheckedChange = { onTogglePrayerEndReminder(prayer) },
                    modifier = Modifier.testTag("end_reminder_switch_${prayer.name.lowercase()}"),
                  )
                }
              }

              if (idx < PrayerType.obligatoryPrayers.lastIndex) {
                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 16.dp),
                  color = MaterialTheme.colorScheme.outlineVariant,
                )
              }
            }

            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              TextButton(
                onClick = onResetEndRemindersDefaults,
                modifier = Modifier.testTag("reset_end_reminders_button"),
              ) {
                Text("Reset Defaults (Fajr 15m · Maghrib 30m · Others Off)")
              }
            }

            HorizontalDivider(
              modifier = Modifier.padding(horizontal = 16.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            val ishraqTimeStr =
              uiState.todaySchedule?.let { sched ->
                PrayerTimeCalculator.formatMinutes(
                  sched.sunriseMinutes + 20.0,
                  settings.use24HourFormat,
                )
              }
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable(onClick = onEditIshraqReminder)
                  .padding(horizontal = 16.dp, vertical = 14.dp)
                  .testTag("settings_ishraq_reminder_row"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = "Ishraq Time (20m after Sunrise)",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (ishraqTimeStr != null) {
                      "Dismissible alert at $ishraqTimeStr · ${settings.ishraqReminderSound.displayName}"
                    } else {
                      "Dismissible alert · ${settings.ishraqReminderSound.displayName}"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.ishraqReminderEnabled,
                onCheckedChange = onToggleIshraqReminder,
                modifier = Modifier.testTag("settings_ishraq_reminder_switch"),
              )
            }
          }
        }
      }

      // Home Screen Widget card (4x2 Full & 4x1 Compact)
      item {
        SectionLabel("Home Screen Widgets")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("settings_widget_banner"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Box(
                  modifier =
                    Modifier.size(40.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Widgets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text(
                    text = "Prayer Times Widgets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Current label · Next & Jamat countdown · Refresh icon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Live Sync",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
              }
            }

            // Two Widget Style Preview Cards (4x2 Full & 4x1 Compact)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f),
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "4×2 Full Card",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    ) {
                      Text(
                        text = "4×2",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = "City, Hijri date, Current & Next prayer, Jamat remaining time, and all 5 timings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f),
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "4×1 Compact",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    ) {
                      Text(
                        text = "4×1",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = "Sleek 1-row strip with Next & Jamat remaining time, all 5 prayers, and Refresh button.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            // Action Buttons: Add 4x2 and Add 4x1
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  val appWidgetManager = AppWidgetManager.getInstance(context)
                  val provider = ComponentName(context, PrayerWidgetProvider::class.java)
                  if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                      appWidgetManager.isRequestPinAppWidgetSupported
                  ) {
                    appWidgetManager.requestPinAppWidget(provider, null, null)
                  } else {
                    Toast.makeText(
                        context,
                        "Long-press your home screen and select Widgets -> Prayer Times (4×2).",
                        Toast.LENGTH_LONG,
                      )
                      .show()
                  }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("pin_widget_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Widgets,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add 4x2", fontWeight = FontWeight.SemiBold)
              }

              OutlinedButton(
                onClick = {
                  val appWidgetManager = AppWidgetManager.getInstance(context)
                  val provider = ComponentName(context, PrayerCompactWidgetProvider::class.java)
                  if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                      appWidgetManager.isRequestPinAppWidgetSupported
                  ) {
                    appWidgetManager.requestPinAppWidget(provider, null, null)
                  } else {
                    Toast.makeText(
                        context,
                        "Long-press your home screen and select Widgets -> Prayer Times (4×1 Compact).",
                        Toast.LENGTH_LONG,
                      )
                      .show()
                  }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("pin_compact_widget_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Widgets,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add 4x1", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }

      // App version & remote update check
      item {
        SectionLabel("App & Updates")
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val updateSubtitle =
            when {
              uiState.isCheckingUpdate -> "Checking for updates..."
              uiState.availableUpdate != null ->
                "Update available: v${uiState.availableUpdate.version} (build ${uiState.availableUpdate.build})"
              else -> "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · Tap to check"
            }
          SettingsNavRow(
            icon = Icons.Outlined.SystemUpdate,
            title = "Check for Updates",
            subtitle = updateSubtitle,
            onClick = onCheckForUpdates,
            testTag = "settings_check_updates_row",
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  if (showCalcMethodDialog) {
    OptionPickerDialog(
      title = "Calculation Method",
      options = CalculationMethod.entries.map { it to it.displayName },
      selected = settings.calculationMethod,
      onSelect = {
        onCalculationMethodChange(it)
        showCalcMethodDialog = false
      },
      onDismiss = { showCalcMethodDialog = false },
    )
  }

  if (showAsrDialog) {
    OptionPickerDialog(
      title = "Asr Juristic Method",
      options = AsrJuristicMethod.entries.map { it to it.displayName },
      selected = settings.asrMethod,
      onSelect = {
        onAsrMethodChange(it)
        showAsrDialog = false
      },
      onDismiss = { showAsrDialog = false },
    )
  }

  if (showHighLatDialog) {
    OptionPickerDialog(
      title = "High-Latitude Adjustment",
      options = HighLatitudeMethod.entries.map { it to it.displayName },
      selected = settings.highLatitudeMethod,
      onSelect = {
        onHighLatMethodChange(it)
        showHighLatDialog = false
      },
      onDismiss = { showHighLatDialog = false },
    )
  }

  if (showHijriDialog) {
    val hijriOptions =
      listOf(
        null to "Auto by Location (${settings.effectiveHijriAuthority().displayName})",
        -2 to "Manual: -2 days",
        -1 to "Manual: -1 day (South Asia / Sighting)",
        0 to "Manual: 0 days (Umm al-Qura)",
        1 to "Manual: +1 day",
        2 to "Manual: +2 days",
      )
    val selectedOption: Int? = if (settings.autoHijriByLocation) null else settings.hijriDayOffset
    OptionPickerDialog(
      title = "Hijri Date Calculation",
      options = hijriOptions,
      selected = selectedOption,
      onSelect = { choice ->
        if (choice == null) {
          onAutoHijriChange(true)
        } else {
          onHijriDayOffsetChange(choice)
        }
        showHijriDialog = false
      },
      onDismiss = { showHijriDialog = false },
    )
  }

  if (showHadithLangDialog) {
    OptionPickerAnnotatedDialog(
      title = "Daily Hadith Language",
      options = HadithLanguage.entries.map { it to formatHadithLanguageLabel(it) },
      selected = settings.hadithLanguage,
      onSelect = { lang ->
        onHadithLanguageChange(lang)
        showHadithLangDialog = false
      },
      onDismiss = { showHadithLangDialog = false },
    )
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
private fun SettingsNavRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
  subtitleAnnotated: AnnotatedString? = null,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (subtitleAnnotated != null) {
        Text(
          text = subtitleAnnotated,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun <T> OptionPickerDialog(
  title: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  OptionPickerAnnotatedDialog(
    title = title,
    options = options.map { (value, label) -> value to AnnotatedString(label) },
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
private fun <T> OptionPickerAnnotatedDialog(
  title: String,
  options: List<Pair<T, AnnotatedString>>,
  selected: T,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column {
        options.forEach { (value, label) ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onSelect(value) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = value == selected, onClick = { onSelect(value) })
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
