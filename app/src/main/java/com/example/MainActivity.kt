package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ai.configureAppCheck
import com.example.di.AppContainer
import com.example.ui.admin.AdminScreen
import com.example.ui.admin.AdminViewModel
import com.example.ui.fleet.FleetScreen
import com.example.ui.fleet.FleetViewModel
import com.example.ui.keypad.KeypadScreen
import com.example.ui.keypad.KeypadViewModel
import com.example.ui.pdf.PdfViewerScreen
import com.example.ui.pdf.PdfViewerViewModel
import com.example.ui.profile.ProfileDetailScreen
import com.example.ui.profile.ProfileDetailViewModel
import com.example.ui.temp.TempMachinesScreen
import com.example.ui.temp.TempMachinesViewModel
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.TurfPartsTheme
import kotlinx.coroutines.launch

private object Routes {
    const val KEYPAD = "keypad"
    const val FLEET = "fleet"
    const val TEMP = "temp"
    const val ADMIN = "admin"
    const val PROFILE = "profile/{profileId}"
    const val PDF_VIEWER = "pdf/{pdfId}?profileId={profileId}"

    fun profile(id: Long) = "profile/$id"
    fun pdf(pdfId: Long, profileId: Long = 0L) = "pdf/$pdfId?profileId=$profileId"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        appContainer = AppContainer(applicationContext)
        lifecycleScope.launch {
            appContainer.repository.ensureSeeded()
        }

        enableEdgeToEdge()

        setContent {
            val darkMode by appContainer.adminPreferences.darkModeFlow
                .collectAsStateWithLifecycle(initialValue = false)

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkMode
                controller.isAppearanceLightNavigationBars = !darkMode
            }

            TurfPartsTheme(darkTheme = darkMode) {
                TurfPartsApp(
                    container = appContainer,
                    darkMode = darkMode,
                    onToggleDarkMode = {
                        lifecycleScope.launch {
                            appContainer.adminPreferences.setDarkMode(!darkMode)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TurfPartsApp(
    container: AppContainer,
    darkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.KEYPAD

    val destinations = remember {
        listOf(
            NavDestination(Routes.KEYPAD, R.string.nav_keypad, Icons.Rounded.Dialpad, Icons.Outlined.Dialpad, "nav_keypad"),
            NavDestination(Routes.FLEET, R.string.nav_fleet, Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_fleet"),
            NavDestination(Routes.TEMP, R.string.nav_temp, Icons.Rounded.Handyman, Icons.Outlined.Handyman, "nav_temp"),
            NavDestination(Routes.ADMIN, R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
        )
    }
    val showTopLevelNav = currentRoute in destinations.map { it.route }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp && showTopLevelNav

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.KEYPAD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(Routes.KEYPAD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.KEYPAD
                    ) {
                        composable(Routes.KEYPAD) {
                            val vm: KeypadViewModel = viewModel(
                                factory = simpleFactory { KeypadViewModel(container.repository) }
                            )
                            val state by vm.uiState.collectAsStateWithLifecycle()
                            KeypadScreen(
                                state = state,
                                onDigit = vm::onDigit,
                                onBackspace = vm::onBackspace,
                                onClear = vm::onClear,
                                onSelectUnit = vm::setUnitNumber,
                                onOpenProfile = { unit ->
                                    vm.recordLookup(unit)
                                    navController.navigate(Routes.profile(unit.id))
                                },
                                onOpenPdf = { unit ->
                                    vm.recordLookup(unit)
                                    val pdfId = unit.primaryPdfId
                                    if (pdfId != null) {
                                        navController.navigate(Routes.pdf(pdfId, unit.id))
                                    } else {
                                        navController.navigate(Routes.profile(unit.id))
                                    }
                                },
                                onBrowseFleet = { navController.navigate(Routes.FLEET) },
                                onGoToAdmin = { navController.navigate(Routes.ADMIN) },
                                darkMode = darkMode,
                                onToggleDarkMode = onToggleDarkMode
                            )
                        }

                        composable(Routes.FLEET) {
                            val vm: FleetViewModel = viewModel(
                                factory = simpleFactory { FleetViewModel(container.repository) }
                            )
                            val state by vm.uiState.collectAsStateWithLifecycle()
                            FleetScreen(
                                state = state,
                                onSearchChange = vm::onSearchChange,
                                onSelectCategory = vm::onSelectCategory,
                                onToggleServiceDue = vm::onToggleServiceDue,
                                onOpenProfile = { unit ->
                                    vm.recordLookup(unit)
                                    navController.navigate(Routes.profile(unit.id))
                                },
                                onOpenPdf = { unit ->
                                    vm.recordLookup(unit)
                                    unit.primaryPdfId?.let { pdfId ->
                                        navController.navigate(Routes.pdf(pdfId, unit.id))
                                    }
                                }
                            )
                        }

                        composable(Routes.TEMP) {
                            val vm: TempMachinesViewModel = viewModel(
                                factory = simpleFactory { TempMachinesViewModel(container.repository) }
                            )
                            TempMachinesScreen(
                                viewModel = vm,
                                onOpenProfile = { profileId -> navController.navigate(Routes.profile(profileId)) },
                                onOpenPdf = { profileId, pdfId -> navController.navigate(Routes.pdf(pdfId, profileId)) }
                            )
                        }

                        composable(Routes.ADMIN) {
                            val vm: AdminViewModel = viewModel(
                                factory = simpleFactory {
                                    AdminViewModel(container.repository, container.partsAiService)
                                }
                            )
                            val isUnlocked by vm.isUnlocked.collectAsStateWithLifecycle()
                            val isDefaultPin by vm.isDefaultPin.collectAsStateWithLifecycle()
                            val pinError by vm.pinError.collectAsStateWithLifecycle()
                            val activeSubTab by vm.activeSubTab.collectAsStateWithLifecycle()
                            val categories by vm.categories.collectAsStateWithLifecycle()
                            val rules by vm.ruleTemplates.collectAsStateWithLifecycle()
                            val catalogParts by vm.partsCatalog.collectAsStateWithLifecycle()
                            val suggestedNum by vm.suggestedStartNumber.collectAsStateWithLifecycle()
                            val dataMode by vm.dataModeStatus.collectAsStateWithLifecycle()
                            val aiState by vm.aiState.collectAsStateWithLifecycle()
                            val isFetchingPdf by vm.isFetchingPdf.collectAsStateWithLifecycle()
                            val msg by vm.message.collectAsStateWithLifecycle()

                            LaunchedEffect(msg) {
                                msg?.let {
                                    showMessage(it)
                                    vm.consumeMessage()
                                }
                            }

                            AdminScreen(
                                isUnlocked = isUnlocked,
                                isDefaultPin = isDefaultPin,
                                pinError = pinError,
                                activeSubTab = activeSubTab,
                                categories = categories,
                                rules = rules,
                                catalogParts = catalogParts,
                                suggestedStartNumber = suggestedNum,
                                dataModeStatus = dataMode,
                                aiState = aiState,
                                isFetchingPdf = isFetchingPdf,
                                darkMode = darkMode,
                                onToggleDarkMode = onToggleDarkMode,
                                onUnlockPin = vm::unlockWithPin,
                                onClearPinError = vm::clearPinError,
                                onLockAdmin = vm::lockAdmin,
                                onSelectSubTab = vm::selectSubTab,
                                onRefreshSuggestedNumber = vm::refreshSuggestedNumber,
                                onDecodeSerial = vm::decodeSerial,
                                onGenerateProfiles = { ruleId, start, count, meter, year, autoFetch, serial, eng, oil, fuel, portal ->
                                    vm.generateProfiles(
                                        ruleId = ruleId,
                                        startUnitNumber = start,
                                        count = count,
                                        initialMeter = meter,
                                        modelYear = year,
                                        autoFetchPdf = autoFetch,
                                        serialNumber = serial,
                                        engineSpecOverride = eng,
                                        oilSpecOverride = oil,
                                        fuelSpecOverride = fuel,
                                        sourceManualUrlOverride = portal
                                    ) { }
                                },
                                onCreateDirectFromSerial = { unit, catId, brand, model, year, serial, meter, meterUnit, eng, oil, fuel, notes, portal, autoFetch ->
                                    vm.createDirectProfileFromSerial(
                                        unitNumber = unit,
                                        categoryId = catId,
                                        brand = brand,
                                        model = model,
                                        modelYear = year,
                                        serialNumber = serial,
                                        initialMeter = meter,
                                        meterUnit = meterUnit,
                                        engineSpec = eng,
                                        oilSpec = oil,
                                        fuelSpec = fuel,
                                        notes = notes,
                                        sourceManualUrl = portal,
                                        autoFetchPdf = autoFetch
                                    ) { }
                                },
                                onSaveCatalogPart = vm::saveCatalogPart,
                                onDeleteCatalogPart = vm::deleteCatalogPart,
                                onSaveRule = vm::saveRuleTemplate,
                                onDeleteRule = vm::deleteRule,
                                onSyncRule = vm::syncRule,
                                onAttachPdfToRule = vm::attachPdfToRule,
                                onUnlinkPdfFromRule = vm::unlinkPdfFromRule,
                                onPreviewPdf = { doc -> navController.navigate(Routes.pdf(doc.id, 0L)) },
                                onChangePin = vm::changePin,
                                onExportSnapshot = vm::exportJsonSnapshot,
                                onResetSampleFleet = vm::resetToSampleFleet,
                                onClearAllData = vm::clearAllData,
                                onAiSearch = vm::searchCatalogPartsWithAi,
                                onAiReset = vm::resetAiState,
                                onSaveAiSuggestion = vm::saveAiSuggestionToCatalog
                            )
                        }

                        composable(
                            route = Routes.PROFILE,
                            arguments = listOf(navArgument("profileId") { type = NavType.LongType })
                        ) { entry ->
                            val profileId = entry.arguments?.getLong("profileId") ?: 0L
                            val vm: ProfileDetailViewModel = viewModel(
                                key = "profile_$profileId",
                                factory = simpleFactory {
                                    ProfileDetailViewModel(profileId, container.repository, container.partsAiService)
                                }
                            )
                            val profile by vm.profileFlow.collectAsStateWithLifecycle()
                            val aiState by vm.aiState.collectAsStateWithLifecycle()
                            val isFetchingPdf by vm.isFetchingPdf.collectAsStateWithLifecycle()
                            val isCheckingSite by vm.isCheckingSite.collectAsStateWithLifecycle()
                            val pdfFetchStatus by vm.pdfFetchStatus.collectAsStateWithLifecycle()
                            val msg by vm.message.collectAsStateWithLifecycle()

                            LaunchedEffect(msg) {
                                msg?.let {
                                    showMessage(it)
                                    vm.consumeMessage()
                                }
                            }

                            ProfileDetailScreen(
                                profile = profile,
                                aiState = aiState,
                                onBack = { navController.popBackStack() },
                                onOpenPdf = { doc -> navController.navigate(Routes.pdf(doc.id, profileId)) },
                                onShareText = vm::buildShareSummaryText,
                                onStatusChange = vm::updateStatus,
                                onUpdateMeter = vm::updateMeterReading,
                                onSavePart = vm::saveCustomPart,
                                onDeletePart = vm::deletePart,
                                onSavePurchase = vm::savePurchase,
                                onDeletePurchase = vm::deletePurchase,
                                onSaveSchedule = { name, interval, unit, warn, lastMeter ->
                                    vm.saveSchedule(0L, name, interval, unit, warn, lastMeter, null)
                                },
                                onDeleteSchedule = vm::deleteSchedule,
                                onLogService = { schedId, name, meter, tech, partsUsed, cost, notes, updateMeter ->
                                    vm.logServiceEvent(schedId, name, System.currentTimeMillis(), meter, tech, partsUsed, cost, notes, updateMeter)
                                },
                                onDeleteServiceLog = vm::deleteServiceLog,
                                onAttachUnitPdf = vm::attachUnitPdf,
                                onUnlinkPdf = vm::unlinkUnitPdf,
                                onGeneratePrintablePdf = vm::generatePrintableSheet,
                                isFetchingPdf = isFetchingPdf,
                                isCheckingSite = isCheckingSite,
                                pdfFetchStatus = pdfFetchStatus,
                                onFetchFullBreakdownPdf = vm::fetchFullBreakdownPdf,
                                onImportPdfUrl = { url -> vm.importPdfFromUrl(url) },
                                onRetryDownloadSource = vm::retryDownloadSource,
                                onOpenManufacturerSite = vm::resolveManufacturerSiteUrl,
                                onPromoteToFleet = vm::promoteToFleet,
                                onAiSearch = vm::searchPartsWithAi,
                                onAiReset = vm::resetAiState,
                                onSaveAiSuggestion = vm::saveAiSuggestionToProfile,
                                onShowMessage = ::showMessage
                            )
                        }

                        composable(
                            route = Routes.PDF_VIEWER,
                            arguments = listOf(
                                navArgument("pdfId") { type = NavType.LongType },
                                navArgument("profileId") { type = NavType.LongType; defaultValue = 0L }
                            )
                        ) { entry ->
                            val pdfId = entry.arguments?.getLong("pdfId") ?: 0L
                            val profileId = entry.arguments?.getLong("profileId") ?: 0L
                            val vm: PdfViewerViewModel = viewModel(
                                key = "pdf_${pdfId}_$profileId",
                                factory = simpleFactory {
                                    PdfViewerViewModel(pdfId, profileId.takeIf { it > 0L }, container.repository)
                                }
                            )
                            val state by vm.uiState.collectAsStateWithLifecycle()
                            PdfViewerScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onPrevPage = vm::prevPage,
                                onNextPage = vm::nextPage,
                                onSelectPage = vm::goToPage,
                                onSelectDocument = vm::selectDocument,
                                onBuildShareIntent = vm::buildShareIntent,
                                onBuildExternalIntent = vm::buildExternalViewIntent,
                                onShowMessage = ::showMessage
                            )
                        }
                    }
                }
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(crossinline creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
