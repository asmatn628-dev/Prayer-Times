package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerType
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.TabularHeroCountdownStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.PrayerUiState

@Composable
fun TodayScreen(
  uiState: PrayerUiState,
  onOpenLocationPicker: () -> Unit,
  onRefreshGps: () -> Unit,
  onTogglePersistentPanel: (Boolean) -> Unit,
  onEditPrayerAlert: (PrayerType) -> Unit,
  onTogglePrayerAlert: (PrayerType) -> Unit,
  modifier: Modifier = Modifier,
) {
  val schedule = uiState.todaySchedule
  val next = uiState.nextPrayer
  val settings = uiState.settings
  val sanctuaryColors = LocalSanctuaryColors.current

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Location & Offline Status Bar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            onClick = onOpenLocationPicker,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f, fill = false).testTag("location_picker_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Select location",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = settings.location.displayLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (!settings.location.isGps) {
                    Icon(
                      imageVector = Icons.Outlined.CloudOff,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(11.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                  }
                  Text(
                    text = if (settings.location.isGps) "GPS" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            IconButton(
              onClick = onRefreshGps,
              enabled = !uiState.isFetchingGps,
              modifier = Modifier.size(48.dp).testTag("refresh_gps_button"),
            ) {
              if (uiState.isFetchingGps) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = "Refresh GPS location",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Hero Next Prayer Card with Generated Minimalist Horizon Art
      item {
        Surface(
          shape = RoundedCornerShape(26.dp),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth().testTag("next_prayer_hero_card"),
        ) {
          Box(modifier = Modifier.fillMaxWidth().height(206.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_prayer_sky_header_1795572860120),
              contentDescription = "Serene prayer horizon",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(sanctuaryColors.heroScrimStart, sanctuaryColors.heroScrimEnd)
                    )
                  )
            )
            Column(
              modifier = Modifier.fillMaxSize().padding(22.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = uiState.todayHijriDisplay.ifBlank { schedule?.hijriDateText ?: "" },
                    style = MaterialTheme.typography.labelLarge,
                    color = sanctuaryColors.goldAccent,
                    modifier = Modifier.testTag("dashboard_hijri_date"),
                  )
                  if (uiState.todayHijriArabicMonth.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = "· ${uiState.todayHijriArabicMonth}",
                      style = MaterialTheme.typography.labelMedium,
                      color = sanctuaryColors.goldAccent.copy(alpha = 0.85f),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = uiState.gregorianDateText,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.85f),
                  modifier = Modifier.testTag("dashboard_gregorian_date"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text(
                    text =
                      if (next?.isTomorrow == true) {
                        "NEXT · TOMORROW"
                      } else {
                        "UPCOMING SALAH"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = next?.prayerType?.displayName ?: "Fajr",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                  )
                  Text(
                    text = "at ${next?.formattedTime ?: "--:--"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = sanctuaryColors.goldAccent,
                  )
                }

                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "REMAINING",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                  )
                  Text(
                    text = uiState.countdownText,
                    style = TabularHeroCountdownStyle,
                    color = Color.White,
                  )
                }
              }
            }
          }
        }
      }

      // Optional All-Time 5-Prayer Notification Panel Quick Toggle
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(40.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Quick-View 5-Prayer Panel",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Keep all 5 timings pinned in your notification shade",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
              checked = settings.persistentPanelEnabled,
              onCheckedChange = onTogglePersistentPanel,
              modifier = Modifier.testTag("today_persistent_panel_switch"),
            )
          }
        }
      }

      // Daily Prayer Schedule Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Today's Schedule",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = settings.calculationMethod.shortName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 6 Daily Prayer Rows (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha)
      if (schedule != null) {
        items(PrayerType.entries, key = { it.name }) { prayer ->
          val isNext = next != null && !next.isTomorrow && next.prayerType == prayer
          val alertConfig = settings.alertFor(prayer)
          val timeText =
            PrayerTimeCalculator.formatMinutes(
              schedule.minutesFor(prayer),
              settings.use24HourFormat,
            )

          PrayerRowCard(
            prayer = prayer,
            timeText = timeText,
            isNext = isNext,
            alertEnabled = alertConfig.enabled,
            soundName = alertConfig.sound.displayName,
            onRowClick = {
              if (prayer.isObligatory) {
                onEditPrayerAlert(prayer)
              }
            },
            onBellClick = {
              if (prayer.isObligatory) {
                onTogglePrayerAlert(prayer)
              }
            },
          )
        }
      }

      item {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }
}

@Composable
private fun PrayerRowCard(
  prayer: PrayerType,
  timeText: String,
  isNext: Boolean,
  alertEnabled: Boolean,
  soundName: String,
  onRowClick: () -> Unit,
  onBellClick: () -> Unit,
) {
  val containerColor =
    if (isNext) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.surface
    }
  val borderColor =
    if (isNext) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.outlineVariant
    }
  val titleColor =
    if (isNext) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      MaterialTheme.colorScheme.onSurface
    }
  val subColor =
    if (isNext) {
      MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    border = BorderStroke(if (isNext) 1.5.dp else 1.dp, borderColor),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(enabled = prayer.isObligatory, onClick = onRowClick)
        .testTag("prayer_row_${prayer.name.lowercase()}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = prayerIcon(prayer),
        contentDescription = null,
        tint = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = prayer.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
            color = titleColor,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = prayer.arabicName,
            style = MaterialTheme.typography.bodySmall,
            color = subColor,
          )
        }
        if (prayer.isObligatory) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.MusicNote,
              contentDescription = null,
              tint = subColor,
              modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (alertEnabled) soundName else "Alert muted",
              style = MaterialTheme.typography.bodySmall,
              color = subColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          Text(
            text = "Shuruq · Dawn ends",
            style = MaterialTheme.typography.bodySmall,
            color = subColor,
          )
        }
      }

      Text(
        text = timeText,
        style = TabularTimeStyle,
        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
        color = titleColor,
      )

      if (prayer.isObligatory) {
        Spacer(modifier = Modifier.width(6.dp))
        IconButton(
          onClick = onBellClick,
          modifier = Modifier.size(48.dp).testTag("prayer_bell_${prayer.name.lowercase()}"),
        ) {
          Icon(
            imageVector =
              when {
                !alertEnabled -> Icons.Filled.NotificationsOff
                isNext -> Icons.Filled.Notifications
                else -> Icons.Outlined.Notifications
              },
            contentDescription = "Toggle ${prayer.displayName} alert",
            tint =
              if (alertEnabled) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
          )
        }
      } else {
        Spacer(modifier = Modifier.width(12.dp))
      }
    }
  }
}

private fun prayerIcon(prayer: PrayerType): ImageVector =
  when (prayer) {
    PrayerType.FAJR -> Icons.Outlined.WbTwilight
    PrayerType.SUNRISE -> Icons.Outlined.WbSunny
    PrayerType.DHUHR -> Icons.Outlined.WbSunny
    PrayerType.ASR -> Icons.Outlined.WbSunny
    PrayerType.MAGHRIB -> Icons.Outlined.WbTwilight
    PrayerType.ISHA -> Icons.Outlined.NightsStay
  }
