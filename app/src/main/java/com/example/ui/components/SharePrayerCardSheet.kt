package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.PrayerTimeCalculator
import com.example.model.HadithLanguage
import com.example.model.PrayerType
import com.example.ui.theme.ArabicFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.PlayBadgeBg
import com.example.ui.theme.PlayBlue
import com.example.ui.theme.PlayGreen
import com.example.ui.theme.PlayRed
import com.example.ui.theme.PlayYellow
import com.example.ui.theme.ShareDesiTint
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.fontFamilyForHadith
import com.example.ui.theme.formatArabicUrduMonthAnnotated
import com.example.ui.theme.formatHadithLanguageLabel
import com.example.ui.viewmodel.PrayerUiState
import com.example.util.PrayerCardRenderer
import com.example.util.SavedCustomBackground
import com.example.util.ShareBackgroundOption
import com.example.util.ShareBackgroundStore
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharePrayerCardSheet(
  uiState: PrayerUiState,
  onSelectHadithLanguage: (HadithLanguage) -> Unit,
  onRefreshHadith: () -> Unit,
  onShareResult: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sharePrefs = remember(context) {
    context.getSharedPreferences("prayer_share_card_prefs", android.content.Context.MODE_PRIVATE)
  }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var savedCustomBgs by remember {
    mutableStateOf(ShareBackgroundStore.loadSavedBackgrounds(context))
  }
  var selectedBg by rememberSaveable {
    val savedBgName = sharePrefs.getString("selected_bg", ShareBackgroundOption.GOLDEN_ARCH.name)
    val initialBg =
      ShareBackgroundOption.entries.firstOrNull { it.name == savedBgName }
        ?: ShareBackgroundOption.GOLDEN_ARCH
    mutableStateOf(initialBg)
  }
  var selectedCustomBgId by rememberSaveable {
    val savedCustomId = sharePrefs.getString("selected_custom_bg_id", null)
    val validId =
      if (savedCustomId != null && savedCustomBgs.any { it.id == savedCustomId }) savedCustomId
      else null
    mutableStateOf(validId)
  }
  var backgroundOpacity by rememberSaveable {
    mutableFloatStateOf(sharePrefs.getFloat("bg_opacity", 0.45f).coerceIn(0.05f, 1.0f))
  }
  var isDownloadingWebBg by remember { mutableStateOf(false) }
  var webStatusMessage by remember { mutableStateOf<String?>(null) }

  // Mosque Jamat is disabled by default in Share Card and remembered when toggled
  var includeJamat by rememberSaveable {
    mutableStateOf(sharePrefs.getBoolean("include_jamat", false))
  }
  var includeBikrami by rememberSaveable {
    mutableStateOf(sharePrefs.getBoolean("include_bikrami", true))
  }
  var includeHadith by rememberSaveable {
    mutableStateOf(sharePrefs.getBoolean("include_hadith", true))
  }
  var includeJummahBanner by rememberSaveable(uiState.isFriday) {
    val defaultJummah =
      if (sharePrefs.contains("include_jummah_banner")) {
        sharePrefs.getBoolean("include_jummah_banner", uiState.isFriday)
      } else {
        uiState.isFriday
      }
    mutableStateOf(defaultJummah)
  }

  val activeCustomBg: SavedCustomBackground? =
    remember(selectedCustomBgId, savedCustomBgs) {
      savedCustomBgs.firstOrNull { it.id == selectedCustomBgId }
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val imported =
            withContext(Dispatchers.IO) {
              ShareBackgroundStore.importFromGalleryUri(context, uri)
            }
          if (imported != null) {
            savedCustomBgs = ShareBackgroundStore.loadSavedBackgrounds(context)
            selectedCustomBgId = imported.id
            sharePrefs.edit().putString("selected_custom_bg_id", imported.id).apply()
            webStatusMessage = "Gallery image saved for now & later"
          } else {
            webStatusMessage = "Could not load selected image"
          }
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
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share Prayer Card",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Customize background, opacity & details before sharing",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (includeHadith) {
          IconButton(
            onClick = onRefreshHadith,
            enabled = !uiState.isRefreshingHadith,
            modifier = Modifier.size(48.dp).testTag("share_refresh_hadith_button"),
          ) {
            if (uiState.isRefreshingHadith) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "Refresh daily Hadith",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      // Live WYSIWYG Preview Card
      ShareCardLivePreview(
        uiState = uiState,
        background = selectedBg,
        customBackgroundFilePath = activeCustomBg?.filePath,
        backgroundOpacity = backgroundOpacity,
        includeJamat = includeJamat,
        includeBikrami = includeBikrami,
        includeHadith = includeHadith,
        includeJummahBanner = includeJummahBanner,
      )

      // Background Image Selector (Gallery picker + Saved Custom/Web Images + 7 Built-in Images)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Select Background",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              label = { Text("Gallery", style = MaterialTheme.typography.labelMedium) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.AddPhotoAlternate,
                  contentDescription = "Pick image from gallery",
                  modifier = Modifier.size(16.dp),
                )
              },
              modifier = Modifier.testTag("share_pick_gallery_button"),
            )
            AssistChip(
              onClick = {
                if (!isDownloadingWebBg) {
                  isDownloadingWebBg = true
                  webStatusMessage = "Fetching Islamic web background..."
                  scope.launch {
                    val downloaded =
                      withContext(Dispatchers.IO) {
                        ShareBackgroundStore.downloadRandomWebBackground(context)
                      }
                    isDownloadingWebBg = false
                    if (downloaded != null) {
                      savedCustomBgs = ShareBackgroundStore.loadSavedBackgrounds(context)
                      selectedCustomBgId = downloaded.id
                      sharePrefs.edit().putString("selected_custom_bg_id", downloaded.id).apply()
                      webStatusMessage = "${downloaded.title} saved for reuse"
                    } else {
                      webStatusMessage = "Offline — choose a saved or built-in Islamic image"
                    }
                  }
                }
              },
              label = {
                Text(
                  text = if (isDownloadingWebBg) "Loading..." else "Islamic Web",
                  style = MaterialTheme.typography.labelMedium,
                )
              },
              leadingIcon = {
                if (isDownloadingWebBg) {
                  CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                  Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = "Fetch Islamic web background image",
                    modifier = Modifier.size(16.dp),
                  )
                }
              },
              modifier = Modifier.testTag("share_fetch_web_bg_button"),
            )
          }
        }

        if (webStatusMessage != null) {
          Text(
            text = webStatusMessage!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
        ) {
          // 1. Saved Gallery & Downloaded Web Images (saved for later reuse)
          items(savedCustomBgs, key = { it.id }) { customBg ->
            val isSelected = selectedCustomBgId == customBg.id
            val thumbBitmap = rememberFileImageBitmap(customBg.filePath)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.width(78.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    selectedCustomBgId = customBg.id
                    sharePrefs.edit().putString("selected_custom_bg_id", customBg.id).apply()
                  }
                  .testTag("share_saved_bg_${customBg.id}"),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                border =
                  BorderStroke(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                  ),
                modifier = Modifier.size(width = 78.dp, height = 96.dp),
              ) {
                Box(modifier = Modifier.fillMaxSize()) {
                  if (thumbBitmap != null) {
                    Image(
                      bitmap = thumbBitmap,
                      contentDescription = customBg.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  // Delete button in top-left to remove saved image if desired
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable {
                          val updated = ShareBackgroundStore.removeSavedBackground(context, customBg.id)
                          savedCustomBgs = updated
                          if (selectedCustomBgId == customBg.id) {
                            selectedCustomBgId = null
                            sharePrefs.edit().remove("selected_custom_bg_id").apply()
                          }
                        },
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Remove saved background",
                      tint = Color.White,
                      modifier = Modifier.size(12.dp),
                    )
                  }
                  if (isSelected) {
                    Box(
                      modifier =
                        Modifier.align(Alignment.TopEnd)
                          .padding(5.dp)
                          .size(20.dp)
                          .clip(RoundedCornerShape(50))
                          .background(MaterialTheme.colorScheme.primary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected background",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                      )
                    }
                  }
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = customBg.title,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // 2. Built-in 7 Sanctuary Backgrounds
          items(ShareBackgroundOption.entries) { option ->
            val isSelected = selectedCustomBgId == null && option == selectedBg
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.width(78.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    selectedCustomBgId = null
                    selectedBg = option
                    sharePrefs
                      .edit()
                      .remove("selected_custom_bg_id")
                      .putString("selected_bg", option.name)
                      .apply()
                  }
                  .testTag("share_bg_${option.name.lowercase()}"),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                border =
                  BorderStroke(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                  ),
                modifier = Modifier.size(width = 78.dp, height = 96.dp),
              ) {
                Box(modifier = Modifier.fillMaxSize()) {
                  Image(
                    painter = painterResource(id = option.drawableRes),
                    contentDescription = option.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                  if (isSelected) {
                    Box(
                      modifier =
                        Modifier.align(Alignment.TopEnd)
                          .padding(5.dp)
                          .size(20.dp)
                          .clip(RoundedCornerShape(50))
                          .background(MaterialTheme.colorScheme.primary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected background",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                      )
                    }
                  }
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = option.title,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Curated Web Backgrounds Row (downloads & saves for offline reuse)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ShareBackgroundStore.curatedWebBackgrounds.forEach { preset ->
            val isPresetSelected = selectedCustomBgId == preset.id
            FilterChip(
              selected = isPresetSelected,
              onClick = {
                val existing = savedCustomBgs.firstOrNull { it.id == preset.id }
                if (existing != null) {
                  selectedCustomBgId = existing.id
                  sharePrefs.edit().putString("selected_custom_bg_id", existing.id).apply()
                } else if (!isDownloadingWebBg) {
                  isDownloadingWebBg = true
                  webStatusMessage = "Downloading ${preset.title}..."
                  scope.launch {
                    val downloaded =
                      withContext(Dispatchers.IO) {
                        ShareBackgroundStore.downloadCuratedWebBackground(context, preset)
                      }
                    isDownloadingWebBg = false
                    if (downloaded != null) {
                      savedCustomBgs = ShareBackgroundStore.loadSavedBackgrounds(context)
                      selectedCustomBgId = downloaded.id
                      sharePrefs.edit().putString("selected_custom_bg_id", downloaded.id).apply()
                      webStatusMessage = "${preset.title} saved for future use"
                    } else {
                      webStatusMessage = "Could not download ${preset.title} (check connection)"
                    }
                  }
                }
              },
              leadingIcon = {
                Icon(
                  imageVector =
                    if (savedCustomBgs.any { it.id == preset.id }) Icons.Filled.Check
                    else Icons.Filled.CloudDownload,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp),
                )
              },
              label = { Text(preset.title, style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier.testTag("share_web_preset_${preset.id}"),
            )
          }
        }
      }

      // Background Opacity Adjuster
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Background Opacity",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${(backgroundOpacity * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = backgroundOpacity,
            onValueChange = { value ->
              backgroundOpacity = value
              sharePrefs.edit().putFloat("bg_opacity", value).apply()
            },
            valueRange = 0.05f..1.0f,
            modifier = Modifier.fillMaxWidth().testTag("share_bg_opacity_slider"),
          )
        }
      }

      // Inclusion Options
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = includeJamat,
          onClick = {
            val updated = !includeJamat
            includeJamat = updated
            sharePrefs.edit().putBoolean("include_jamat", updated).apply()
          },
          label = { Text("Mosque Jamat") },
          modifier = Modifier.testTag("share_toggle_jamat"),
        )
        FilterChip(
          selected = includeBikrami,
          onClick = {
            val updated = !includeBikrami
            includeBikrami = updated
            sharePrefs.edit().putBoolean("include_bikrami", updated).apply()
          },
          label = { Text("Desi (Bikrami)") },
          modifier = Modifier.testTag("share_toggle_bikrami"),
        )
        FilterChip(
          selected = includeHadith,
          onClick = {
            val updated = !includeHadith
            includeHadith = updated
            sharePrefs.edit().putBoolean("include_hadith", updated).apply()
          },
          label = { Text("Daily Hadith") },
          modifier = Modifier.testTag("share_toggle_hadith"),
        )
        FilterChip(
          selected = includeJummahBanner,
          onClick = {
            val updated = !includeJummahBanner
            includeJummahBanner = updated
            sharePrefs.edit().putBoolean("include_jummah_banner", updated).apply()
          },
          label = { Text("Jumu'ah Mubarak") },
          modifier = Modifier.testTag("share_toggle_jummah_banner"),
        )
      }

      if (includeHadith) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Hadith Language",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              onClick = onRefreshHadith,
              enabled = !uiState.isRefreshingHadith,
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.secondaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.testTag("share_change_hadith_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = "Change to another Hadith",
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Change Hadith",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            HadithLanguage.entries.forEach { lang ->
              FilterChip(
                selected = uiState.settings.hadithLanguage == lang,
                onClick = { onSelectHadithLanguage(lang) },
                label = { Text(text = formatHadithLanguageLabel(lang), maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("share_hadith_lang_${lang.code}"),
              )
            }
          }
        }
      }

      Button(
        onClick = {
          val ok =
            PrayerCardRenderer.sharePrayerCard(
              context = context,
              uiState = uiState,
              background = selectedBg,
              includeJamat = includeJamat,
              includeBikrami = includeBikrami,
              includeHadith = includeHadith,
              includeJummahBanner = includeJummahBanner,
              customBackgroundFilePath = activeCustomBg?.filePath,
              backgroundOpacity = backgroundOpacity,
            )
          onShareResult(ok)
          if (ok) onDismiss()
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("share_card_confirm_button"),
      ) {
        Icon(imageVector = Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Share Prayer Times Image", style = MaterialTheme.typography.titleSmall)
      }
    }
  }
}

@Composable
private fun rememberFileImageBitmap(filePath: String?): ImageBitmap? {
  return remember(filePath) {
    if (filePath.isNullOrBlank()) {
      null
    } else {
      try {
        val file = File(filePath)
        if (file.exists()) {
          BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        } else {
          null
        }
      } catch (_: Throwable) {
        null
      }
    }
  }
}

@Composable
private fun ShareCardLivePreview(
  uiState: PrayerUiState,
  background: ShareBackgroundOption,
  customBackgroundFilePath: String?,
  backgroundOpacity: Float,
  includeJamat: Boolean,
  includeBikrami: Boolean,
  includeHadith: Boolean,
  includeJummahBanner: Boolean,
) {
  val sanctuaryColors = LocalSanctuaryColors.current
  val schedule = uiState.todaySchedule
  val settings = uiState.settings
  val gold = sanctuaryColors.goldAccent
  val customBitmap = rememberFileImageBitmap(customBackgroundFilePath)
  val clampedOpacity = backgroundOpacity.coerceIn(0.05f, 1.0f)
  val overlayFactor = (1.0f - clampedOpacity * 0.72f).coerceIn(0.18f, 0.96f)

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = Color(0xFF071614),
    border = BorderStroke(1.dp, gold.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("share_card_preview"),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      if (customBitmap != null) {
        Image(
          bitmap = customBitmap,
          contentDescription = "Custom background",
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize().alpha(clampedOpacity),
        )
      } else {
        Image(
          painter = painterResource(id = background.drawableRes),
          contentDescription = background.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.matchParentSize().alpha(clampedOpacity),
        )
      }
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color(0xFF081614).copy(alpha = (0.82f * overlayFactor).coerceIn(0.10f, 0.95f)),
                    Color(0xFF050E0D).copy(alpha = (0.95f * overlayFactor).coerceIn(0.20f, 0.98f)),
                  )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // City pill & method
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
          ) {
            Text(
              text = settings.location.displayLabel,
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Text(
            text = settings.calculationMethod.shortName.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
          )
        }

        // Jummah Mubarak Banner (automatically enabled on Fridays)
        if (includeJummahBanner) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = gold.copy(alpha = 0.18f),
            border = BorderStroke(1.2.dp, gold.copy(alpha = 0.78f)),
            modifier = Modifier.fillMaxWidth().testTag("share_jummah_mubarak_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "✦ JUMU'AH MUBARAK ✦",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = gold,
              )
              val arUrGreeting =
                buildAnnotatedString {
                  withStyle(SpanStyle(fontFamily = ArabicFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold)) {
                    append("جمعة مباركة")
                  }
                  append(" · ")
                  withStyle(SpanStyle(fontFamily = UrduFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)) {
                    append("جمعہ مبارک")
                  }
                }
              Text(
                text = arUrGreeting,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 22.sp),
              )
            }
          }
        }

        // Hijri, Gregorian, and Bikrami (Desi) Dates
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          val hijriLine =
            buildAnnotatedString {
              append(uiState.todayHijriDisplay.ifBlank { schedule?.hijriDateText ?: "" })
              if (uiState.todayHijriArabicMonth.isNotBlank()) {
                append(" · ")
                append(formatArabicUrduMonthAnnotated(uiState.todayHijriArabicMonth))
              }
            }
          Text(
            text = hijriLine,
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = 26.sp),
            fontWeight = FontWeight.Bold,
            color = gold,
          )
          Text(
            text = uiState.gregorianDateText,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.88f),
          )
          if (includeBikrami && uiState.todayBikramiDisplay.isNotBlank()) {
            val desiAnnotated =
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
              text = desiAnnotated,
              style = MaterialTheme.typography.labelMedium.copy(lineHeight = 24.sp),
              color = ShareDesiTint,
            )
          }
        }

        // Compact Prayer Schedule Card (clean uniform schedule without next-salah highlight bar)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color.Black.copy(alpha = 0.36f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (includeJamat) {
              Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text(
                  text = "PRAYER",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  color = Color.White.copy(alpha = 0.65f),
                  modifier = Modifier.weight(1.3f),
                )
                Text(
                  text = "BEGINS",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  color = Color.White.copy(alpha = 0.65f),
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "JAMAT",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  color = gold,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
              }
            }

            PrayerType.entries.forEachIndexed { idx, prayer ->
              val isFridayJumuah = (uiState.isFriday || includeJummahBanner) && prayer == PrayerType.DHUHR
              val timeStr =
                schedule?.let {
                  PrayerTimeCalculator.formatMinutes(it.minutesFor(prayer), settings.use24HourFormat)
                } ?: "--:--"
              val jamatStr =
                if (includeJamat && prayer.isObligatory && schedule != null) {
                  val jConfig =
                    if (isFridayJumuah) settings.jumuahJamatConfig else settings.jamatFor(prayer)
                  PrayerTimeCalculator.formatMinutes(
                    PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, jConfig),
                    settings.use24HourFormat,
                  )
                } else {
                  "—"
                }

              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val prayerLabel =
                  buildAnnotatedString {
                    append(if (isFridayJumuah) "Jumu'ah" else prayer.displayName)
                    append("  ")
                    withStyle(SpanStyle(fontFamily = ArabicFontFamily, fontSize = 13.sp)) {
                      append(if (isFridayJumuah) "الجمعة" else prayer.arabicName)
                    }
                  }
                Text(
                  text = prayerLabel,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1.3f),
                )
                Text(
                  text = timeStr,
                  style = TabularTimeStyle.copy(fontSize = 12.sp),
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
                if (includeJamat) {
                  Text(
                    text = jamatStr,
                    style = TabularTimeStyle.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = gold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
              if (idx < PrayerType.entries.lastIndex || (includeJamat && !uiState.isFriday && !includeJummahBanner)) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
              }
            }

            // On non-Friday days when Mosque Jamat is shown and Jummah Banner is off, also show Jumu'ah timing row
            if (includeJamat && !uiState.isFriday && !includeJummahBanner) {
              val jumuahStartStr =
                schedule?.let {
                  PrayerTimeCalculator.formatMinutes(it.minutesFor(PrayerType.DHUHR), settings.use24HourFormat)
                } ?: "--:--"
              val jumuahJamatStr =
                schedule?.let {
                  PrayerTimeCalculator.formatMinutes(
                    PrayerTimeCalculator.jamatMinutesFor(it, PrayerType.DHUHR, settings.jumuahJamatConfig),
                    settings.use24HourFormat,
                  )
                } ?: "--:--"
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val jumuahLabel =
                  buildAnnotatedString {
                    append("Jumu'ah  ")
                    withStyle(SpanStyle(fontFamily = ArabicFontFamily, fontSize = 13.sp)) {
                      append("الجمعة")
                    }
                  }
                Text(
                  text = jumuahLabel,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = gold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1.3f),
                )
                Text(
                  text = jumuahStartStr,
                  style = TabularTimeStyle.copy(fontSize = 12.sp),
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White.copy(alpha = 0.85f),
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = jumuahJamatStr,
                  style = TabularTimeStyle.copy(fontSize = 12.sp),
                  fontWeight = FontWeight.Bold,
                  color = gold,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        // Daily Hadith Box
        if (includeHadith) {
          val hadith = uiState.dailyHadith
          val isRtl = hadith.language.isRtl
          val hadithFont = fontFamilyForHadith(hadith.language)
          val hadithLineHeight =
            when {
              hadith.language.usesNastaliq -> 26.sp
              hadith.language == HadithLanguage.ARABIC -> 23.sp
              else -> 18.sp
            }
          val paragraphTextDir =
            if (isRtl) androidx.compose.ui.text.style.TextDirection.Rtl
            else androidx.compose.ui.text.style.TextDirection.Ltr

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.34f),
            border = BorderStroke(1.dp, gold.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (isRtl) {
                  Text(
                    text = hadith.reference,
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = hadithFont ?: MaterialTheme.typography.labelSmall.fontFamily,
                        fontSize = 11.sp,
                        lineHeight = 20.sp,
                        textDirection = paragraphTextDir,
                      ),
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Left,
                  )
                  Text(
                    text = hadith.language.sectionTitle,
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = hadithFont ?: MaterialTheme.typography.labelSmall.fontFamily,
                        fontSize = 12.sp,
                        lineHeight = 22.sp,
                        textDirection = paragraphTextDir,
                      ),
                    fontWeight = FontWeight.Bold,
                    color = gold,
                    textAlign = TextAlign.Right,
                  )
                } else {
                  Text(
                    text = hadith.language.sectionTitle,
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = hadithFont ?: MaterialTheme.typography.labelSmall.fontFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        textDirection = paragraphTextDir,
                      ),
                    fontWeight = FontWeight.Bold,
                    color = gold,
                    textAlign = TextAlign.Left,
                  )
                  Text(
                    text = hadith.reference,
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontFamily = hadithFont ?: MaterialTheme.typography.labelSmall.fontFamily,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        textDirection = paragraphTextDir,
                      ),
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Right,
                  )
                }
              }
              Text(
                text = if (isRtl) hadith.text else "“${hadith.text}”",
                style =
                  MaterialTheme.typography.bodySmall.copy(
                    fontFamily = hadithFont ?: MaterialTheme.typography.bodySmall.fontFamily,
                    fontSize = if (isRtl) 13.sp else 12.sp,
                    lineHeight = hadithLineHeight,
                    textDirection = paragraphTextDir,
                    fontStyle =
                      if (isRtl || hadith.language == HadithLanguage.HINDI) FontStyle.Normal
                      else FontStyle.Italic,
                  ),
                color = Color.White.copy(alpha = 0.94f),
                textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        // Footer: App Logo + App Name + Google Play Store Icon Badge
        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, gold.copy(alpha = 0.65f)),
              modifier = Modifier.size(36.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.prayer_app_icon_fg_1795572859891),
                contentDescription = stringResource(id = R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
              )
              Text(
                text = "Salah · Qibla · Hijri & Desi",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          // Play Store Badge Preview
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = PlayBadgeBg,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PlayStoreVectorTriangle(modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Column {
                Text(
                  text = "GET IT ON",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                  color = Color.White.copy(alpha = 0.8f),
                )
                Text(
                  text = "Google Play",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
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
private fun PlayStoreVectorTriangle(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val midY = h / 2f

    drawPath(
      path =
        Path().apply {
          moveTo(0f, h * 0.05f)
          lineTo(0f, h * 0.95f)
          lineTo(w * 0.56f, midY)
          close()
        },
      color = PlayBlue,
    )
    drawPath(
      path =
        Path().apply {
          moveTo(0f, h * 0.05f)
          lineTo(w * 0.72f, midY - h * 0.16f)
          lineTo(w * 0.56f, midY)
          close()
        },
      color = PlayGreen,
    )
    drawPath(
      path =
        Path().apply {
          moveTo(0f, h * 0.95f)
          lineTo(w * 0.56f, midY)
          lineTo(w * 0.72f, midY + h * 0.16f)
          close()
        },
      color = PlayRed,
    )
    drawPath(
      path =
        Path().apply {
          moveTo(w * 0.56f, midY)
          lineTo(w * 0.72f, midY - h * 0.16f)
          lineTo(w, midY)
          lineTo(w * 0.72f, midY + h * 0.16f)
          close()
        },
      color = PlayYellow,
    )
  }
}
