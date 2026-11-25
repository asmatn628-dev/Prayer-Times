package com.example.ui.screens

import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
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
  onSelectSensorMode: (com.example.sensor.CompassSensorMode) -> Unit = {},
  onRecalibrateCompass: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val qiblaBearing = uiState.qiblaBearingDeg.toFloat()
  val compass = uiState.compassReading
  val sanctuaryColors = LocalSanctuaryColors.current
  val haptic = LocalHapticFeedback.current
  val textMeasurer = rememberTextMeasurer()
  var showCalibrationDialog by remember { mutableStateOf(false) }

  // Continuous unwrapped compass azimuth to prevent 359->0 snap
  var unwrappedAzimuth by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(compass.trueNorthAzimuthDeg) {
    val target = compass.trueNorthAzimuthDeg
    val currentMod = ((unwrappedAzimuth % 360f) + 360f) % 360f
    val delta = (((target - currentMod) + 540f) % 360f + 360f) % 360f - 180f
    unwrappedAzimuth += delta
  }

  val animatedAzimuth by
    animateFloatAsState(
      targetValue = if (compass.hasCompassSensor) unwrappedAzimuth else 0f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "compass_azimuth",
    )

  val signedDelta =
    if (compass.hasCompassSensor) {
      ((qiblaBearing - compass.trueNorthAzimuthDeg + 540f) % 360f) - 180f
    } else {
      0f
    }
  val rawDiff = if (compass.hasCompassSensor) abs(signedDelta) else 999f
  val isAligned = compass.hasCompassSensor && rawDiff <= 4f && !compass.hasMagneticInterference

  val alignmentGlow by
    animateFloatAsState(
      targetValue = if (isAligned) 1f else 0f,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "alignment_glow",
    )

  var wasAligned by remember { mutableStateOf(false) }
  LaunchedEffect(isAligned) {
    if (isAligned && !wasAligned) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    wasAligned = isAligned
  }

  val badgeContainerColor by
    animateColorAsState(
      targetValue =
        if (isAligned) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
      label = "qibla_badge_bg",
    )
  val badgeBorderColor by
    animateColorAsState(
      targetValue =
        if (isAligned) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      label = "qibla_badge_border",
    )

  val ringColor = MaterialTheme.colorScheme.outline
  val subtleTickColor = MaterialTheme.colorScheme.outlineVariant
  val primaryColor = MaterialTheme.colorScheme.primary
  val goldColor = sanctuaryColors.goldAccent
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
  val surfaceColor = MaterialTheme.colorScheme.surface
  val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
  val errorColor = MaterialTheme.colorScheme.error
  val kaabaBodyColor =
    if (surfaceColor.luminance() < 0.5f) {
      MaterialTheme.colorScheme.background
    } else {
      MaterialTheme.colorScheme.onSurface
    }

  val declinationText =
    remember(compass.declinationDeg) {
      val sign = if (compass.declinationDeg >= 0f) "+" else ""
      val hemi = if (compass.declinationDeg >= 0f) "E" else "W"
      String.format(Locale.US, "%s%.1f° %s", sign, abs(compass.declinationDeg), hemi)
    }

  val accuracyLabel = compass.statusLabel

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header + Location selector chip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Qibla Direction",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "True North · Declination $declinationText",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Spacer(modifier = Modifier.width(8.dp))

          Surface(
            onClick = onOpenLocationPicker,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.testTag("qibla_location_chip"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Select location",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = uiState.settings.location.cityName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Live Alignment Guidance Pill + Level Warning
      item {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = badgeContainerColor,
            border = BorderStroke(if (isAligned) 1.5.dp else 1.dp, badgeBorderColor),
            modifier = Modifier.testTag("qibla_alignment_badge"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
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
                    isAligned -> "Facing Qibla · Makkah"
                    else -> "Turn ${turnInstruction(qiblaBearing, compass.trueNorthAzimuthDeg)}"
                  },
                style = MaterialTheme.typography.titleSmall,
                color =
                  if (isAligned) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurface,
              )
              if (compass.hasCompassSensor && !isAligned) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                  Text(
                    text = String.format(Locale.US, "%.1f°", rawDiff),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
            }
          }

          if (compass.hasCompassSensor && compass.hasMagneticInterference) {
            Surface(
              onClick = { showCalibrationDialog = true },
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.errorContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text =
                    String.format(
                      Locale.US,
                      "Magnetic interference (%.0f µT) · Move away from metal/case",
                      compass.magneticFieldUt,
                    ),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          } else if (compass.hasCompassSensor && !compass.isLevel) {
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Outlined.ScreenRotation,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Hold phone flat for peak accuracy",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }
        }
      }

      // Luxury Sanctuary Compass Dial with Geometric Watermark, Sweep Arc & Bubble Level
      item {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 340.dp)
              .aspectRatio(1f)
              .padding(4.dp)
              .testTag("qibla_compass_dial"),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width, size.height) / 2f) * 0.90f

            // Ambient alignment radial aura
            if (alignmentGlow > 0.01f) {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        goldColor.copy(alpha = 0.24f * alignmentGlow),
                        primaryColor.copy(alpha = 0.14f * alignmentGlow),
                        Color.Transparent,
                      ),
                    center = center,
                    radius = radius * 1.12f,
                  ),
                radius = radius * 1.12f,
                center = center,
              )
            }

            // Dial backdrop with subtle depth gradient
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      surfaceColor,
                      surfaceVariantColor.copy(alpha = 0.45f),
                    ),
                  center = center,
                  radius = radius,
                ),
              radius = radius,
              center = center,
            )

            // Outer rim & inner concentric rings
            drawCircle(
              color = if (isAligned) goldColor else ringColor,
              radius = radius,
              center = center,
              style = Stroke(width = if (isAligned) 3.dp.toPx() else 1.5.dp.toPx()),
            )
            drawCircle(
              color = subtleTickColor.copy(alpha = 0.65f),
              radius = radius * 0.72f,
              center = center,
              style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
              color = subtleTickColor.copy(alpha = 0.4f),
              radius = radius * 0.42f,
              center = center,
              style = Stroke(width = 1.dp.toPx()),
            )

            // Sweep arc between phone top heading and Qibla direction
            if (compass.hasCompassSensor && !isAligned) {
              val arcRadius = radius * 1.03f
              val animatedDelta = (((qiblaBearing - animatedAzimuth) % 360f + 540f) % 360f) - 180f
              drawArc(
                color = goldColor.copy(alpha = 0.85f),
                startAngle = -90f,
                sweepAngle = animatedDelta,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
              )
            }

            // Fixed phone top heading triangle notch
            val notchPath =
              Path().apply {
                moveTo(center.x, center.y - radius + 4.dp.toPx())
                lineTo(center.x - 6.dp.toPx(), center.y - radius - 8.dp.toPx())
                lineTo(center.x + 6.dp.toPx(), center.y - radius - 8.dp.toPx())
                close()
              }
            drawPath(
              path = notchPath,
              color = if (isAligned) goldColor else primaryColor,
            )

            // Rotating compass rose + geometric motif + Qibla pointer
            rotate(degrees = -animatedAzimuth, pivot = center) {
              // Subtle 8-point sacred geometry (Rub el Hizb) watermark inside dial
              val geomSize = radius * 0.56f
              val halfG = geomSize / 2f
              drawRect(
                color = subtleTickColor.copy(alpha = 0.25f),
                topLeft = Offset(center.x - halfG, center.y - halfG),
                size = Size(geomSize, geomSize),
                style = Stroke(width = 1.dp.toPx()),
              )
              rotate(degrees = 45f, pivot = center) {
                drawRect(
                  color = subtleTickColor.copy(alpha = 0.25f),
                  topLeft = Offset(center.x - halfG, center.y - halfG),
                  size = Size(geomSize, geomSize),
                  style = Stroke(width = 1.dp.toPx()),
                )
              }

              // Degree tick marks every 5 degrees
              for (deg in 0 until 360 step 5) {
                val isMajor = deg % 30 == 0
                val isMedium = deg % 10 == 0
                val inner =
                  radius *
                    when {
                      isMajor -> 0.85f
                      isMedium -> 0.90f
                      else -> 0.93f
                    }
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
                  color =
                    when {
                      deg == 0 -> errorColor
                      isMajor -> ringColor
                      else -> subtleTickColor
                    },
                  start = start,
                  end = end,
                  strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                  cap = StrokeCap.Round,
                )
              }

              // Numeric degree markers every 30 deg (skipping 0/90/180/270 cardinal letters)
              for (deg in 30 until 360 step 30) {
                if (deg % 90 != 0) {
                  drawDegreeMarker(
                    measurer = textMeasurer,
                    label = "$deg",
                    deg = deg.toDouble(),
                    center = center,
                    dist = radius * 0.76f,
                    color = onSurfaceVariantColor.copy(alpha = 0.75f),
                  )
                }
              }

              // Cardinal labels
              drawCardinal(textMeasurer, "N", 0.0, center, radius * 0.74f, errorColor)
              drawCardinal(textMeasurer, "E", 90.0, center, radius * 0.74f, onSurfaceColor)
              drawCardinal(textMeasurer, "S", 180.0, center, radius * 0.74f, onSurfaceColor)
              drawCardinal(textMeasurer, "W", 270.0, center, radius * 0.74f, onSurfaceColor)

              // Qibla directional arrow + two-tone faceted needle + Kaaba emblem
              rotate(degrees = qiblaBearing, pivot = center) {
                val tipY = center.y - radius * 0.65f
                val baseHalfW = 10.dp.toPx()

                // Left bright gold facet
                val leftFacet =
                  Path().apply {
                    moveTo(center.x, tipY)
                    lineTo(center.x - baseHalfW, center.y)
                    lineTo(center.x, center.y - 8.dp.toPx())
                    close()
                  }
                drawPath(path = leftFacet, color = goldColor)

                // Right deeper facet
                val rightFacet =
                  Path().apply {
                    moveTo(center.x, tipY)
                    lineTo(center.x, center.y - 8.dp.toPx())
                    lineTo(center.x + baseHalfW, center.y)
                    close()
                  }
                drawPath(path = rightFacet, color = goldColor.copy(alpha = 0.72f))

                // Counter-balance tail
                drawLine(
                  color = primaryColor.copy(alpha = 0.55f),
                  start = center,
                  end = Offset(center.x, center.y + radius * 0.34f),
                  strokeWidth = 2.5.dp.toPx(),
                  cap = StrokeCap.Round,
                )

                // Detailed Kaaba emblem at needle tip
                val boxSize = 16.dp.toPx()
                val kaabaTopLeft = Offset(center.x - boxSize / 2f, tipY - boxSize - 6.dp.toPx())
                drawRoundRect(
                  color = kaabaBodyColor,
                  topLeft = kaabaTopLeft,
                  size = Size(boxSize, boxSize),
                  cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx()),
                )
                // Golden Kiswah Hizam band
                drawLine(
                  color = goldColor,
                  start = Offset(kaabaTopLeft.x + 1.dp.toPx(), kaabaTopLeft.y + 4.5.dp.toPx()),
                  end = Offset(kaabaTopLeft.x + boxSize - 1.dp.toPx(), kaabaTopLeft.y + 4.5.dp.toPx()),
                  strokeWidth = 2.dp.toPx(),
                )
                // Miniature golden Kaaba door
                drawRect(
                  color = goldColor,
                  topLeft = Offset(center.x - 2.dp.toPx(), kaabaTopLeft.y + boxSize * 0.48f),
                  size = Size(4.dp.toPx(), boxSize * 0.42f),
                )
              }
            }

            // Center Spirit Bubble Level Ring & Dot
            val levelRingRadius = 15.dp.toPx()
            drawCircle(
              color = surfaceColor.copy(alpha = 0.92f),
              radius = levelRingRadius,
              center = center,
            )
            drawCircle(
              color = if (compass.isLevel) primaryColor.copy(alpha = 0.55f) else goldColor.copy(alpha = 0.7f),
              radius = levelRingRadius,
              center = center,
              style = Stroke(width = 1.5.dp.toPx()),
            )

            val maxBubbleShift = 8.dp.toPx()
            val dx =
              if (compass.hasCompassSensor) {
                (compass.rollDeg / 35f).coerceIn(-1f, 1f) * maxBubbleShift
              } else {
                0f
              }
            val dy =
              if (compass.hasCompassSensor) {
                (compass.pitchDeg / 35f).coerceIn(-1f, 1f) * maxBubbleShift
              } else {
                0f
              }
            drawCircle(
              color = if (compass.isLevel) primaryColor else goldColor,
              radius = 5.dp.toPx(),
              center = Offset(center.x + dx, center.y + dy),
            )
          }
        }
      }

      // Live Telemetry Strip: Qibla Bearing & Current Heading
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          MetricCard(
            label = "Qibla Bearing",
            value = String.format(Locale.US, "%.1f° %s", qiblaBearing, cardinalDirection(uiState.qiblaBearingDeg)),
            highlight = isAligned,
            modifier = Modifier.weight(1f),
          )
          MetricCard(
            label = "Device Heading",
            value =
              if (compass.hasCompassSensor) {
                String.format(
                  Locale.US,
                  "%.1f° %s",
                  compass.trueNorthAzimuthDeg,
                  cardinalDirection(compass.trueNorthAzimuthDeg.toDouble()),
                )
              } else {
                "Static"
              },
            highlight = compass.hasCompassSensor && !isAligned,
            modifier = Modifier.weight(1f).testTag("qibla_device_heading_card"),
          )
        }
      }

      // Distance to Kaaba & Coordinates / Sensor Status
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          MetricCard(
            label = "Distance to Makkah",
            value = String.format(Locale.US, "%,d km", uiState.distanceToMakkahKm.roundToInt()),
            highlight = false,
            modifier = Modifier.weight(1f),
          )
          Surface(
            onClick = { showCalibrationDialog = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border =
              BorderStroke(
                1.dp,
                if (compass.hasMagneticInterference) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.weight(1f).testTag("qibla_calibration_card"),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Compass Accuracy",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (compass.magneticFieldUt > 0.1f) {
                  Text(
                    text = String.format(Locale.US, "%.0f µT", compass.magneticFieldUt),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (compass.hasMagneticInterference) MaterialTheme.colorScheme.error
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier =
                    Modifier.size(8.dp)
                      .clip(CircleShape)
                      .background(
                        when {
                          compass.hasMagneticInterference -> MaterialTheme.colorScheme.error
                          compass.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH ->
                            MaterialTheme.colorScheme.primary
                          compass.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ->
                            goldColor
                          else -> MaterialTheme.colorScheme.error
                        }
                      )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = accuracyLabel,
                  style = TabularTimeStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Calibration & coordinates guidance footer
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .clickable { showCalibrationDialog = true },
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (compass.hasCompassSensor) Icons.Outlined.MyLocation else Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            val sensorNote =
              when {
                !compass.hasCompassSensor ->
                  "No magnetometer detected. Face ${qiblaBearing.roundToInt()}° from True North (${cardinalDirection(uiState.qiblaBearingDeg)})."
                compass.hasMagneticInterference ->
                  "Magnetic interference detected (${compass.magneticFieldUt.roundToInt()} µT vs ${compass.expectedFieldUt.roundToInt()} µT expected). Remove magnetic case/metal or tap to switch sensor mode."
                compass.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                  compass.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ->
                  "Low magnetic accuracy. Tap here to recalibrate or switch to Direct Magnetometer mode."
                else ->
                  "Active: ${compass.sensorSourceLabel}. Tap to recalibrate or switch sensor mode if heading feels off."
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

  if (showCalibrationDialog) {
    AlertDialog(
      onDismissRequest = { showCalibrationDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Outlined.Explore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text("Compass Calibration & Sensor Mode", style = MaterialTheme.typography.titleLarge)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Location: ${uiState.settings.location.displayLabel}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              String.format(
                Locale.US,
                "Verified Accuracy: %s\nMagnetic Field: %.1f µT (Earth expected: %.1f µT)\nActive Sensor: %s\nMagnetic Declination: %s",
                accuracyLabel,
                compass.magneticFieldUt,
                compass.expectedFieldUt,
                compass.sensorSourceLabel,
                declinationText,
              ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = "Sensor Fusion Mode",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )

          com.example.sensor.CompassSensorMode.entries.forEach { mode ->
            val selected = compass.sensorMode == mode
            Surface(
              onClick = { onSelectSensorMode(mode) },
              shape = RoundedCornerShape(12.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surface,
              border =
                BorderStroke(
                  1.dp,
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier = Modifier.fillMaxWidth().testTag("compass_mode_${mode.name.lowercase()}"),
            ) {
              Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                  text = mode.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = mode.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          Text(
            text =
              "If your phone compass points slightly off: switch to Direct Magnetometer above, hold the phone away from metal or magnetic cases, trace a figure-8 in the air 3 times, and tap Recalibrate below.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { onRecalibrateCompass() },
          modifier = Modifier.testTag("qibla_recalibrate_button"),
        ) {
          Text("Recalibrate Sensor")
        }
      },
      confirmButton = {
        TextButton(onClick = { showCalibrationDialog = false }) { Text("Done") }
      },
    )
  }
}

@Composable
private fun MetricCard(
  label: String,
  value: String,
  highlight: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color =
      if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        1.dp,
        if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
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
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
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
      style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color),
    )
  drawText(
    textLayoutResult = result,
    topLeft = Offset(x - result.size.width / 2f, y - result.size.height / 2f),
  )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDegreeMarker(
  measurer: TextMeasurer,
  label: String,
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
      text = label,
      style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium, color = color),
    )
  drawText(
    textLayoutResult = result,
    topLeft = Offset(x - result.size.width / 2f, y - result.size.height / 2f),
  )
}

private fun cardinalDirection(deg: Double): String {
  val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
  return dirs[((deg + 11.25) / 22.5).toInt() % 16]
}

private fun turnInstruction(qiblaDeg: Float, currentDeg: Float): String {
  val diff = ((qiblaDeg - currentDeg + 540f) % 360f) - 180f
  val absDiff = abs(diff).roundToInt()
  return if (diff > 0f) "${absDiff}° right" else "${absDiff}° left"
}
