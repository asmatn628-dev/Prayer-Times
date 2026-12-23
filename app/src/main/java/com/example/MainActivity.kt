package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.RemoteVersionConfigHelper
import com.example.domain.LocationMethodResolver
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.ui.components.HijriAdjustmentDialog
import com.example.ui.components.IshraqReminderEditorSheet
import com.example.ui.components.JamatEditorSheet
import com.example.ui.components.LocationPickerSheet
import com.example.ui.components.MosqueJamatOverviewSheet
import com.example.ui.components.PrayerAlertEditorSheet
import com.example.ui.components.PrayerEndReminderEditorSheet
import com.example.ui.components.SharePrayerCardSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.QiblaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasbeehScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.PrayerTimesTheme
import com.example.ui.viewmodel.PrayerViewModel

const val ROUTE_TODAY = "today"
const val ROUTE_QIBLA = "qibla"
const val ROUTE_TASBEEH = "tasbeeh"
const val ROUTE_CALENDAR = "calendar"
const val ROUTE_SETTINGS = "settings"

private data class NavTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val APP_TABS =
  listOf(
    NavTab(ROUTE_TODAY, "Today", Icons.Filled.Schedule, Icons.Outlined.Schedule, "nav_today"),
    NavTab(ROUTE_QIBLA, "Qibla", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_qibla"),
    NavTab(ROUTE_TASBEEH, "Tasbeeh", Icons.Filled.Spa, Icons.Outlined.Spa, "nav_tasbeeh"),
    NavTab(
      ROUTE_CALENDAR,
      "Calendar",
      Icons.Filled.CalendarMonth,
      Icons.Outlined.CalendarMonth,
      "nav_calendar",
    ),
    NavTab(
      ROUTE_SETTINGS,
      "Settings",
      Icons.Filled.Settings,
      Icons.Outlined.Settings,
      "nav_settings",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: PrayerViewModel = viewModel()
      PrayerTimesRoot(viewModel = viewModel)
    }
  }
}

@Composable
fun PrayerTimesRoot(viewModel: PrayerViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_TODAY
  val snackbarHostState = remember { SnackbarHostState() }

  var showLocationPicker by rememberSaveable { mutableStateOf(false) }
  var showMosqueJamatOverview by rememberSaveable { mutableStateOf(false) }
  var showHijriAdjustDialog by rememberSaveable { mutableStateOf(false) }
  var showShareCardSheet by rememberSaveable { mutableStateOf(false) }
  var editingPrayerJamat by rememberSaveable { mutableStateOf<PrayerType?>(null) }
  var editingJumuahJamat by rememberSaveable { mutableStateOf(false) }
  var editingPrayerAlert by rememberSaveable { mutableStateOf<PrayerType?>(null) }
  var editingPrayerEndReminder by rememberSaveable { mutableStateOf<PrayerType?>(null) }
  var editingIshraqReminder by rememberSaveable { mutableStateOf(false) }
  var pendingEnablePersistentPanel by remember { mutableStateOf(false) }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      val granted =
        result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        viewModel.refreshGpsLocation()
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted && pendingEnablePersistentPanel) {
        viewModel.setPersistentPanelEnabled(true)
      }
      pendingEnablePersistentPanel = false
    }

  // Request GPS once on first launch if no GPS update recorded yet and permission is already granted
  LaunchedEffect(Unit) {
    if (viewModel.hasLocationPermission() && uiState.settings.location.updatedAtMillis == 0L) {
      viewModel.refreshGpsLocation()
    }
  }

  LaunchedEffect(uiState.locationMessage) {
    val msg = uiState.locationMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearLocationMessage()
    }
  }

  LaunchedEffect(uiState.updateCheckMessage) {
    val msg = uiState.updateCheckMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearUpdateCheckMessage()
    }
  }

  fun handleRefreshGps() {
    if (viewModel.hasLocationPermission()) {
      viewModel.refreshGpsLocation()
    } else {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_COARSE_LOCATION,
          Manifest.permission.ACCESS_FINE_LOCATION,
        )
      )
    }
  }

  fun handleTogglePersistentPanel(enabled: Boolean) {
    if (!enabled) {
      viewModel.setPersistentPanelEnabled(false)
      return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
      pendingEnablePersistentPanel = true
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      viewModel.setPersistentPanelEnabled(true)
    }
  }

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_START) {
        viewModel.checkRemoteVersionOnAppOpen()
      } else if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshExactAlarmStatusAndSync()
        viewModel.refreshHijriIfOffline()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun handleRequestExactAlarmPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val intent =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
          data = Uri.parse("package:${context.packageName}")
        }
      try {
        context.startActivity(intent)
      } catch (_: Throwable) {
        try {
          context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.parse("package:${context.packageName}")
            }
          )
        } catch (_: Throwable) {
          // Ignore if settings cannot be opened
        }
      }
    }
  }

  fun handleOpenAlertEditor(prayer: PrayerType) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    editingPrayerAlert = prayer
  }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  PrayerTimesTheme(themeMode = uiState.settings.themeMode) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 680.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (!useRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 2.dp,
            ) {
              APP_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = { Text(tab.label) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxHeight(),
            ) {
              APP_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = { Text(tab.label) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }

          NavHost(
            navController = navController,
            startDestination = ROUTE_TODAY,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          ) {
            composable(ROUTE_TODAY) {
              TodayScreen(
                uiState = uiState,
                onOpenLocationPicker = { showLocationPicker = true },
                onRefreshGps = ::handleRefreshGps,
                onTogglePersistentPanel = ::handleTogglePersistentPanel,
                onOpenMosqueJamatOverview = { showMosqueJamatOverview = true },
                onOpenHijriAdjust = { showHijriAdjustDialog = true },
                onOpenShareCard = { showShareCardSheet = true },
                onEditPrayerJamat = { prayer -> editingPrayerJamat = prayer },
                onEditPrayerAlert = ::handleOpenAlertEditor,
                onTogglePrayerAlert = { prayer ->
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  viewModel.togglePrayerAlertEnabled(prayer)
                },
                onSelectHadithLanguage = viewModel::setHadithLanguage,
                onRefreshHadith = { viewModel.refreshDailyHadithFromWeb(forceAlternate = true) },
                onEditJumuahJamat = { editingJumuahJamat = true },
                onRequestExactAlarmPermission = ::handleRequestExactAlarmPermission,
              )
            }
            composable(ROUTE_QIBLA) {
              QiblaScreen(
                uiState = uiState,
                onOpenLocationPicker = { showLocationPicker = true },
                onSelectSensorMode = viewModel::setCompassSensorMode,
                onRecalibrateCompass = viewModel::recalibrateCompass,
              )
            }
            composable(ROUTE_TASBEEH) {
              TasbeehScreen(
                uiState = uiState,
                onIncrement = viewModel::incrementTasbeeh,
                onResetCycle = viewModel::resetTasbeehCycle,
                onSelectPhrase = viewModel::selectTasbeehPhrase,
                onSetTarget = viewModel::setTasbeehTarget,
                onToggleHaptic = viewModel::setTasbeehHapticEnabled,
              )
            }
            composable(ROUTE_CALENDAR) {
              CalendarScreen(
                uiState = uiState,
                onShiftMonth = viewModel::shiftCalendarMonth,
                onSelectDay = viewModel::selectCalendarDay,
                onJumpToday = viewModel::jumpCalendarToToday,
              )
            }
            composable(ROUTE_SETTINGS) {
              SettingsScreen(
                uiState = uiState,
                onOpenLocationPicker = { showLocationPicker = true },
                onThemeModeChange = viewModel::setThemeMode,
                onUse24HourChange = viewModel::setUse24HourFormat,
                onAutoSelectMethodChange = viewModel::setAutoSelectMethodByLocation,
                onCalculationMethodChange = viewModel::setCalculationMethod,
                onAsrMethodChange = viewModel::setAsrMethod,
                onHighLatMethodChange = viewModel::setHighLatitudeMethod,
                onAutoHijriChange = viewModel::setAutoHijriByLocation,
                onHijriDayOffsetChange = viewModel::setHijriDayOffset,
                onHadithLanguageChange = viewModel::setHadithLanguage,
                onPersistentPanelChange = ::handleTogglePersistentPanel,
                onShowJamatChange = viewModel::setShowJamatTimings,
                onEditPrayerJamat = { prayer -> editingPrayerJamat = prayer },
                onEditPrayerAlert = ::handleOpenAlertEditor,
                onTogglePrayerEndReminder = { prayer ->
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !uiState.settings.endReminderFor(prayer).enabled &&
                    !viewModel.hasNotificationPermission()
                  ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  viewModel.togglePrayerEndReminderEnabled(prayer)
                },
                onEditPrayerEndReminder = { prayer ->
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  editingPrayerEndReminder = prayer
                },
                onResetEndRemindersDefaults = viewModel::resetAllEndRemindersToDefaults,
                onToggleIshraqReminder = { enabled ->
                  if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  viewModel.updateIshraqReminder(enabled, uiState.settings.ishraqReminderSound)
                },
                onEditIshraqReminder = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                  editingIshraqReminder = true
                },
                onEditJumuahJamat = { editingJumuahJamat = true },
                onRequestExactAlarmPermission = ::handleRequestExactAlarmPermission,
                onCheckForUpdates = viewModel::checkForUpdatesManually,
              )
            }
          }
        }
      }
    }

    if (showLocationPicker) {
      LocationPickerSheet(
        currentLocation = uiState.settings.location,
        isFetchingGps = uiState.isFetchingGps,
        onUseGpsClick = ::handleRefreshGps,
        onSelectCity = viewModel::selectOfflineCity,
        onSaveManualCoords = viewModel::saveManualCoordinates,
        onDismiss = { showLocationPicker = false },
      )
    }

    if (showHijriAdjustDialog) {
      val pkAnchorNote =
        uiState.pakistanHijriAnchor?.let { anchor ->
          if (uiState.settings.autoHijriByLocation &&
            LocationMethodResolver.isPakistanLocation(uiState.settings.location)
          ) {
            val monthLabel =
              anchor.hijriMonthName.ifBlank { "Month ${anchor.hijriMonth}" }
            "Pakistan anchor: ${anchor.hijriDay} $monthLabel ${anchor.hijriYear} AH starts ${anchor.gregorianStartDate}"
          } else {
            null
          }
        }
      HijriAdjustmentDialog(
        settings = uiState.settings,
        currentHijriDisplay = uiState.todayHijriDisplay,
        onSelectAuto = { viewModel.setAutoHijriByLocation(true) },
        onSelectManualOffset = viewModel::setHijriDayOffset,
        onDismiss = { showHijriAdjustDialog = false },
        isAfterMaghrib = uiState.isAfterMaghrib,
        isHijriFromWeb = uiState.isHijriFromWeb,
        isRefreshingHijri = uiState.isRefreshingHijri,
        onRefreshHijri = { viewModel.refreshTodayHijriFromWeb(forceRefresh = true) },
        pakistanAnchorNote = pkAnchorNote,
      )
    }

    if (showMosqueJamatOverview) {
      MosqueJamatOverviewSheet(
        settings = uiState.settings,
        schedule = uiState.todaySchedule,
        nowMillis = uiState.nowEpochMillis,
        onToggleShowJamat = viewModel::setShowJamatTimings,
        onEditPrayerJamat = { prayer -> editingPrayerJamat = prayer },
        onResetAllDefaults = viewModel::resetAllJamatDefaults,
        onDismiss = { showMosqueJamatOverview = false },
        onEditJumuahJamat = { editingJumuahJamat = true },
      )
    }

    val jamatPrayerToEdit = editingPrayerJamat
    if (jamatPrayerToEdit != null) {
      JamatEditorSheet(
        prayerType = jamatPrayerToEdit,
        config = uiState.settings.jamatFor(jamatPrayerToEdit),
        schedule = uiState.todaySchedule,
        use24HourFormat = uiState.settings.use24HourFormat,
        onConfigChanged = { updated -> viewModel.updateJamatConfig(jamatPrayerToEdit, updated) },
        onResetDefault = {
          viewModel.updateJamatConfig(
            jamatPrayerToEdit,
            PrayerSettings.defaultJamatFor(jamatPrayerToEdit),
          )
        },
        onDismiss = { editingPrayerJamat = null },
      )
    }

    if (editingJumuahJamat) {
      JamatEditorSheet(
        prayerType = PrayerType.DHUHR,
        config = uiState.settings.jumuahJamatConfig,
        schedule = uiState.todaySchedule,
        use24HourFormat = uiState.settings.use24HourFormat,
        onConfigChanged = { updated -> viewModel.updateJumuahJamatConfig(updated) },
        onResetDefault = {
          viewModel.updateJumuahJamatConfig(PrayerSettings.defaultJumuahJamat())
        },
        onDismiss = { editingJumuahJamat = false },
        customTitle = "Jumu'ah (Friday) Jamat",
      )
    }

    val prayerToEdit = editingPrayerAlert
    if (prayerToEdit != null) {
      PrayerAlertEditorSheet(
        prayerType = prayerToEdit,
        config = uiState.settings.alertFor(prayerToEdit),
        previewingSound = uiState.previewingSound,
        onConfigChanged = { updated -> viewModel.updatePrayerAlert(prayerToEdit, updated) },
        onPreviewSound = viewModel::previewSound,
        onStopPreview = viewModel::stopSoundPreview,
        onSendTestNotification = { viewModel.sendTestNotification(prayerToEdit) },
        onDismiss = { editingPrayerAlert = null },
      )
    }

    val endPrayerToEdit = editingPrayerEndReminder
    if (endPrayerToEdit != null) {
      val endCfg = uiState.settings.endReminderFor(endPrayerToEdit)
      val ishaHanafiEnd = endPrayerToEdit == PrayerType.ISHA && endCfg.ishaHanafiEnd
      val endTimeText =
        uiState.todaySchedule?.let { sched ->
          val tz = java.util.TimeZone.getTimeZone(uiState.settings.location.timeZoneId)
          if (endPrayerToEdit == PrayerType.ISHA) {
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
              PrayerTimeCalculator.formatEpochTime(epoch, tz, uiState.settings.use24HourFormat)
            }
          } else {
            PrayerTimeCalculator.endMinutesFor(
              schedule = sched,
              prayer = endPrayerToEdit,
              nextDaySchedule = uiState.tomorrowSchedule,
              ishaHanafiEnd = false,
            )?.let { mins ->
              PrayerTimeCalculator.formatMinutes(mins, uiState.settings.use24HourFormat)
            }
          }
        }
      PrayerEndReminderEditorSheet(
        prayerType = endPrayerToEdit,
        config = endCfg,
        endTimeText = endTimeText,
        previewingSound = uiState.previewingSound,
        onConfigChanged = { updated -> viewModel.updatePrayerEndReminder(endPrayerToEdit, updated) },
        onPreviewSound = viewModel::previewSound,
        onStopPreview = viewModel::stopSoundPreview,
        onSendTestNotification = { viewModel.sendTestPrayerEndNotification(endPrayerToEdit) },
        onResetDefault = {
          viewModel.updatePrayerEndReminder(
            endPrayerToEdit,
            PrayerSettings.defaultEndReminderFor(endPrayerToEdit),
          )
        },
        onDismiss = { editingPrayerEndReminder = null },
      )
    }

    if (editingIshraqReminder) {
      val ishraqTimeText =
        uiState.todaySchedule?.let { sched ->
          PrayerTimeCalculator.formatMinutes(
            sched.sunriseMinutes + 20.0,
            uiState.settings.use24HourFormat,
          )
        }
      IshraqReminderEditorSheet(
        enabled = uiState.settings.ishraqReminderEnabled,
        sound = uiState.settings.ishraqReminderSound,
        ishraqTimeText = ishraqTimeText,
        cityName = uiState.settings.location.cityName,
        previewingSound = uiState.previewingSound,
        onChanged = { en, snd -> viewModel.updateIshraqReminder(en, snd) },
        onPreviewSound = viewModel::previewSound,
        onStopPreview = viewModel::stopSoundPreview,
        onSendTestNotification = viewModel::sendTestIshraqNotification,
        onDismiss = { editingIshraqReminder = false },
      )
    }

    if (showShareCardSheet) {
      SharePrayerCardSheet(
        uiState = uiState,
        onSelectHadithLanguage = viewModel::setHadithLanguage,
        onRefreshHadith = { viewModel.refreshDailyHadithFromWeb(forceAlternate = true) },
        onShareResult = { ok ->
          if (!ok) {
            viewModel.clearLocationMessage()
          }
        },
        onDismiss = { showShareCardSheet = false },
      )
    }

    val pendingUpdate = uiState.availableUpdate
    if (uiState.showUpdateDialog && pendingUpdate != null) {
      UpdateAvailableDialog(
        update = pendingUpdate,
        installedVersion = BuildConfig.VERSION_NAME,
        installedBuild = BuildConfig.VERSION_CODE,
        onOpenPlayStore = {
          RemoteVersionConfigHelper.openPlayStore(context, pendingUpdate.playStoreUrl)
        },
        onDismiss = viewModel::dismissUpdateDialog,
      )
    }
  }
}
