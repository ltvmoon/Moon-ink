package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BookDatabase
import com.example.data.BookRepository
import com.example.drive.GoogleDriveSyncViewModel
import com.example.drive.LocalGoogleDriveSyncViewModel
import com.example.eink.AmbientLightCurve
import com.example.eink.AmbientLightEngine
import com.example.eink.AmbientLightState
import com.example.eink.EInkSettings
import com.example.eink.EInkSettingsStore
import com.example.quotes.LocalQuoteUiState
import com.example.quotes.QuoteItem
import com.example.quotes.QuoteNotificationHelper
import com.example.quotes.QuoteReminderScheduler
import com.example.quotes.QuoteRepository
import com.example.quotes.QuoteUiState
import com.example.ui.LibraryViewModel
import com.example.ui.ReaderViewModel
import com.example.ui.StatsViewModel
import com.example.ui.screens.DonateQrScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.MoonInkTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var onVolumeKeyTurn: ((Int) -> Boolean)? = null
    private var volumeTurnEnabled: Boolean = true

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (volumeTurnEnabled && event.action == KeyEvent.ACTION_DOWN) {
            val handler = onVolumeKeyTurn
            if (handler != null) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        if (handler(-1)) return true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        if (handler(1)) return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val settingsStore = EInkSettingsStore(applicationContext)
        val database = BookDatabase.getInstance(applicationContext)
        val repository = BookRepository(applicationContext, database)
        val quoteRepository = QuoteRepository(applicationContext)
        QuoteNotificationHelper.createNotificationChannel(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val settingsOrNull by settingsStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val settings = settingsOrNull ?: EInkSettings()
            val isSettingsLoaded = settingsOrNull != null
            var ambientLight by remember { mutableStateOf(AmbientLightState()) }

            val ambientEngine = remember(applicationContext) {
                AmbientLightEngine(applicationContext) { state ->
                    ambientLight = state
                }
            }

            // Sync dark tone and ambient sensor lifecycle
            DisposableEffect(ambientEngine, settings.ambientMatchingEnabled) {
                if (settings.ambientMatchingEnabled) {
                    ambientEngine.start()
                } else {
                    ambientEngine.stop()
                }
                onDispose {
                    ambientEngine.stop()
                }
            }

            LaunchedEffect(settings.paperTone.isDark) {
                ambientEngine.setDarkTone(settings.paperTone.isDark)
            }

            // Apply consistent Window brightness across ALL 3 screens
            LaunchedEffect(settings.ambientMatchingEnabled, settings.manualBrightness) {
                val attrs = window.attributes
                attrs.screenBrightness = if (settings.ambientMatchingEnabled) {
                    -1.0f // WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                } else {
                    settings.manualBrightness.coerceIn(0.03f, 1.0f)
                }
                window.attributes = attrs
            }

            val effectiveAmbient = if (settings.ambientMatchingEnabled) {
                ambientLight
            } else {
                AmbientLightCurve.computeManual(settings.manualBrightness)
            }

            volumeTurnEnabled = settings.volumeKeyTurn

            val driveViewModel: GoogleDriveSyncViewModel = viewModel(
                factory = GoogleDriveSyncViewModel.factory(applicationContext, repository, settingsStore)
            )

            var activeQuote by remember { mutableStateOf<QuoteItem?>(null) }

            LaunchedEffect(
                isSettingsLoaded,
                settings.currentQuoteId,
                settings.quoteLastRotatedMs,
                settings.quoteIntervalHours
            ) {
                if (!isSettingsLoaded) return@LaunchedEffect
                activeQuote = quoteRepository.resolveActiveQuote(settings, settingsStore)
            }

            LaunchedEffect(
                isSettingsLoaded,
                settings.quoteNotificationsEnabled,
                settings.quoteIntervalHours,
                settings.quoteNotifyMode,
                settings.quoteNotifyHour,
                settings.quoteNotifyMinute,
                settings.quoteLastRotatedMs
            ) {
                if (!isSettingsLoaded) return@LaunchedEffect
                QuoteReminderScheduler.schedule(applicationContext, settings)
            }

            val quoteUiState = remember(activeQuote, settings) {
                QuoteUiState(
                    activeQuote = activeQuote,
                    onRefreshQuote = {
                        scope.launch {
                            activeQuote = quoteRepository.forceRotateQuote(settings, settingsStore)
                        }
                    },
                    onSendTestNotification = {
                        val toSend = activeQuote ?: quoteRepository.pickRandomQuote()
                        QuoteNotificationHelper.showQuoteNotification(applicationContext, toSend)
                    }
                )
            }

            MoonInkTheme(tone = settings.paperTone) {
                CompositionLocalProvider(
                    LocalGoogleDriveSyncViewModel provides driveViewModel,
                    LocalQuoteUiState provides quoteUiState
                ) {
                    val navController = rememberNavController()

                    NavHost(
                    navController = navController,
                    startDestination = ROUTE_LIBRARY,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    composable(ROUTE_LIBRARY) {
                        DisposableEffect(Unit) {
                            onVolumeKeyTurn = null
                            onDispose {}
                        }
                        val vm: LibraryViewModel = viewModel(
                            factory = LibraryViewModel.factory(repository)
                        )
                        val uiState by vm.uiState.collectAsStateWithLifecycle()

                        LibraryScreen(
                            uiState = uiState,
                            settings = settings,
                            ambientLight = effectiveAmbient,
                            onOpenBook = { bookId ->
                                navController.navigate("reader/$bookId")
                            },
                            onOpenStats = {
                                navController.navigate(ROUTE_STATS)
                            },
                            onToggleSearch = vm::toggleSearch,
                            onSearchQueryChange = vm::updateSearchQuery,
                            onSelectFilterTab = vm::setFilterTab,
                            onSelectFolder = vm::selectFolder,
                            onSelectCategory = vm::selectCategory,
                            onCreateCategory = vm::createCategory,
                            onUpdateCategory = vm::updateCategory,
                            onDeleteCategory = vm::deleteCategory,
                            onToggleBookCategory = vm::toggleBookCategory,
                            onCreateFolder = vm::createFolder,
                            onDeleteFolder = vm::deleteFolder,
                            onImportUri = vm::importDocument,
                            onDeleteBook = vm::deleteBook,
                            onMoveBookToFolder = vm::moveBookToFolder,
                            onGoToPage = vm::goToPage,
                            onAddSupportLink = vm::addSupportLink,
                            onDeleteSupportLink = vm::deleteSupportLink,
                            onUpdateSettings = { transform ->
                                scope.launch { settingsStore.update(transform) }
                            },
                            onClearMessage = vm::clearMessage,
                            onOpenBankQr = {
                                navController.navigate(ROUTE_BANK_QR)
                            }
                        )
                    }

                    composable(
                        route = "reader/{bookId}?page={page}",
                        arguments = listOf(
                            navArgument("bookId") { type = NavType.StringType },
                            navArgument("page") {
                                type = NavType.IntType
                                defaultValue = -1
                            }
                        )
                    ) { backStackEntry ->
                        val bookId = backStackEntry.arguments?.getString("bookId") ?: return@composable
                        val rawPage = backStackEntry.arguments?.getInt("page") ?: -1
                        val initialPage = if (rawPage >= 0) rawPage else null

                        val vm: ReaderViewModel = viewModel(
                            key = "reader_$bookId",
                            factory = ReaderViewModel.factory(bookId, initialPage, repository, settingsStore)
                        )
                        val uiState by vm.uiState.collectAsStateWithLifecycle()

                        DisposableEffect(vm) {
                            onVolumeKeyTurn = { delta ->
                                if (delta > 0) vm.nextPage() else vm.prevPage()
                                true
                            }
                            onDispose {
                                onVolumeKeyTurn = null
                            }
                        }

                        ReaderScreen(
                            uiState = uiState,
                            settings = settings,
                            ambientLight = effectiveAmbient,
                            onViewportChanged = vm::onViewportChanged,
                            onPrevPage = vm::prevPage,
                            onNextPage = vm::nextPage,
                            onToggleChrome = vm::toggleChrome,
                            onToggleBookmark = vm::toggleBookmark,
                            onToggleTts = vm::toggleTtsBar,
                            onSetSettingsVisible = vm::setSettingsVisible,
                            onDismissEyeRest = vm::dismissEyeRest,
                            onUpdateSettings = { transform ->
                                scope.launch { settingsStore.update(transform) }
                            },
                            onBack = { navController.popBackStack() },
                            onScreenVisibilityChanged = vm::setScreenVisible,
                            onAppResumedChanged = vm::setAppResumed
                        )
                    }

                    composable(ROUTE_STATS) {
                        DisposableEffect(Unit) {
                            onVolumeKeyTurn = null
                            onDispose {}
                        }
                        val vm: StatsViewModel = viewModel(
                            factory = StatsViewModel.factory(repository)
                        )
                        val uiState by vm.uiState.collectAsStateWithLifecycle()

                        StatsScreen(
                            uiState = uiState,
                            settings = settings,
                            ambientLight = effectiveAmbient,
                            onPreviousMonth = vm::previousMonth,
                            onNextMonth = vm::nextMonth,
                            onToggleChartMode = vm::toggleChartMode,
                            onSetAdoptDialogVisible = vm::setAdoptDialogVisible,
                            onAdoptSpecies = vm::adoptSpecies,
                            onUpdateSettings = { transform ->
                                scope.launch { settingsStore.update(transform) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(ROUTE_BANK_QR) {
                        DisposableEffect(Unit) {
                            onVolumeKeyTurn = null
                            onDispose {}
                        }
                        DonateQrScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
                }
            }
        }
    }

    companion object {
        const val ROUTE_LIBRARY = "library"
        const val ROUTE_STATS = "stats"
        const val ROUTE_BANK_QR = "bank_qr"
    }
}
