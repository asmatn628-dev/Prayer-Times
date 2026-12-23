package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.PrayerTimeCalculator
import com.example.model.DailyPrayerSchedule
import com.example.model.PrayerType
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.theme.UrduFontFamily
import com.example.ui.viewmodel.PrayerUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarScreen(
  uiState: PrayerUiState,
  onShiftMonth: (Int) -> Unit,
  onSelectDay: (Int) -> Unit,
  onJumpToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showFullTable by remember { mutableStateOf(false) }
  val calState = uiState.calendarMonth
  val schedules = uiState.monthlySchedules
  val selectedSchedule = schedules.firstOrNull { it.day == calState.selectedDay } ?: schedules.firstOrNull()

  val monthTitle =
    remember(calState.year, calState.month) {
      val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, calState.year)
        set(Calendar.MONTH, calState.month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
      }
      SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

  val firstDayOffset =
    remember(calState.year, calState.month) {
      val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, calState.year)
        set(Calendar.MONTH, calState.month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
      }
      cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
    }

  val todayCal = remember { Calendar.getInstance() }
  val isCurrentMonth =
    todayCal.get(Calendar.YEAR) == calState.year &&
      todayCal.get(Calendar.MONTH) + 1 == calState.month
  val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

  BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val isExpanded = maxWidth >= 760.dp

    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = if (isExpanded) 960.dp else 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header + Month Navigation
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = "Salah Calendar",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Offline monthly timetable · ${uiState.settings.location.cityName}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          TextButton(
            onClick = onJumpToday,
            modifier = Modifier.testTag("calendar_today_button"),
          ) {
            Text("Today")
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            IconButton(
              onClick = { onShiftMonth(-1) },
              modifier = Modifier.size(44.dp).testTag("calendar_prev_month"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous month",
              )
            }
            Text(
              text = monthTitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false).padding(horizontal = 2.dp),
            )
            IconButton(
              onClick = { onShiftMonth(1) },
              modifier = Modifier.size(44.dp).testTag("calendar_next_month"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next month",
              )
            }
          }

          Spacer(modifier = Modifier.width(6.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = !showFullTable,
              onClick = { showFullTable = false },
              label = { Text(text = "Grid", maxLines = 1, softWrap = false) },
              modifier = Modifier.testTag("calendar_mode_grid"),
            )
            FilterChip(
              selected = showFullTable,
              onClick = { showFullTable = true },
              label = { Text(text = "Table", maxLines = 1, softWrap = false) },
              modifier = Modifier.testTag("calendar_mode_table"),
            )
          }
        }
      }

      if (!showFullTable) {
        if (isExpanded) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.Top,
            ) {
              MonthGridCard(
                year = calState.year,
                month = calState.month,
                selectedDay = calState.selectedDay,
                isCurrentMonth = isCurrentMonth,
                todayDay = todayDay,
                firstDayOffset = firstDayOffset,
                hijriDayAdjustment = uiState.settings.effectiveHijriAdjustment(),
                schedules = schedules,
                onSelectDay = onSelectDay,
                modifier = Modifier.weight(1.1f),
              )
              if (selectedSchedule != null) {
                val nextDaySched = schedules.firstOrNull { it.day == selectedSchedule.day + 1 }
                SelectedDayScheduleCard(
                  schedule = selectedSchedule,
                  nextDaySchedule = nextDaySched,
                  use24h = uiState.settings.use24HourFormat,
                  ishaHanafiEnd = uiState.settings.endReminderFor(PrayerType.ISHA).ishaHanafiEnd,
                  timeZoneId = uiState.settings.location.timeZoneId,
                  modifier = Modifier.weight(0.9f),
                )
              }
            }
          }
        } else {
          item {
            MonthGridCard(
              year = calState.year,
              month = calState.month,
              selectedDay = calState.selectedDay,
              isCurrentMonth = isCurrentMonth,
              todayDay = todayDay,
              firstDayOffset = firstDayOffset,
              hijriDayAdjustment = uiState.settings.effectiveHijriAdjustment(),
              schedules = schedules,
              onSelectDay = onSelectDay,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          if (selectedSchedule != null) {
            item {
              val nextDaySched = schedules.firstOrNull { it.day == selectedSchedule.day + 1 }
              SelectedDayScheduleCard(
                schedule = selectedSchedule,
                nextDaySchedule = nextDaySched,
                use24h = uiState.settings.use24HourFormat,
                ishaHanafiEnd = uiState.settings.endReminderFor(PrayerType.ISHA).ishaHanafiEnd,
                timeZoneId = uiState.settings.location.timeZoneId,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      } else {
        // Full Month Timetable Table Header
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Day",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(0.7f),
              )
              listOf("Fajr", "Dhuhr", "Asr", "Magh", "Isha").forEach { col ->
                Text(
                  text = col,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        items(schedules, key = { "${it.year}-${it.month}-${it.day}" }) { daySched ->
          val isToday = isCurrentMonth && daySched.day == todayDay
          val bg =
            if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = bg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${daySched.day}",
                style = TabularTimeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color =
                  if (isToday) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(0.7f),
              )
              PrayerType.obligatoryPrayers.forEach { prayer ->
                Text(
                  text =
                    PrayerTimeCalculator.formatMinutes(
                      daySched.minutesFor(prayer),
                      use24HourFormat = true,
                    ),
                  style = TabularTimeStyle.copy(fontSize = 11.sp),
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MonthGridCard(
  year: Int,
  month: Int,
  selectedDay: Int,
  isCurrentMonth: Boolean,
  todayDay: Int,
  firstDayOffset: Int,
  hijriDayAdjustment: Int,
  schedules: List<DailyPrayerSchedule>,
  onSelectDay: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val weekDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
  val totalCells = firstDayOffset + schedules.size
  val rows = (totalCells + 6) / 7

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(modifier = Modifier.fillMaxWidth()) {
        weekDays.forEach { dayName ->
          Text(
            text = dayName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).padding(bottom = 8.dp),
          )
        }
      }

      for (row in 0 until rows) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          for (col in 0 until 7) {
            val cellIndex = row * 7 + col
            val dayNum = cellIndex - firstDayOffset + 1
            if (dayNum in 1..schedules.size) {
              val isSelected = dayNum == selectedDay
              val isToday = isCurrentMonth && dayNum == todayDay
              val daySched = schedules[dayNum - 1]
              val hijriDay = remember(year, month, dayNum, hijriDayAdjustment, daySched.hijriDayNumber) {
                daySched.hijriDayNumber?.toString()
                  ?: PrayerTimeCalculator.formatHijriDayOnly(year, month, dayNum, hijriDayAdjustment)
              }
              Box(
                modifier =
                  Modifier.weight(1f)
                    .aspectRatio(0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                      when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                      }
                    )
                    .clickable { onSelectDay(dayNum) }
                    .testTag("calendar_day_$dayNum"),
                contentAlignment = Alignment.Center,
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text(
                    text = dayNum.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color =
                      when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                      },
                  )
                  if (hijriDay.isNotEmpty()) {
                    Text(
                      text = hijriDay,
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                      color =
                        when {
                          isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                          else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                  }
                }
              }
            } else {
              Spacer(modifier = Modifier.weight(1f).aspectRatio(0.95f))
            }
          }
        }
        if (row < rows - 1) Spacer(modifier = Modifier.height(4.dp))
      }
    }
  }
}

@Composable
private fun SelectedDayScheduleCard(
  schedule: DailyPrayerSchedule,
  nextDaySchedule: DailyPrayerSchedule? = null,
  use24h: Boolean,
  ishaHanafiEnd: Boolean = false,
  timeZoneId: String = java.util.TimeZone.getDefault().id,
  modifier: Modifier = Modifier,
) {
  val dateText =
    remember(schedule.year, schedule.month, schedule.day) {
      val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, schedule.year)
        set(Calendar.MONTH, schedule.month - 1)
        set(Calendar.DAY_OF_MONTH, schedule.day)
      }
      SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(cal.time)
    }

  val bikramiDate =
    remember(schedule.year, schedule.month, schedule.day) {
      PrayerTimeCalculator.calculateBikramiDate(schedule.year, schedule.month, schedule.day)
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.testTag("calendar_selected_day_card"),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Text(
        text = dateText,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = schedule.hijriDateText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      val desiAnnotated =
        buildAnnotatedString {
          append("Desi: ${bikramiDate.formatted} · ")
          withStyle(SpanStyle(fontFamily = UrduFontFamily, fontSize = 13.sp)) {
            append(bikramiDate.monthUrdu)
          }
        }
      Text(
        text = desiAnnotated,
        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(12.dp))
      PrayerType.entries.forEachIndexed { idx, prayer ->
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val prayerTitle =
            buildAnnotatedString {
              append("${prayer.displayName} · ")
              withStyle(SpanStyle(fontFamily = ArabicFontFamily, fontSize = 15.sp)) {
                append(prayer.arabicName)
              }
            }
          Text(
            text = prayerTitle,
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (prayer.isObligatory) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val endTimeText =
            if (prayer == PrayerType.ISHA && ishaHanafiEnd) {
              val tz = java.util.TimeZone.getTimeZone(timeZoneId)
              PrayerTimeCalculator.prayerEndEpochMillis(
                schedule = schedule,
                prayer = prayer,
                tz = tz,
                nextDaySchedule = nextDaySchedule,
                ishaHanafiEnd = true,
              )?.let { epoch ->
                PrayerTimeCalculator.formatEpochTime(epoch, tz, use24h)
              }
            } else {
              PrayerTimeCalculator.endMinutesFor(
                schedule = schedule,
                prayer = prayer,
                nextDaySchedule = nextDaySchedule,
                ishaHanafiEnd = false,
              )?.let { mins -> PrayerTimeCalculator.formatMinutes(mins, use24h) }
            }
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = PrayerTimeCalculator.formatMinutes(schedule.minutesFor(prayer), use24h),
              style = TabularTimeStyle,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (endTimeText != null) {
              Text(
                text = "Ends $endTimeText",
                style = TabularTimeStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
        if (idx < PrayerType.entries.lastIndex) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    }
  }
}
