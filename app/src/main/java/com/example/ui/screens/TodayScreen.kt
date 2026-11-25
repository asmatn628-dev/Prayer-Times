package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.PrayerTimeCalculator
import com.example.model.AsrJuristicMethod
import com.example.model.JamatConfig
import com.example.model.PrayerType
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.TabularHeroCountdownStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.formatArabicUrduMonthAnnotated
import com.example.ui.viewmodel.PrayerUiState
import java.util.TimeZone

@Composable
fun TodayScreen(
  uiState: PrayerUiState,
  onOpenLocationPicker: () -> Unit,
  onRefreshGps: () -> Unit,
  onTogglePersistentPanel: (Boolean) -> Unit,
  onOpenMosqueJamatOverview: () -> Unit,
  onOpenHijriAdjust: () -> Unit,
  onOpenShareCard: () -> Unit,
  onEditPrayerJamat: (PrayerType) -> Unit,
  onEditPrayerAlert: (PrayerType) -> Unit,
  onTogglePrayerAlert: (PrayerType) -> Unit,
  modifier: Modifier = Modifier,
) {
  val schedule = uiState.todaySchedule
  val next = uiState.nextPrayer
  val activeJamat = uiState.activeOrNextJamat
  val settings = uiState.settings
  val sanctuaryColors = LocalSanctuaryColors.current
  val tz = remember(settings.location.timeZoneId) { TimeZone.getTimeZone(settings.location.timeZoneId) }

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
              onClick = onOpenShareCard,
              modifier = Modifier.size(48.dp).testTag("today_share_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = "Share prayer times card",
                tint = MaterialTheme.colorScheme.primary,
              )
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

      // Hero Next Prayer Card with Minimalist Horizon Art, Jamat Window Callout, and Solar Progress
      item {
        Surface(
          shape = RoundedCornerShape(26.dp),
          tonalElevation = 3.dp,
          modifier = Modifier.fillMaxWidth().testTag("next_prayer_hero_card"),
        ) {
          Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Image(
              painter = painterResource(id = R.drawable.img_prayer_sky_header_1795572860120),
              contentDescription = "Serene prayer horizon",
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize(),
            )
            Box(
              modifier =
                Modifier.matchParentSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(sanctuaryColors.heroScrimStart, sanctuaryColors.heroScrimEnd)
                    )
                  )
            )
            Column(
              modifier = Modifier.fillMaxWidth().padding(22.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              // Hijri, Arabic/Urdu, Gregorian & Bikrami (Desi) Header
              Column(
                modifier =
                  Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenHijriAdjust)
                    .padding(vertical = 2.dp),
              ) {
                Text(
                  text = uiState.todayHijriDisplay.ifBlank { schedule?.hijriDateText ?: "" },
                  style = MaterialTheme.typography.labelLarge,
                  color = sanctuaryColors.goldAccent,
                  modifier = Modifier.testTag("dashboard_hijri_date"),
                )
                if (uiState.todayHijriArabicMonth.isNotBlank()) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = formatArabicUrduMonthAnnotated(uiState.todayHijriArabicMonth),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, lineHeight = 26.sp),
                    color = sanctuaryColors.goldAccent.copy(alpha = 0.92f),
                    modifier = Modifier.testTag("dashboard_hijri_arabic_urdu"),
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = uiState.gregorianDateText,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.85f),
                  modifier = Modifier.testTag("dashboard_gregorian_date"),
                )
                if (uiState.todayBikramiDisplay.isNotBlank()) {
                  Spacer(modifier = Modifier.height(2.dp))
                  val bikramiAnnotated =
                    buildAnnotatedString {
                      append("Desi: ${uiState.todayBikramiDisplay}")
                      if (uiState.todayBikramiUrduMonth.isNotBlank()) {
                        append(" · ")
                        withStyle(SpanStyle(fontFamily = UrduFontFamily, fontSize = 13.sp)) {
                          append(uiState.todayBikramiUrduMonth)
                        }
                      }
                    }
                  Text(
                    text = bikramiAnnotated,
                    style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.testTag("dashboard_bikrami_date"),
                  )
                }
              }

              // Active Jamat Window Highlight Banner (when prayer start has begun and Jamat is upcoming)
              if (settings.showJamatTimings && activeJamat != null && activeJamat.isInActiveJamatWindow) {
                Surface(
                  onClick = { onEditPrayerJamat(activeJamat.prayerType) },
                  shape = RoundedCornerShape(14.dp),
                  color = sanctuaryColors.goldAccent.copy(alpha = 0.22f),
                  border = BorderStroke(1.dp, sanctuaryColors.goldAccent.copy(alpha = 0.72f)),
                  modifier = Modifier.fillMaxWidth().testTag("hero_active_jamat_banner"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                      Icon(
                        imageVector = Icons.Filled.Mosque,
                        contentDescription = null,
                        tint = sanctuaryColors.goldAccent,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "${activeJamat.prayerType.displayName} Jamat in ${uiState.jamatCountdownText}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = activeJamat.formattedTime,
                      style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                      color = sanctuaryColors.goldAccent,
                    )
                  }
                }
              }

              // Upcoming Salah & Remaining Countdown
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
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
                    text = "Begins at ${next?.formattedTime ?: "--:--"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = sanctuaryColors.goldAccent,
                  )
                  if (
                    settings.showJamatTimings &&
                      activeJamat != null &&
                      !activeJamat.isInActiveJamatWindow &&
                      activeJamat.prayerType == next?.prayerType
                  ) {
                    val jamatRemaining =
                      formatCompactRemaining(activeJamat.jamatEpochMillis - uiState.nowEpochMillis)
                    Text(
                      text = "Jamat ${activeJamat.formattedTime} · in $jamatRemaining",
                      style = MaterialTheme.typography.labelMedium,
                      color = Color.White.copy(alpha = 0.85f),
                      modifier = Modifier.testTag("hero_next_jamat_subtitle"),
                    )
                  }
                }

                Spacer(modifier = Modifier.width(12.dp))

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

              // Solar Prayer Interval Progress Track
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(4.dp)
                      .clip(RoundedCornerShape(50))
                      .background(Color.White.copy(alpha = 0.22f))
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxHeight()
                        .fillMaxWidth(uiState.prayerWindowProgress.coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(50))
                        .background(sanctuaryColors.goldAccent)
                  )
                }
              }
            }
          }
        }
      }

      // Paired Quick Controls: Local Mosque Jamat & 5-Prayer Quick-View Panel
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Local Mosque Jamat Quick Button
          Surface(
            onClick = onOpenMosqueJamatOverview,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f).testTag("today_mosque_jamat_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Mosque,
                  contentDescription = "Local Mosque Jamat timings",
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Mosque Jamat",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val jamatSummary =
                  if (settings.showJamatTimings && activeJamat != null) {
                    val rem =
                      if (activeJamat.isInActiveJamatWindow) {
                        uiState.jamatCountdownText
                      } else {
                        formatCompactRemaining(activeJamat.jamatEpochMillis - uiState.nowEpochMillis)
                      }
                    "${activeJamat.prayerType.displayName} · $rem"
                  } else {
                    "Hidden · Tap to set"
                  }
                Text(
                  text = jamatSummary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          // Quick-View 5-Prayer Panel Switch
          Surface(
            onClick = { onTogglePersistentPanel(!settings.persistentPanelEnabled) },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.NotificationsActive,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Quick Panel",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (settings.persistentPanelEnabled) "Pinned" else "Shade off",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
              Switch(
                checked = settings.persistentPanelEnabled,
                onCheckedChange = onTogglePersistentPanel,
                modifier = Modifier.testTag("today_persistent_panel_switch"),
              )
            }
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
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text =
                "${settings.calculationMethod.shortName} · ${if (settings.asrMethod == AsrJuristicMethod.HANAFI) "Hanafi" else "Standard"}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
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
          val startEpoch = PrayerTimeCalculator.prayerEpochMillis(schedule, prayer, tz)

          val jamatConfig = settings.jamatFor(prayer)
          val jamatEpoch = PrayerTimeCalculator.jamatEpochMillis(schedule, prayer, jamatConfig, tz)
          val jamatTimeText =
            PrayerTimeCalculator.formatMinutes(
              PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, jamatConfig),
              settings.use24HourFormat,
            )

          val isInJamatWindow =
            prayer.isObligatory &&
              settings.showJamatTimings &&
              uiState.nowEpochMillis in startEpoch until jamatEpoch
          val isPassed =
            if (prayer.isObligatory && settings.showJamatTimings) {
              uiState.nowEpochMillis >= jamatEpoch
            } else {
              uiState.nowEpochMillis >= startEpoch
            }

          val jamatRemainingLabel =
            if (prayer.isObligatory && settings.showJamatTimings) {
              val diff = jamatEpoch - uiState.nowEpochMillis
              when {
                isInJamatWindow -> "In ${PrayerTimeCalculator.formatCountdown(diff)}"
                diff > 0L -> "in ${formatCompactRemaining(diff)}"
                else -> "Completed"
              }
            } else {
              ""
            }

          PrayerRowCard(
            prayer = prayer,
            timeText = timeText,
            isNext = isNext,
            isInJamatWindow = isInJamatWindow,
            isPassed = isPassed,
            alertEnabled = alertConfig.enabled,
            soundName = alertConfig.sound.displayName,
            showJamatRow = prayer.isObligatory && settings.showJamatTimings,
            jamatTimeText = jamatTimeText,
            jamatConfig = jamatConfig,
            jamatRemainingLabel = jamatRemainingLabel,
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
            onJamatClick = {
              if (prayer.isObligatory) {
                onEditPrayerJamat(prayer)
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
  isInJamatWindow: Boolean,
  isPassed: Boolean,
  alertEnabled: Boolean,
  soundName: String,
  showJamatRow: Boolean,
  jamatTimeText: String,
  jamatConfig: JamatConfig,
  jamatRemainingLabel: String,
  onRowClick: () -> Unit,
  onBellClick: () -> Unit,
  onJamatClick: () -> Unit,
) {
  val sanctuaryColors = LocalSanctuaryColors.current
  val containerColor by
    animateColorAsState(
      targetValue =
        when {
          isInJamatWindow -> MaterialTheme.colorScheme.tertiaryContainer
          isNext -> MaterialTheme.colorScheme.primaryContainer
          else -> MaterialTheme.colorScheme.surface
        },
      label = "prayer_row_container",
    )
  val borderColor =
    when {
      isInJamatWindow -> sanctuaryColors.goldAccent
      isNext -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outlineVariant
    }
  val titleColor =
    when {
      isInJamatWindow -> MaterialTheme.colorScheme.onTertiaryContainer
      isNext -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onSurface
    }
  val subColor =
    when {
      isInJamatWindow -> MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
      isNext -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val contentAlpha = if (isPassed && !isNext && !isInJamatWindow) 0.65f else 1f

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    border = BorderStroke(if (isNext || isInJamatWindow) 1.5.dp else 1.dp, borderColor),
    modifier =
      Modifier.fillMaxWidth()
        .alpha(contentAlpha)
        .clip(RoundedCornerShape(20.dp))
        .clickable(enabled = prayer.isObligatory, onClick = onRowClick)
        .testTag("prayer_row_${prayer.name.lowercase()}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = if (showJamatRow) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(38.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (isNext || isInJamatWindow) {
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                  MaterialTheme.colorScheme.surfaceVariant
                }
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = prayerIcon(prayer),
            contentDescription = null,
            tint =
              if (isNext || isInJamatWindow) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = prayer.displayName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = if (isNext || isInJamatWindow) FontWeight.Bold else FontWeight.SemiBold,
              color = titleColor,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = prayer.arabicName,
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = ArabicFontFamily, fontSize = 14.sp),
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
          fontWeight = if (isNext || isInJamatWindow) FontWeight.Bold else FontWeight.Medium,
          color = titleColor,
        )

        if (prayer.isObligatory) {
          Spacer(modifier = Modifier.width(4.dp))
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

      if (showJamatRow) {
        HorizontalDivider(
          modifier = Modifier.padding(horizontal = 14.dp),
          color = borderColor.copy(alpha = 0.45f),
        )
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable(onClick = onJamatClick)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("prayer_jamat_${prayer.name.lowercase()}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Mosque,
              contentDescription = null,
              tint = if (isInJamatWindow) sanctuaryColors.goldAccent else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Jamat $jamatTimeText",
              style = TabularTimeStyle.copy(fontWeight = FontWeight.SemiBold),
              color = titleColor,
            )
            Spacer(modifier = Modifier.width(6.dp))
            val ruleTag =
              when {
                jamatConfig.useFixedTime -> "Fixed"
                jamatConfig.offsetMinutes == 0 -> "Exact"
                else -> "+${jamatConfig.offsetMinutes}m"
              }
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            ) {
              Text(
                text = ruleTag,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Schedule,
              contentDescription = null,
              tint =
                if (isInJamatWindow) MaterialTheme.colorScheme.primary
                else subColor,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = jamatRemainingLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (isInJamatWindow) FontWeight.Bold else FontWeight.Medium,
              color =
                if (isInJamatWindow) MaterialTheme.colorScheme.primary
                else subColor,
            )
          }
        }
      }
    }
  }
}

private fun formatCompactRemaining(millisRemaining: Long): String {
  if (millisRemaining <= 0L) return "now"
  val totalMinutes = millisRemaining / 60_000L
  return when {
    totalMinutes < 1L -> "< 1m"
    totalMinutes < 60L -> "${totalMinutes}m"
    else -> "${totalMinutes / 60}h ${totalMinutes % 60}m"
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
