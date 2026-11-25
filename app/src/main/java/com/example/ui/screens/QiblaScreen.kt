package com.example.ui.screens

import android.hardware.SensorManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.PrayerUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaScreen(
  uiState: PrayerUiState,
  onOpenLocationPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val qiblaBearing = uiState.qiblaBearingDeg.toFloat()
  val compass = uiState.compassReading
  val sanctuaryColors = LocalSanctuaryColors.current
  val haptic = LocalHapticFeedback.current
  val textMeasurer = rememberTextMeasurer()

  // Continuous unwrapped compass azimuth to prevent 359->0 snap
  var unwrappedAzimuth by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(compass.trueNorthAzimuthDeg) {
    val target = compass.trueNorthAzimuthDeg
    val delta = ((target - (unwrappedAzimuth % 360f) + 540f) % 360f) - 180f
    unwrappedAzimuth += delta
  }

  val animatedAzimuth by
    animateFloatAsState(
      targetValue = if (compass.hasCompassSensor) unwrappedAzimuth else 0f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "compass_azimuth",
    )

  val rawDiff =
    if (compass.hasCompassSensor) {
      val d = ((qiblaBearing - compass.trueNorthAzimuthDeg + 540f) % 360f) - 180f
      abs(d)
    } else {
      999f
    }
  val isAligned = compass.hasCompassSensor && rawDiff <= 5f

  var wasAligned by remember { mutableStateOf(false) }
  LaunchedEffect(isAligned) {
    if (isAligned && !wasAligned) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    wasAligned = isAligned
  }

  val ringColor = MaterialTheme.colorScheme.outline
  val subtleTickColor = MaterialTheme.colorScheme.outlineVariant
  val primaryColor = MaterialTheme.colorScheme.primary
  val goldColor = sanctuaryColors.goldAccent
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val surfaceColor = MaterialTheme.colorScheme.surface
  val errorColor = MaterialTheme.colorScheme.error

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Qibla Direction",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "True North compensated compass",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Surface(
            onClick = onOpenLocationPicker,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.testTag("qibla_location_chip"),
          ) {
            Text(
              text = uiState.settings.location.cityName,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
          }
        }
      }

      // Alignment status pill
      item {
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (isAligned) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
          border =
            BorderStroke(
              1.dp,
              if (isAligned) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier = Modifier.testTag("qibla_alignment_badge"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isAligned) Icons.Filled.CheckCircle else Icons.Filled.Explore,
              contentDescription = null,
              tint = if (isAligned) MaterialTheme.colorScheme.primary else goldColor,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                when {
                  !compass.hasCompassSensor -> "Static Qibla Bearing (No magnetometer)"
                  isAligned -> "Aligned with Qibla"
                  else -> "Turn ${turnInstruction(qiblaBearing, compass.trueNorthAzimuthDeg)}"
                },
              style = MaterialTheme.typography.labelLarge,
              color =
                if (isAligned) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      // Compass Canvas
      item {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 320.dp)
              .aspectRatio(1f)
              .padding(8.dp)
              .testTag("qibla_compass_dial"),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width, size.height) / 2f) * 0.92f

            // Outer glow ring when aligned
            if (isAligned) {
              drawCircle(
                color = primaryColor.copy(alpha = 0.14f),
                radius = radius * 1.04f,
                center = center,
              )
            }

            // Dial surface
            drawCircle(
              color = surfaceColor,
              radius = radius,
              center = center,
            )
            drawCircle(
              color = if (isAligned) primaryColor else ringColor,
              radius = radius,
              center = center,
              style = Stroke(width = if (isAligned) 3.dp.toPx() else 1.5.dp.toPx()),
            )
            drawCircle(
              color = subtleTickColor,
              radius = radius * 0.72f,
              center = center,
              style = Stroke(width = 1.dp.toPx()),
            )

            // Fixed phone heading indicator at top
            drawLine(
              color = primaryColor,
              start = Offset(center.x, center.y - radius - 10.dp.toPx()),
              end = Offset(center.x, center.y - radius + 4.dp.toPx()),
              strokeWidth = 3.dp.toPx(),
              cap = StrokeCap.Round,
            )

            // Rotating compass rose + Qibla pointer
            rotate(degrees = -animatedAzimuth, pivot = center) {
              // Degree tick marks
              for (deg in 0 until 360 step 10) {
                val isMajor = deg % 30 == 0
                val inner = radius * if (isMajor) 0.86f else 0.91f
                val outer = radius * 0.96f
                val rad = Math.toRadians((deg - 90).toDouble())
                val start =
                  Offset(
                    center.x + (inner * cos(rad)).toFloat(),
                    center.y + (inner * sin(rad)).toFloat(),
                  )
                val end =
                  Offset(
                    center.x + (outer * cos(rad)).toFloat(),
                    center.y + (outer * sin(rad)).toFloat(),
                  )
                drawLine(
                  color = if (deg == 0) errorColor else if (isMajor) ringColor else subtleTickColor,
                  start = start,
                  end = end,
                  strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                  cap = StrokeCap.Round,
                )
              }

              // Cardinal labels
              drawCardinal(textMeasurer, "N", 0.0, center, radius * 0.75f, errorColor)
              drawCardinal(textMeasurer, "E", 90.0, center, radius * 0.75f, onSurfaceColor)
              drawCardinal(textMeasurer, "S", 180.0, center, radius * 0.75f, onSurfaceColor)
              drawCardinal(textMeasurer, "W", 270.0, center, radius * 0.75f, onSurfaceColor)

              // Qibla directional arrow rotated to exact bearing
              rotate(degrees = qiblaBearing, pivot = center) {
                val tipY = center.y - radius * 0.68f
                val baseHalfW = 10.dp.toPx()

                val needlePath =
                  Path().apply {
                    moveTo(center.x, tipY)
                    lineTo(center.x - baseHalfW, center.y)
                    lineTo(center.x, center.y - 8.dp.toPx())
                    lineTo(center.x + baseHalfW, center.y)
                    close()
                  }
                drawPath(path = needlePath, color = goldColor)

                // Tail
                drawLine(
                  color = primaryColor.copy(alpha = 0.55f),
                  start = center,
                  end = Offset(center.x, center.y + radius * 0.36f),
                  strokeWidth = 2.5.dp.toPx(),
                  cap = StrokeCap.Round,
                )

                // Stylized Kaaba marker near the Qibla needle tip
                val boxSize = 14.dp.toPx()
                drawRect(
                  color = primaryColor,
                  topLeft = Offset(center.x - boxSize / 2f, tipY - boxSize - 6.dp.toPx()),
                  size = androidx.compose.ui.geometry.Size(boxSize, boxSize),
                )
                drawLine(
                  color = goldColor,
                  start = Offset(center.x - boxSize / 2f, tipY - boxSize - 2.dp.toPx()),
                  end = Offset(center.x + boxSize / 2f, tipY - boxSize - 2.dp.toPx()),
                  strokeWidth = 2.dp.toPx(),
                )
              }
            }

            // Center pivot
            drawCircle(color = primaryColor, radius = 6.dp.toPx(), center = center)
            drawCircle(color = goldColor, radius = 2.5.dp.toPx(), center = center)
          }
        }
      }

      // Bearing & Distance Telemetry Cards
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          MetricCard(
            label = "Qibla Bearing",
            value = String.format(Locale.US, "%.1f° %s", qiblaBearing, cardinalDirection(uiState.qiblaBearingDeg)),
            modifier = Modifier.weight(1f),
          )
          MetricCard(
            label = "Distance to Makkah",
            value = String.format(Locale.US, "%,d km", uiState.distanceToMakkahKm.roundToInt()),
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Sensor accuracy & calibration note
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            val sensorNote =
              when {
                !compass.hasCompassSensor ->
                  "This device has no magnetometer. Align top of phone with True North using the ${qiblaBearing.roundToInt()}° bearing above."
                compass.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                  compass.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ->
                  "Low magnetic accuracy. Move your phone in a figure-8 motion away from metal cases or magnets."
                else ->
                  "Hold phone flat and rotate until the gold Kaaba pointer aligns with the top notch."
              }
            Text(
              text = sensorNote,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = value,
        style = TabularTimeStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCardinal(
  measurer: TextMeasurer,
  letter: String,
  deg: Double,
  center: Offset,
  dist: Float,
  color: Color,
) {
  val rad = Math.toRadians(deg - 90.0)
  val x = center.x + (dist * cos(rad)).toFloat()
  val y = center.y + (dist * sin(rad)).toFloat()
  val result =
    measurer.measure(
      text = letter,
      style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color),
    )
  drawText(
    textLayoutResult = result,
    topLeft = Offset(x - result.size.width / 2f, y - result.size.height / 2f),
  )
}

private fun cardinalDirection(deg: Double): String {
  val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
  return dirs[((deg + 22.5) / 45.0).toInt() % 8]
}

private fun turnInstruction(qiblaDeg: Float, currentDeg: Float): String {
  val diff = ((qiblaDeg - currentDeg + 540f) % 360f) - 180f
  val absDiff = abs(diff).roundToInt()
  return if (diff > 0f) "${absDiff}° right" else "${absDiff}° left"
}
