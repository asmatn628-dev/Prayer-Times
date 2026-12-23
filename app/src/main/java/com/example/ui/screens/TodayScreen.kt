package com.example.ui.screens

import android.os.Build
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
import com.example.model.HadithLanguage
import com.example.model.JamatConfig
import com.example.model.PrayerType
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.TabularHeroCountdownStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.fontFamilyForHadith
import com.example.ui.theme.formatArabicUrduMonthAnnotated
import com.example.ui.theme.formatHadithLanguageLabel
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
  onSelectHadithLanguage: (HadithLanguage) -> Unit = {},
  onRefreshHadith: () -> Unit = {},
  onEditJumuahJamat: () -> Unit = {},
  onRequestExactAlarmPermission: () -> Unit = {},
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
                modifier = Modifier.weight(1f, fill = false),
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
                    maxLines = 1,
                    softWrap = false,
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
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = uiState.todayHijriDisplay.ifBlank { schedule?.hijriDateText ?: "" },
                    style = MaterialTheme.typography.labelLarge,
                    color = sanctuaryColors.goldAccent,
                    modifier = Modifier.weight(1f, fill = false).testTag("dashboard_hijri_date"),
                  )
                  if (uiState.isAfterMaghrib) {
                    Surface(
                      shape = RoundedCornerShape(50),
                      color = sanctuaryColors.goldAccent.copy(alpha = 0.22f),
                      border = BorderStroke(1.dp, sanctuaryColors.goldAccent.copy(alpha = 0.65f)),
                      modifier = Modifier.testTag("dashboard_after_maghrib_badge"),
                    ) {
                      Text(
                        text = "After Maghrib",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = sanctuaryColors.goldAccent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                if (uiState.todayHijriArabicMonth.isNotBlank()) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = formatArabicUrduMonthAnnotated(uiState.todayHijriArabicMonth),
                    style =
                      MaterialTheme.typography.labelMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 26.sp,
                        textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                      ),
                    color = sanctuaryColors.goldAccent.copy(alpha = 0.92f),
                    modifier = Modifier.testTag("dashboard_hijri_arabic_urdu"),
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text =
                    if (uiState.cityLocalTimeText.isNotBlank()) {
                      "${uiState.gregorianDateText} · ${uiState.cityLocalTimeText}"
                    } else {
                      uiState.gregorianDateText
                    },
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

              // Fajr Remaining Time Banner (shown during Fajr and up to -20:00 after Sunrise, then hidden)
              val heroFajrEndWindow =
                schedule?.let {
                  PrayerTimeCalculator.calculateFajrEndWindowState(
                    nowMillis = uiState.nowEpochMillis,
                    todaySchedule = it,
                    timeZoneId = settings.location.timeZoneId,
                    use24HourFormat = settings.use24HourFormat,
                  )
                }
              if (heroFajrEndWindow?.isVisible == true) {
                val fajrBannerText =
                  if (heroFajrEndWindow.isAfterSunrise) {
                    "Fajr ended · ${PrayerTimeCalculator.formatSignedCountdown(heroFajrEndWindow.signedRemainingMillis)}"
                  } else {
                    "Fajr ends in ${PrayerTimeCalculator.formatCountdown(heroFajrEndWindow.signedRemainingMillis)}"
                  }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = Color.White.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, sanctuaryColors.goldAccent.copy(alpha = 0.65f)),
                  modifier = Modifier.fillMaxWidth().testTag("hero_fajr_remaining_banner"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                      Icon(
                        imageVector = Icons.Outlined.WbTwilight,
                        contentDescription = null,
                        tint = sanctuaryColors.goldAccent,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = fajrBannerText,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = heroFajrEndWindow.formattedEndTime,
                      style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                      color = sanctuaryColors.goldAccent,
                    )
                  }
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
                  val ishaHanafiEnd =
                    uiState.currentPrayer == PrayerType.ISHA &&
                      settings.endReminderFor(PrayerType.ISHA).ishaHanafiEnd
                  val activeIshaEndEpoch =
                    if (schedule != null && uiState.currentPrayer == PrayerType.ISHA) {
                      val yesterdaySched = uiState.yesterdaySchedule
                      val tomorrowSched = uiState.tomorrowSchedule
                      if (yesterdaySched != null && tomorrowSched != null) {
                        PrayerTimeCalculator.resolveActiveIshaEndEpochMillis(
                          nowMillis = uiState.nowEpochMillis,
                          yesterdaySchedule = yesterdaySched,
                          todaySchedule = schedule,
                          tomorrowSchedule = tomorrowSched,
                          tz = tz,
                          ishaHanafiEnd = ishaHanafiEnd,
                        )
                      } else {
                        val fajrEpochToday =
                          PrayerTimeCalculator.prayerEpochMillis(schedule, PrayerType.FAJR, tz)
                        if (!ishaHanafiEnd && uiState.nowEpochMillis < fajrEpochToday) {
                          fajrEpochToday
                        } else {
                          PrayerTimeCalculator.prayerEndEpochMillis(
                            schedule = schedule,
                            prayer = PrayerType.ISHA,
                            tz = tz,
                            nextDaySchedule = tomorrowSched,
                            ishaHanafiEnd = ishaHanafiEnd,
                          )
                        }
                      }
                    } else {
                      null
                    }
                  val ishaMidnightPassed =
                    uiState.currentPrayer == PrayerType.ISHA &&
                      ishaHanafiEnd &&
                      activeIshaEndEpoch != null &&
                      activeIshaEndEpoch <= uiState.nowEpochMillis
                  val currentEndText =
                    if (schedule != null && uiState.currentPrayer != null) {
                      when (val cp = uiState.currentPrayer) {
                        PrayerType.ISHA ->
                          activeIshaEndEpoch?.let { epoch ->
                            PrayerTimeCalculator.formatEpochTime(epoch, tz, settings.use24HourFormat)
                          }
                        else ->
                          PrayerTimeCalculator.endMinutesFor(
                            schedule = schedule,
                            prayer = cp,
                            nextDaySchedule = uiState.tomorrowSchedule,
                            ishaHanafiEnd = false,
                          )?.let { mins -> PrayerTimeCalculator.formatMinutes(mins, settings.use24HourFormat) }
                      }
                    } else {
                      null
                    }
                  val currentBadgeText =
                    when (val cp = uiState.currentPrayer) {
                      PrayerType.DHUHR -> {
                        val name = if (uiState.isFriday) "Jumu'ah" else "Dhuhr"
                        if (currentEndText != null) "Current: $name · Ends $currentEndText" else "Current: $name"
                      }
                      PrayerType.ISHA ->
                        when {
                          ishaMidnightPassed -> "Current: Isha · Midnight passed"
                          currentEndText != null -> "Current: Isha · Ends $currentEndText"
                          else -> "Current: Isha"
                        }
                      null -> "Sunrise passed · Fajr ended"
                      else ->
                        if (currentEndText != null) "Current: ${cp.displayName} · Ends $currentEndText"
                        else "Current: ${cp.displayName}"
                    }
                  Surface(
                    shape = RoundedCornerShape(50),
                    color =
                      if (uiState.currentPrayer != null) {
                        sanctuaryColors.goldAccent.copy(alpha = 0.24f)
                      } else {
                        Color.White.copy(alpha = 0.14f)
                      },
                    border =
                      BorderStroke(
                        1.dp,
                        if (uiState.currentPrayer != null) {
                          sanctuaryColors.goldAccent.copy(alpha = 0.72f)
                        } else {
                          Color.White.copy(alpha = 0.28f)
                        },
                      ),
                    modifier = Modifier.testTag("hero_current_prayer_badge"),
                  ) {
                    Text(
                      text = currentBadgeText,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.SemiBold,
                      color =
                        if (uiState.currentPrayer != null) {
                          sanctuaryColors.goldAccent
                        } else {
                          Color.White.copy(alpha = 0.86f)
                        },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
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
                  text = "Top Bar",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (settings.persistentPanelEnabled) "Pinned" else "Off",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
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

      // Exact Alarm Permission Notice (Android 12+ when exact alarm permission is not yet granted)
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          !uiState.exactAlarmsAllowed &&
          PrayerType.obligatoryPrayers.any { settings.alertFor(it).enabled }
      ) {
        item {
          Surface(
            onClick = onRequestExactAlarmPermission,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("today_exact_alarm_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = "Enable exact prayer alarms",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Allow Exact Prayer Alarms",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = "Tap to allow 'Alarms & reminders' so Adhan alerts fire on the exact second.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                )
              }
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

      // 6 Daily Prayer Rows (Fajr, Sunrise, Dhuhr / Jumu'ah on Friday, Asr, Maghrib, Isha)
      if (schedule != null) {
        items(PrayerType.entries, key = { it.name }) { prayer ->
          val isFridayJumuah = uiState.isFriday && prayer == PrayerType.DHUHR
          val isCurrent = prayer == uiState.currentPrayer
          val alertConfig = settings.alertFor(prayer)
          val timeText =
            PrayerTimeCalculator.formatMinutes(
              schedule.minutesFor(prayer),
              settings.use24HourFormat,
            )
          val ishaHanafiEnd =
            prayer == PrayerType.ISHA &&
              settings.endReminderFor(PrayerType.ISHA).ishaHanafiEnd
          val endTimeText =
            if (ishaHanafiEnd) {
              PrayerTimeCalculator.prayerEndEpochMillis(
                schedule = schedule,
                prayer = prayer,
                tz = tz,
                nextDaySchedule = uiState.tomorrowSchedule,
                ishaHanafiEnd = true,
              )?.let { epoch ->
                PrayerTimeCalculator.formatEpochTime(epoch, tz, settings.use24HourFormat)
              }
            } else {
              PrayerTimeCalculator.endMinutesFor(
                schedule = schedule,
                prayer = prayer,
                nextDaySchedule = uiState.tomorrowSchedule,
                ishaHanafiEnd = false,
              )?.let { mins -> PrayerTimeCalculator.formatMinutes(mins, settings.use24HourFormat) }
            }
          val startEpoch = PrayerTimeCalculator.prayerEpochMillis(schedule, prayer, tz)

          val jamatConfig = settings.effectiveJamatFor(prayer, uiState.isFriday)
          val jamatEpoch = PrayerTimeCalculator.jamatEpochMillis(schedule, prayer, jamatConfig, tz)
          val jamatTimeText =
            PrayerTimeCalculator.formatMinutes(
              PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, jamatConfig),
              settings.use24HourFormat,
            )

          val sunriseEpoch = PrayerTimeCalculator.prayerEpochMillis(schedule, PrayerType.SUNRISE, tz)
          val isInJamatWindow =
            prayer.isObligatory &&
              settings.showJamatTimings &&
              uiState.nowEpochMillis in startEpoch until jamatEpoch &&
              (prayer != PrayerType.FAJR || uiState.nowEpochMillis < sunriseEpoch)
          val isPassed =
            when {
              prayer == PrayerType.FAJR -> uiState.nowEpochMillis >= sunriseEpoch
              prayer.isObligatory && settings.showJamatTimings -> uiState.nowEpochMillis >= jamatEpoch
              else -> uiState.nowEpochMillis >= startEpoch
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

          val fajrEndWindow =
            if (prayer == PrayerType.FAJR) {
              PrayerTimeCalculator.calculateFajrEndWindowState(
                nowMillis = uiState.nowEpochMillis,
                todaySchedule = schedule,
                timeZoneId = settings.location.timeZoneId,
                use24HourFormat = settings.use24HourFormat,
              )
            } else {
              null
            }
          val fajrRemainingText =
            if (fajrEndWindow?.isVisible == true) {
              if (fajrEndWindow.isAfterSunrise) {
                PrayerTimeCalculator.formatSignedCountdown(fajrEndWindow.signedRemainingMillis)
              } else {
                "in ${PrayerTimeCalculator.formatCountdown(fajrEndWindow.signedRemainingMillis)}"
              }
            } else {
              null
            }

          PrayerRowCard(
            prayer = prayer,
            displayTitleOverride = if (isFridayJumuah) "Jumu'ah (Dhuhr)" else null,
            arabicTitleOverride = if (isFridayJumuah) "الجمعة" else null,
            jamatLabelPrefix = if (isFridayJumuah) "Jumu'ah Jamat" else "Jamat",
            timeText = timeText,
            endTimeText = endTimeText,
            endRemainingText = fajrRemainingText,
            endAlertNote =
              settings.endReminderFor(prayer).takeIf { prayer.isObligatory && it.enabled }?.let { cfg ->
                if (prayer == PrayerType.ISHA && cfg.ishaHanafiEnd) {
                  "End alert: ${cfg.minutesBefore}m · Midnight"
                } else {
                  "End alert: ${cfg.minutesBefore}m before"
                }
              },
            isCurrent = isCurrent,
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
              if (isFridayJumuah) {
                onEditJumuahJamat()
              } else if (prayer.isObligatory) {
                onEditPrayerJamat(prayer)
              }
            },
          )
        }

        // Dedicated Friday Jumu'ah Timings Card (always visible when Jamat timings are enabled so users can check/edit Jumu'ah any day)
        if (settings.showJamatTimings) {
          item {
            val jumuahCfg = settings.jumuahJamatConfig
            val jumuahStartText =
              PrayerTimeCalculator.formatMinutes(
                schedule.minutesFor(PrayerType.DHUHR),
                settings.use24HourFormat,
              )
            val jumuahJamatText =
              PrayerTimeCalculator.formatMinutes(
                PrayerTimeCalculator.jamatMinutesFor(schedule, PrayerType.DHUHR, jumuahCfg),
                settings.use24HourFormat,
              )
            JumuahTimingBannerCard(
              isFriday = uiState.isFriday,
              khutbahBeginsTime = jumuahStartText,
              jumuahJamatTime = jumuahJamatText,
              jumuahConfig = jumuahCfg,
              onClick = onEditJumuahJamat,
            )
          }
        }
      }

      // Daily Hadith Card with Language Switcher & Refresh Button (synchronized across all languages)
      item {
        DailyHadithDashboardCard(
          uiState = uiState,
          onSelectHadithLanguage = onSelectHadithLanguage,
          onRefreshHadith = onRefreshHadith,
        )
      }

      item {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }
}

@Composable
private fun DailyHadithDashboardCard(
  uiState: PrayerUiState,
  onSelectHadithLanguage: (HadithLanguage) -> Unit,
  onRefreshHadith: () -> Unit,
) {
  val hadith = uiState.dailyHadith
  val isRtl = hadith.language.isRtl
  val hadithFont = fontFamilyForHadith(hadith.language)
  val hadithLineHeight =
    when {
      hadith.language.usesNastaliq -> 30.sp
      hadith.language == HadithLanguage.ARABIC -> 26.sp
      else -> 21.sp
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("today_hadith_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val contentLayoutDir =
        if (isRtl) androidx.compose.ui.unit.LayoutDirection.Rtl
        else androidx.compose.ui.unit.LayoutDirection.Ltr
      val paragraphTextDir =
        if (isRtl) androidx.compose.ui.text.style.TextDirection.Rtl
        else androidx.compose.ui.text.style.TextDirection.Ltr

      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides contentLayoutDir
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = hadith.language.sectionTitle,
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontFamily = hadithFont ?: MaterialTheme.typography.labelLarge.fontFamily,
                    fontSize = if (isRtl) 15.sp else 12.sp,
                    lineHeight = if (hadith.language.usesNastaliq) 26.sp else 18.sp,
                    textDirection = paragraphTextDir,
                  ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign =
                  if (isRtl) androidx.compose.ui.text.style.TextAlign.Right
                  else androidx.compose.ui.text.style.TextAlign.Left,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            IconButton(
              onClick = onRefreshHadith,
              enabled = !uiState.isRefreshingHadith,
              modifier = Modifier.size(48.dp).testTag("today_refresh_hadith_button"),
            ) {
              if (uiState.isRefreshingHadith) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = "Change to another Hadith",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          Text(
            text = if (isRtl) hadith.text else "“${hadith.text}”",
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontFamily = hadithFont ?: MaterialTheme.typography.bodyMedium.fontFamily,
                fontSize = if (isRtl) 16.sp else 14.sp,
                lineHeight = hadithLineHeight,
                textDirection = paragraphTextDir,
              ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign =
              if (isRtl) androidx.compose.ui.text.style.TextAlign.Right
              else androidx.compose.ui.text.style.TextAlign.Left,
            modifier = Modifier.fillMaxWidth().testTag("today_hadith_text"),
          )

          Text(
            text = "— ${hadith.reference}",
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontFamily = hadithFont ?: MaterialTheme.typography.labelMedium.fontFamily,
                fontSize = if (isRtl) 13.sp else 12.sp,
                lineHeight = if (hadith.language.usesNastaliq) 24.sp else 16.sp,
                textDirection = paragraphTextDir,
              ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign =
              if (isRtl) androidx.compose.ui.text.style.TextAlign.Right
              else androidx.compose.ui.text.style.TextAlign.Right,
            modifier = Modifier.fillMaxWidth().testTag("today_hadith_reference"),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

      @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
      androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        HadithLanguage.entries.forEach { lang ->
          val isSelected = uiState.settings.hadithLanguage == lang
          Surface(
            onClick = { onSelectHadithLanguage(lang) },
            shape = RoundedCornerShape(50),
            color =
              if (isSelected) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border =
              BorderStroke(
                width = 1.dp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.testTag("today_hadith_lang_${lang.code}"),
          ) {
            Text(
              text = formatHadithLanguageLabel(lang),
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun JumuahTimingBannerCard(
  isFriday: Boolean,
  khutbahBeginsTime: String,
  jumuahJamatTime: String,
  jumuahConfig: JamatConfig,
  onClick: () -> Unit,
) {
  val sanctuaryColors = LocalSanctuaryColors.current
  val containerColor =
    if (isFriday) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.surface
  val borderColor =
    if (isFriday) sanctuaryColors.goldAccent
    else MaterialTheme.colorScheme.outlineVariant

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    border = BorderStroke(if (isFriday) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier.fillMaxWidth().testTag("today_jumuah_timings_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          modifier =
            Modifier.size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Mosque,
            contentDescription = "Jumu'ah Timings",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          val jumuahHeading =
            buildAnnotatedString {
              append(if (isFriday) "Jumu'ah Mubarak" else "Jumu'ah Timings")
              append(" · ")
              withStyle(
                SpanStyle(
                  fontFamily = ArabicFontFamily,
                  fontSize = 15.sp,
                  color = MaterialTheme.colorScheme.primary,
                )
              ) {
                append("الجمعة")
              }
            }
          Text(
            text = jumuahHeading,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val ruleLabel =
            when {
              jumuahConfig.useFixedTime -> "Fixed Time"
              jumuahConfig.offsetMinutes == 0 -> "At Dhuhr"
              else -> "+${jumuahConfig.offsetMinutes}m"
            }
          Text(
            text = "Begins $khutbahBeginsTime · $ruleLabel (Tap to set)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "JUMU'AH JAMAT",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          softWrap = false,
        )
        Text(
          text = jumuahJamatTime,
          style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

@Composable
private fun PrayerRowCard(
  prayer: PrayerType,
  timeText: String,
  endTimeText: String? = null,
  endRemainingText: String? = null,
  endAlertNote: String? = null,
  isCurrent: Boolean,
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
  displayTitleOverride: String? = null,
  arabicTitleOverride: String? = null,
  jamatLabelPrefix: String = "Jamat",
) {
  val sanctuaryColors = LocalSanctuaryColors.current
  val containerColor by
    animateColorAsState(
      targetValue =
        when {
          isInJamatWindow -> MaterialTheme.colorScheme.tertiaryContainer
          isCurrent -> MaterialTheme.colorScheme.primaryContainer
          else -> MaterialTheme.colorScheme.surface
        },
      label = "prayer_row_container",
    )
  val borderColor =
    when {
      isInJamatWindow -> sanctuaryColors.goldAccent
      isCurrent -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outlineVariant
    }
  val titleColor =
    when {
      isInJamatWindow -> MaterialTheme.colorScheme.onTertiaryContainer
      isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onSurface
    }
  val subColor =
    when {
      isInJamatWindow -> MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
      isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val contentAlpha = if (isPassed && !isCurrent && !isInJamatWindow) 0.65f else 1f

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    border = BorderStroke(if (isCurrent || isInJamatWindow) 1.5.dp else 1.dp, borderColor),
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
                if (isCurrent || isInJamatWindow) {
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
              if (isCurrent || isInJamatWindow) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          val prayerTitleLine =
            buildAnnotatedString {
              append(displayTitleOverride ?: prayer.displayName)
              append("  ")
              withStyle(
                SpanStyle(
                  fontFamily = ArabicFontFamily,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Normal,
                  color = subColor,
                )
              ) {
                append(arabicTitleOverride ?: prayer.arabicName)
              }
            }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = prayerTitleLine,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = if (isCurrent || isInJamatWindow) FontWeight.Bold else FontWeight.SemiBold,
              color = titleColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isCurrent) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("prayer_current_badge_${prayer.name.lowercase()}"),
              ) {
                Text(
                  text = "Current",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimary,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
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
            if (endAlertNote != null) {
              Text(
                text = endAlertNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("prayer_end_alert_note_${prayer.name.lowercase()}"),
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

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = timeText,
            style = TabularTimeStyle,
            fontWeight = if (isCurrent || isInJamatWindow) FontWeight.Bold else FontWeight.Medium,
            color = titleColor,
          )
          if (endTimeText != null) {
            Text(
              text = "Ends $endTimeText",
              style = TabularTimeStyle.copy(fontSize = 11.sp),
              color = subColor,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.testTag("prayer_end_time_${prayer.name.lowercase()}"),
            )
          }
          if (endRemainingText != null) {
            Text(
              text = endRemainingText,
              style = TabularTimeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.testTag("prayer_end_remaining_${prayer.name.lowercase()}"),
            )
          }
        }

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
                  isCurrent -> Icons.Filled.Notifications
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
              text = "$jamatLabelPrefix $jamatTimeText",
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
