package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DhikrPhrase
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.TabularHeroCountdownStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.PrayerUiState
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasbeehScreen(
  uiState: PrayerUiState,
  onIncrement: () -> Unit,
  onResetCycle: () -> Unit,
  onSelectPhrase: (DhikrPhrase) -> Unit,
  onSetTarget: (Int) -> Unit,
  onToggleHaptic: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tasbeeh = uiState.tasbeehState
  val view = LocalView.current
  val sanctuaryColors = LocalSanctuaryColors.current
  val targets = listOf(33, 99, 100, 0)

  val rawProgress =
    if (tasbeeh.targetCount > 0) {
      (tasbeeh.currentCount.toFloat() / tasbeeh.targetCount.toFloat()).coerceIn(0f, 1f)
    } else {
      ((tasbeeh.currentCount % 33).toFloat() / 33f)
    }
  val animatedProgress by
    animateFloatAsState(
      targetValue = rawProgress,
      animationSpec = spring(stiffness = Spring.StiffnessMedium),
      label = "tasbeeh_progress",
    )

  val primaryColor = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.outlineVariant
  val goldColor = sanctuaryColors.goldAccent
  val surfaceColor = MaterialTheme.colorScheme.surface
  val isCycleComplete = tasbeeh.targetCount > 0 && tasbeeh.currentCount >= tasbeeh.targetCount

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header + Haptic & Reset controls
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = "Tasbeeh",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Daily dhikr counter",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
              shape = CircleShape,
              color =
                if (tasbeeh.hapticEnabled) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              IconButton(
                onClick = { onToggleHaptic(!tasbeeh.hapticEnabled) },
                modifier = Modifier.size(48.dp).testTag("tasbeeh_haptic_toggle"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Vibration,
                  contentDescription =
                    if (tasbeeh.hapticEnabled) "Disable haptic feedback" else "Enable haptic feedback",
                  tint =
                    if (tasbeeh.hapticEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              IconButton(
                onClick = onResetCycle,
                modifier = Modifier.size(48.dp).testTag("tasbeeh_reset_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = "Reset current cycle",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Phrase Selector Chips
      item {
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(DhikrPhrase.entries, key = { it.name }) { phrase ->
            FilterChip(
              selected = tasbeeh.selectedPhrase == phrase,
              onClick = { onSelectPhrase(phrase) },
              label = { Text(phrase.transliteration) },
              modifier = Modifier.testTag("dhikr_chip_${phrase.name.lowercase()}"),
            )
          }
        }
      }

      // Active Dhikr Phrase Card
      item {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = tasbeeh.selectedPhrase.arabic,
              style =
                MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = ArabicFontFamily,
                  fontSize = 32.sp,
                  lineHeight = 50.sp,
                  textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                ),
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = tasbeeh.selectedPhrase.transliteration,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tasbeeh.selectedPhrase.meaning,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Centerpiece Minimalist Bead Ring Tap Surface
      item {
        Box(
          modifier =
            Modifier.size(252.dp)
              .clip(CircleShape)
              .clickable {
                if (tasbeeh.hapticEnabled) {
                  val willComplete =
                    tasbeeh.targetCount > 0 && tasbeeh.currentCount + 1 == tasbeeh.targetCount
                  val hapticConst =
                    if (willComplete) HapticFeedbackConstants.LONG_PRESS
                    else HapticFeedbackConstants.CLOCK_TICK
                  view.performHapticFeedback(hapticConst)
                }
                onIncrement()
              }
              .testTag("tasbeeh_tap_counter"),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokePx = 10.dp.toPx()
            val diameter = minOf(size.width, size.height) - strokePx
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = diameter / 2f

            // Inner soft circle surface
            drawCircle(color = surfaceColor, radius = radius - strokePx * 0.8f, center = center)

            // Outer track
            drawArc(
              color = trackColor,
              startAngle = -90f,
              sweepAngle = 360f,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Subtle bead ticks
            val beadCount = 33
            for (i in 0 until beadCount) {
              val angleRad = Math.toRadians((i * (360.0 / beadCount)) - 90.0)
              val dotR = radius - strokePx * 1.45f
              val dotCenter =
                Offset(
                  center.x + (dotR * cos(angleRad)).toFloat(),
                  center.y + (dotR * sin(angleRad)).toFloat(),
                )
              drawCircle(
                color = trackColor.copy(alpha = 0.6f),
                radius = 1.6.dp.toPx(),
                center = dotCenter,
              )
            }

            // Active progress arc
            drawArc(
              color = if (isCycleComplete) goldColor else primaryColor,
              startAngle = -90f,
              sweepAngle = animatedProgress * 360f,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = tasbeeh.currentCount.toString(),
              style = TabularHeroCountdownStyle.copy(fontSize = 48.sp, lineHeight = 52.sp),
              color =
                if (isCycleComplete) goldColor
                else MaterialTheme.colorScheme.onBackground,
            )
            if (tasbeeh.targetCount > 0) {
              Text(
                text = "of ${tasbeeh.targetCount}",
                style = TabularTimeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Text(
                text = "unlimited",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (isCycleComplete) "Cycle complete · tap to continue" else "Tap to count",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isCycleComplete) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Target Selector & Daily Dhikr Total
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { target ->
              val label = if (target == 0) "∞" else target.toString()
              FilterChip(
                selected = tasbeeh.targetCount == target,
                onClick = { onSetTarget(target) },
                label = { Text(label) },
                modifier = Modifier.testTag("tasbeeh_target_$target"),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.testTag("tasbeeh_daily_total_badge"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              horizontalAlignment = Alignment.End,
            ) {
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
              )
              Text(
                text = "${tasbeeh.dailyTotalCount}",
                style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }
    }
  }
}
