package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.CalculationRepository
import com.example.data.ThemePreferencesRepository
import com.example.domain.CalculationOutcome
import com.example.domain.ConductorMaterial
import com.example.domain.LayingMethod
import com.example.domain.NetworkType
import com.example.domain.PowerUnit
import com.example.domain.ThemeMode
import com.example.ui.CalculationViewModel
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PueReferenceScreen
import com.example.ui.theme.SecheniePueTheme
import kotlinx.coroutines.launch

enum class AppDestination(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CALCULATOR(
        routeId = "calculator",
        labelRes = R.string.nav_calculator,
        selectedIcon = Icons.Filled.Calculate,
        unselectedIcon = Icons.Outlined.Calculate
    ),
    REFERENCE(
        routeId = "pue_reference",
        labelRes = R.string.nav_reference,
        selectedIcon = Icons.Filled.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook
    ),
    HISTORY(
        routeId = "history",
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val calculationRepository = CalculationRepository(
            calculationDao = db.calculationDao(),
            pueReferenceDao = db.pueReferenceDao()
        )
        val themePrefsRepository = ThemePreferencesRepository(applicationContext)
        val factory = CalculationViewModel.Factory(calculationRepository, themePrefsRepository)

        setContent {
            val viewModel: CalculationViewModel = viewModel(factory = factory)
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            SecheniePueTheme(themeMode = themeMode) {
                SecheniePueApp(
                    viewModel = viewModel,
                    themeMode = themeMode
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecheniePueApp(
    viewModel: CalculationViewModel,
    themeMode: ThemeMode
) {
    val calcState by viewModel.calcState.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.historySearchQuery.collectAsStateWithLifecycle()
    val pueAmpacity by viewModel.pueAmpacityEntities.collectAsStateWithLifecycle()
    val pueTempFactors by viewModel.pueTempFactors.collectAsStateWithLifecycle()
    val pueBundleFactors by viewModel.pueBundleFactors.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.CALCULATOR) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val savedMsg = stringResource(R.string.snackbar_saved)
    val loadedMsg = stringResource(R.string.snackbar_loaded)
    val deletedMsg = stringResource(R.string.snackbar_deleted)

    BackHandler(enabled = currentDestination != AppDestination.CALCULATOR) {
        currentDestination = AppDestination.CALCULATOR
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        if (currentDestination == AppDestination.CALCULATOR) {
                            IconButton(
                                onClick = { viewModel.resetToDefaults() },
                                modifier = Modifier.testTag("reset_calculator_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = stringResource(R.string.action_reset)
                                )
                            }
                        }
                    },
                    actions = {
                        val themeIcon = when (themeMode) {
                            ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                            ThemeMode.DARK -> Icons.Filled.DarkMode
                        }
                        IconButton(
                            onClick = { viewModel.cycleThemeMode() },
                            modifier = Modifier.testTag("theme_switch_button")
                        ) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = stringResource(R.string.action_theme_switch)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.routeId}")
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
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.routeId}")
                            )
                        }
                    }
                }

                when (currentDestination) {
                    AppDestination.CALCULATOR -> {
                        CalculatorScreen(
                            state = calcState,
                            onNetworkTypeChanged = viewModel::onNetworkTypeChanged,
                            onVoltageChanged = viewModel::onVoltageChanged,
                            onVoltagePresetSelected = viewModel::onVoltagePresetSelected,
                            onLoadInputModeChanged = viewModel::onLoadInputModeChanged,
                            onPowerChanged = viewModel::onPowerChanged,
                            onPowerUnitChanged = viewModel::onPowerUnitChanged,
                            onCosPhiChanged = viewModel::onCosPhiChanged,
                            onCurrentChanged = viewModel::onCurrentChanged,
                            onLengthChanged = viewModel::onLengthChanged,
                            onMaxVoltageDropChanged = viewModel::onMaxVoltageDropChanged,
                            onVoltageDropPresetSelected = viewModel::onVoltageDropPresetSelected,
                            onMaterialChanged = viewModel::onMaterialChanged,
                            onLayingMethodChanged = viewModel::onLayingMethodChanged,
                            onToggleAdvancedSection = viewModel::onToggleAdvancedSection,
                            onAmbientTempChanged = viewModel::onAmbientTempChanged,
                            onCableCountChanged = viewModel::onCableCountChanged,
                            onCableCountDelta = viewModel::onCableCountDelta,
                            onInsulationTypeChanged = viewModel::onInsulationTypeChanged,
                            onResistivityTempModeChanged = viewModel::onResistivityTempModeChanged,
                            onFrequencyChanged = viewModel::onFrequencyChanged,
                            onStepUpSection = viewModel::onStepUpSection,
                            onClearOverride = viewModel::onClearSectionOverride,
                            onApplyExample = { presetIndex ->
                                when (presetIndex) {
                                    // TC-01: Бытовая 1ф линия 3,5 кВт, 12 м, Cu труба
                                    0 -> viewModel.applyQuickPreset(
                                        networkType = NetworkType.AC_1P,
                                        voltage = "220",
                                        power = "3,5",
                                        powerUnit = PowerUnit.KW,
                                        cosPhi = "0,95",
                                        length = "12",
                                        maxDrop = "5",
                                        material = ConductorMaterial.COPPER,
                                        layingMethod = LayingMethod.HIDDEN,
                                        ambientTempC = 25,
                                        cableCount = 1
                                    )
                                    // TC-04: 3ф линия 75 кВт, 140 м, Cu труба (учёт X0)
                                    1 -> viewModel.applyQuickPreset(
                                        networkType = NetworkType.AC_3P,
                                        voltage = "380",
                                        power = "75",
                                        powerUnit = PowerUnit.KW,
                                        cosPhi = "0,85",
                                        length = "140",
                                        maxDrop = "5",
                                        material = ConductorMaterial.COPPER,
                                        layingMethod = LayingMethod.HIDDEN,
                                        ambientTempC = 25,
                                        cableCount = 1
                                    )
                                    // TC-05: Алюминий в земле 90 кВт, 220 м, +20°C, N=2 (Kt*Kn + X0)
                                    else -> viewModel.applyQuickPreset(
                                        networkType = NetworkType.AC_3P,
                                        voltage = "380",
                                        power = "90",
                                        powerUnit = PowerUnit.KW,
                                        cosPhi = "0,80",
                                        length = "220",
                                        maxDrop = "5",
                                        material = ConductorMaterial.ALUMINUM,
                                        layingMethod = LayingMethod.GROUND,
                                        ambientTempC = 20,
                                        cableCount = 2
                                    )
                                }
                            },
                            onSaveCalculation = { label ->
                                viewModel.saveCurrentCalculation(label)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(savedMsg)
                                }
                            },
                            tempFactors = pueTempFactors,
                            bundleFactors = pueBundleFactors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AppDestination.REFERENCE -> {
                        val activeSection = (calcState.outcome as? CalculationOutcome.Success)
                            ?.recommendedSectionMm2
                        PueReferenceScreen(
                            ampacityEntities = pueAmpacity,
                            tempFactors = pueTempFactors,
                            bundleFactors = pueBundleFactors,
                            highlightedMaterial = calcState.material,
                            highlightedCores = calcState.networkType.loadedCores,
                            highlightedSectionMm2 = activeSection,
                            highlightedAmbientTempC = calcState.ambientTempC,
                            highlightedCableCount = calcState.cableCountInput.toIntOrNull() ?: 1,
                            highlightedInsulation = calcState.insulationType,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AppDestination.HISTORY -> {
                        HistoryScreen(
                            items = filteredHistory,
                            totalCount = allHistory.size,
                            searchQuery = searchQuery,
                            onSearchQueryChanged = viewModel::onHistorySearchChanged,
                            onItemSelected = { entity ->
                                viewModel.loadFromHistory(entity)
                                currentDestination = AppDestination.CALCULATOR
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(loadedMsg)
                                }
                            },
                            onDeleteItem = { id ->
                                viewModel.deleteHistoryItem(id)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(deletedMsg)
                                }
                            },
                            onClearAll = viewModel::clearAllHistory,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
