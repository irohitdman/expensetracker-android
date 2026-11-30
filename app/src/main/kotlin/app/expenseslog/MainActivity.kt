package app.expenseslog

import app.expenseslog.ui.settings.ReminderTimeSheet
import app.expenseslog.ui.onboarding.LockChoiceL2
import app.expenseslog.ui.onboarding.CategoriesL2
import app.expenseslog.ui.onboarding.ImportL2
import app.expenseslog.ui.onboarding.NotificationsL2
import app.expenseslog.ui.onboarding.ExplainerL2
import app.expenseslog.ui.onboarding.ManualL2
import app.expenseslog.ui.onboarding.ChooseL2
import app.expenseslog.ui.onboarding.PrivacyL2
import app.expenseslog.ui.onboarding.WelcomeL2
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.data.BackupScreen
import app.expenseslog.ui.data.ExportScreen
import app.expenseslog.ui.budgets.BudgetsScreen
import app.expenseslog.ui.Money
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.Budgets
import app.expenseslog.notify.BudgetAlerts
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import app.expenseslog.ui.kit.pushPop
import app.expenseslog.ui.kit.SheetHost
import app.expenseslog.ui.kit.ToastHost
import app.expenseslog.ui.kit.ScreenSlideMs
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.expenseslog.notify.Notifications
import app.expenseslog.sms.BackfillWorker
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.add.AddFlow
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.onboarding.ImportState
import app.expenseslog.ui.onboarding.PinPad
import app.expenseslog.ui.settings.LegalScreen
import app.expenseslog.ui.payment.PaymentModesScreen
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.FanSplash
import androidx.compose.ui.unit.em
import app.expenseslog.ui.onboarding.LocalOnbProgress
import app.expenseslog.ui.onboarding.LocalOnbBack
import app.expenseslog.ui.data.ImportScreen
import app.expenseslog.ui.activity.SearchScreen
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import app.expenseslog.ui.settings.CategoriesScreen
import app.expenseslog.ui.settings.CategoryEditScreen
import app.expenseslog.ui.settings.RulesScreen
import app.expenseslog.ui.settings.SettingsScreen
import app.expenseslog.ui.settings.SettingsState
import app.expenseslog.ui.settings.NewSpendsScreen
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.home.HomeScreen
import app.expenseslog.ui.home.HomeIntro
import app.expenseslog.ui.kit.AppToast
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.data.OnbBackupScreen
import app.expenseslog.ui.data.OnbRestoreScreen
import app.expenseslog.ui.spending.SpendingRequest
import app.expenseslog.ui.spending.SpendingFlow
import app.expenseslog.ui.spending.CategoryDayScreen
import app.expenseslog.ui.tocheck.ToCheckScreen
import app.expenseslog.data.PaymentModes
import app.expenseslog.ui.theme.KType
import app.expenseslog.ui.theme.KharchaTheme
import app.expenseslog.ui.txn.TxDetailScreen
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : FragmentActivity() {

    private val vm: KharchaViewModel by viewModels()
    private val openTxn = MutableStateFlow<Long?>(null)
    /** From a notification's Change / More…: the quick category sheet for this spend. */
    val pickTxn = MutableStateFlow<Long?>(null)
    /** From the summary or 9 PM reminder: open To check. */
    val openToCheck = MutableStateFlow(false)
    /** From a budget alert or the backup reminder (Flow 5). */
    val openRoute = MutableStateFlow<String?>(null)
    private val showWordmark = MutableStateFlow(false)

    /** App lock: locked at start, and again after 1 minute in the background. */
    val locked = MutableStateFlow(true)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Kharcha "Fan" splash (1.1): the system splash fans the ring's slices into place (900 ms), then
        // SplashOverlay holds the ring in the same place, fades the wordmark in and plays the exit.
        val animationsOff = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val popEndsAt = SystemClock.uptimeMillis() + if (animationsOff || savedInstanceState != null) 0 else SplashFanMs
        splash.setKeepOnScreenCondition { !vm.ready.value || SystemClock.uptimeMillis() < popEndsAt }
        splash.setOnExitAnimationListener { provider -> provider.remove() }
        showWordmark.value = savedInstanceState == null
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            KharchaTheme {
                Box(Modifier.fillMaxSize()) {
                    SheetHost { AppRoot(this@MainActivity, vm, openTxn) }
                    ToastHost(Modifier.align(Alignment.BottomCenter))
                    val word by showWordmark.collectAsState()
                    if (word) SplashOverlay(animate = !animationsOff) { showWordmark.value = false }
                    LaunchedEffect(word) { if (!word) HomeIntro.splashGone.value = true }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 60_000) locked.value = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getLongExtra(Notifications.EXTRA_TXN_ID, -1) ?: -1
        when {
            intent?.getBooleanExtra(Notifications.EXTRA_TO_CHECK, false) == true -> openToCheck.value = true
            intent?.getBooleanExtra(BudgetAlerts.EXTRA_BUDGETS, false) == true -> openRoute.value = R2.BUDGETS
            intent?.getBooleanExtra(BudgetAlerts.EXTRA_BACKUP, false) == true -> openRoute.value = R2.BACKUP
            intent?.getBooleanExtra(Notifications.EXTRA_ADD, false) == true -> openRoute.value = R2.add(LocalDate.now())
            id >= 0 && intent?.getBooleanExtra(Notifications.EXTRA_PICK, false) == true -> openTxn.value = id
            id >= 0 -> openTxn.value = id
        }
    }

    fun fingerprintAvailable() =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    fun askFingerprint(onPin: () -> Unit = {}, onCancel: () -> Unit = {}, onSuccess: () -> Unit) {
        if (!fingerprintAvailable()) return
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(code: Int, msg: CharSequence) {
                when (code) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_LOCKOUT, BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> onPin()
                    BiometricPrompt.ERROR_USER_CANCELED -> onCancel()
                }
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Kharcha").setSubtitle("Touch the fingerprint sensor").setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
        )
    }

    /** 1.3b: the phone's own screen lock, for a forgotten PIN. */
    fun askScreenLock(onError: (CharSequence) -> Unit, onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(code: Int, msg: CharSequence) { if (code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED) onError(msg) }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Kharcha")
        if (Build.VERSION.SDK_INT >= 30) info.setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        else @Suppress("DEPRECATION") info.setDeviceCredentialAllowed(true)
        prompt.authenticate(info.build())
    }
}

private const val SplashFanMs = 900L

/**
 * Second half of the Fan splash (1.1 / 1.1b): picks up from the system splash with the ring in place,
 * fades the Kharcha wordmark in at the bottom, holds, then the ring shrinks to 0.82 and fades with the
 * wordmark to reveal the app. Below Android 12 the system splash is static, so the fan plays here.
 * Light phones get the white splash (Rohit, 30 Nov); dark mode keeps the ink one.
 * With 'Remove animations' on it shows the final frame briefly.
 */
@Composable
private fun SplashOverlay(animate: Boolean, onDone: () -> Unit) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val fanHere = animate && Build.VERSION.SDK_INT < 31
    val fan = remember { androidx.compose.animation.core.Animatable(if (fanHere) 0f else 1f) }
    val ring = remember { androidx.compose.animation.core.Animatable(if (fanHere) .85f else 1f) }
    val word = remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    val out = remember { androidx.compose.animation.core.Animatable(1f) }
    val page = remember { androidx.compose.animation.core.Animatable(1f) }
    val sliceIn = remember { androidx.compose.animation.core.Animatable(if (Build.VERSION.SDK_INT < 31 && animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) {
            if (fanHere) {
                launch { sliceIn.animateTo(1f, tween(270)) }
                launch { ring.animateTo(1f, tween(900, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .7f, .2f, 1f))) }
                kotlinx.coroutines.delay(80)
                fan.animateTo(1f, tween(820, easing = androidx.compose.animation.core.CubicBezierEasing(.25f, .8f, .25f, 1f)))
            }
            word.animateTo(1f, tween(450, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
            kotlinx.coroutines.delay(450)
            HomeIntro.splashGone.value = true
            launch { ring.animateTo(.82f, tween(260, easing = FastOutSlowInEasing)) }
            out.animateTo(0f, tween(260))
            page.animateTo(0f, tween(200))
        } else {
            kotlinx.coroutines.delay(600)
        }
        onDone()
    }
    val bg = if (dark) L2.brandInk else Color.White
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = page.value }.background(bg).clickable(enabled = false) {}) {
        FanSplash(dark, fan.value, ring.value, out.value * sliceIn.value, Modifier.align(Alignment.Center))
        val navBottom = with(androidx.compose.ui.platform.LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
        Text("Kharcha", color = if (dark) L2.cream else L2.brandInk, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.045).em, fontFamily = app.expenseslog.ui.theme.Geist,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = maxOf(48.dp, navBottom + 16.dp))
                .graphicsLayer { alpha = word.value * out.value })
    }
}

internal object R2 {
    const val TODAY = "today"
    const val SPENDING = "spending"
    const val ACTIVITY = "activity?search={search}&mode={mode}"
    const val SETTINGS = "settings"
    const val TXN = "txn/{id}?cat={cat}"
    const val ADD = "add?day={day}"
    const val REVIEW = "review"
    const val CATEGORY = "catrange/{key}/{a}/{b}"
    const val CATEGORIES = "categories"
    const val CAT_EDIT = "catedit/{key}"
    const val RULES = "rules"
    const val SMS = "sms"
    const val DATA = "data"
    const val PAYMENT_MODES = "paymentmodes"
    const val SEARCH = "search"
    const val IMPORT = "import"
    const val LEGAL = "legal/{page}"
    const val NEW_SPENDS = "newspends"
    const val BUDGETS = "budgets"
    const val EXPORT = "export"
    const val BACKUP = "backup"
    fun activity(search: Boolean = false, mode: String? = null) = "activity?search=$search" + (mode?.let { "&mode=$it" } ?: "")
    fun txn(id: Long, cat: Boolean = false) = "txn/$id?cat=$cat"
    fun add(day: LocalDate) = "add?day=$day"
}

@Composable
private fun AppRoot(activity: MainActivity, vm: KharchaViewModel, openTxn: MutableStateFlow<Long?>) {
    val context = LocalContext.current
    val app = context.app
    fun hasSms() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    var onboarded by remember { mutableStateOf(app.prefs.onboardingDone) }
    var lockMode by remember { mutableStateOf(app.prefs.lockMode) }
    val locked by activity.locked.collectAsState()

    LifecycleResumeEffect(Unit) {
        vm.refreshDate()
        if (!app.prefs.manualMode && hasSms() && !app.prefs.backfillDone) BackfillWorker.enqueue(context)
        onPauseOrDispose {}
    }

    if (!onboarded) {
        Onboarding(activity, vm, ::hasSms) { onboarded = true; lockMode = app.prefs.lockMode; activity.locked.value = false }
        return
    }
    // Created before the lock so the screen the user left is still there after unlocking.
    val nav = rememberNavController()
    var newPinAfterForgot by rememberSaveable { mutableStateOf(false) }
    if (lockMode != "NONE" && locked) {
        DisposableEffect(Unit) { onDispose { nav.currentDestination?.route.let { HomeIntro.pending = it == null || it == R2.TODAY } } }
        LockGate(activity, lockMode, onUnlocked = { activity.locked.value = false }, onForgot = { newPinAfterForgot = true; activity.locked.value = false })
        return
    }
    if (newPinAfterForgot) SetPin { pin -> app.prefs.setPin(pin); newPinAfterForgot = false; AppToast.show("New PIN set") }
    LaunchedEffect(Unit) { activity.locked.value = false }

    val pendingTxn by openTxn.collectAsState()
    LaunchedEffect(pendingTxn) { pendingTxn?.let { nav.navigate(R2.txn(it)); openTxn.value = null } }
    val toCheck by activity.openToCheck.collectAsState()
    LaunchedEffect(toCheck) { if (toCheck) { nav.navigate(R2.REVIEW); activity.openToCheck.value = false } }
    val openRoute by activity.openRoute.collectAsState()
    LaunchedEffect(openRoute) { openRoute?.let { nav.navigate(it); activity.openRoute.value = null } }
    val budgets by vm.budgets.collectAsState()

    val txns by vm.txns.collectAsState()
    val pending by vm.pending.collectAsState()
    val today by vm.today.collectAsState()
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route
    val tab = route in tabRoutes
    val manual = app.prefs.manualMode
    val pad = PaddingValues(bottom = 0.dp)

    val slide = tween<androidx.compose.ui.unit.IntOffset>(ScreenSlideMs, easing = FastOutSlowInEasing)
    Box(Modifier.fillMaxSize().background(K.ground)) {
        NavHost(
            nav, startDestination = R2.TODAY,
            enterTransition = { if (isTabSwitch()) fadeIn(tween(160)) else slideInHorizontally(slide) { it } },
            exitTransition = { if (isTabSwitch()) fadeOut(tween(120)) else slideOutHorizontally(slide) { -it } },
            popEnterTransition = { if (isTabSwitch()) fadeIn(tween(160)) else slideInHorizontally(slide) { -it } },
            popExitTransition = { if (isTabSwitch()) fadeOut(tween(120)) else slideOutHorizontally(slide) { it } },
        ) {
            composable(R2.TODAY) {
                val ready by vm.ready.collectAsState()
                HomeScreen(txns, pending, today, ready, manual, budgets,
                    onOpenTxn = { nav.navigate(R2.txn(it)) }, onSearch = { nav.navigate(R2.SEARCH) }, onToCheck = { nav.navigate(R2.REVIEW) },
                    onAdd = { nav.navigate(R2.add(today)) },
                    onMonth = { SpendingRequest.month = it; nav.tab(R2.SPENDING) },
                    onBudgets = { nav.tab(R2.BUDGETS) }, onSwitchToSms = { nav.navigate(R2.SMS) })
            }
            composable(R2.SPENDING) {
                SpendingFlow(vm, txns, today, onSearch = { nav.navigate(R2.SEARCH) }, onOpenTxn = { nav.navigate(R2.txn(it)) },
                    onCategory = { k, a, b -> nav.navigate("catrange/$k/$a/$b") }, onAdd = { nav.navigate(R2.add(it)) })
            }
            composable(R2.SEARCH) {
                SearchScreen(txns, if (manual) 0 else pending.size, today, null, onBack = { nav.popBackStack() }, onOpenTxn = { nav.navigate(R2.txn(it)) }, onToCheck = { nav.navigate(R2.REVIEW) }, onAdd = { nav.navigate(R2.add(today)) })
            }
            composable(R2.ACTIVITY, arguments = listOf(navArgument("search") { type = NavType.BoolType; defaultValue = false },
                navArgument("mode") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                SearchScreen(txns, if (manual) 0 else pending.size, today, e.arguments?.getString("mode"), onBack = { nav.popBackStack() }, onOpenTxn = { nav.navigate(R2.txn(it)) }, onToCheck = { nav.navigate(R2.REVIEW) }, onAdd = { nav.navigate(R2.add(today)) })
            }
            composable(R2.SETTINGS) {
                val rules by vm.rules.collectAsState()
                val instruments by vm.instruments.collectAsState()
                val custom by vm.paymentModes.collectAsState()
                val newSpendsLabel = if (app.prefs.askMode == "UNSURE") "Ask only when unsure" else "Ask for every spend"
                var setPinFor by remember { mutableStateOf<Boolean?>(null) }
                var dailyReminder by remember { mutableStateOf(app.prefs.dailyReminder) }
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                SettingsState(hasSms(), app.prefs.backfillMonths, instruments.map { it.bank }.distinct().size, newSpendsLabel,
                    when (lockMode) { "FINGERPRINT" -> "Fingerprint"; "PIN" -> "PIN"; else -> null }).let { st ->
                SettingsScreen(
                    st, Catalog.expense().size, Catalog.expense().sumOf { Catalog.subs(it.key).size }, rules.size, pad,
                    onCategories = { nav.navigate(R2.CATEGORIES) }, onRules = { nav.navigate(R2.RULES) }, onSms = { nav.navigate(R2.SMS) },
                    onAlerts = { nav.navigate(R2.NEW_SPENDS) },
                    onLock = { on -> if (on) setPinFor = activity.fingerprintAvailable() else { app.prefs.lockMode = "NONE"; lockMode = "NONE" } },
                    onYourData = { nav.navigate(R2.DATA) },
                    budgetLabel = Budgets.forMonth(budgets, java.time.YearMonth.now()).let { cur ->
                        val o = cur.firstOrNull { it.category == BudgetEntity.OVERALL }; val n = cur.count { it.category != BudgetEntity.OVERALL }
                        if (o != null) Money.whole(o.amountPaise) + " a month" + (if (n > 0) " · $n categor" + (if (n == 1) "y" else "ies") else "") else if (n > 0) "$n categor" + (if (n == 1) "y" else "ies") else "Not set" },
                    onBudgets = { nav.tab(R2.BUDGETS) },
                    backupLabel = app.prefs.lastBackupMillis.takeIf { it > 0 }?.let { "Last backup " + Dates.dayMonth(Dates.date(it)) + (app.prefs.lastBackupWhere?.let { w -> " · $w" } ?: "") } ?: "No backup yet",
                    onExport = { nav.navigate(R2.EXPORT) },
                    onBackup = { nav.navigate(R2.BACKUP) },
                    manual = manual,
                    dailyReminder = dailyReminder,
                    onDailyReminder = { dailyReminder = it; app.prefs.dailyReminder = it },
                    paymentModesLabel = "${6 + custom.size} modes · ${instruments.count { !it.hidden }} account" + (if (instruments.count { !it.hidden } == 1) "" else "s") + " from SMS",
                    onPaymentModes = { nav.navigate(R2.PAYMENT_MODES) },
                    onLegal = { nav.navigate("legal/$it") },
                    onDeleteAll = { scope.launch { Tracking.deleteAll(context) } },
                    onImport = { nav.navigate(R2.IMPORT) },
                )
                }
                setPinFor?.let { fp ->
                    SetPin(onDone = { pin -> app.prefs.setPin(pin); app.prefs.lockMode = if (fp) "FINGERPRINT" else "PIN"; lockMode = app.prefs.lockMode; setPinFor = null })
                }
            }
            composable(R2.TXN, arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("cat") { type = NavType.BoolType; defaultValue = false })) { e ->
                TxDetailScreen(e.arguments!!.getLong("id"), vm, e.arguments!!.getBoolean("cat"), onBack = { nav.popBackStack() })
            }
            composable(R2.ADD, arguments = listOf(navArgument("day") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                val day = e.arguments?.getString("day")?.let { LocalDate.parse(it) } ?: today
                AddFlow(day, txns, vm, onClose = { nav.popBackStack() })
            }
            composable(R2.REVIEW) {
                var timeSheet by remember { mutableStateOf(false) }
                ToCheckScreen(vm, pending, manual = manual, onChangeTime = { timeSheet = true }, onOpen = { nav.navigate(R2.txn(it)) }) { nav.popBackStack() }
                if (timeSheet) ReminderTimeSheet({ timeSheet = false }, sub = "A nudge to add the day’s spends. Pick when it suits you.") { timeSheet = false }
            }
            composable(R2.CATEGORY) { e ->
                CategoryDayScreen(e.arguments!!.getString("key")!!, LocalDate.parse(e.arguments!!.getString("a")!!), LocalDate.parse(e.arguments!!.getString("b")!!), txns, today,
                    vmPaid = { PaymentModes.of(it).name }, onBack = { nav.popBackStack() }, onOpenTxn = { nav.navigate(R2.txn(it)) })
            }
            composable(R2.CATEGORIES) { CategoriesScreen(vm, onBack = { nav.popBackStack() }, onOpen = { nav.navigate("catedit/$it") }) }
            composable(R2.CAT_EDIT) { e -> CategoryEditScreen(vm, e.arguments!!.getString("key")!!) { nav.popBackStack() } }
            composable(R2.RULES) { val rules by vm.rules.collectAsState(); RulesScreen(vm, rules) { nav.popBackStack() } }
            composable(R2.SMS) { SmsTrackingScreen(::hasSms, app.prefs.backfillMonths.toString() + " months imported", onBack = { nav.popBackStack() }, onManualHome = { nav.tab(R2.TODAY) }) }
            composable(R2.PAYMENT_MODES) { PaymentModesScreen(vm) { nav.popBackStack() } }
            composable(R2.LEGAL) { e ->
                when (e.arguments?.getString("page")) {
                    "terms" -> LegalScreen("Terms of use", "terms.html") { nav.popBackStack() }
                    "delete" -> LegalScreen("Delete your data", "delete-data.html") { nav.popBackStack() }
                    else -> LegalScreen("Privacy policy", "privacy.html") { nav.popBackStack() }
                }
            }
            composable(R2.DATA) { YourDataScreen { nav.popBackStack() } }
            composable(R2.BUDGETS) {
                Box(Modifier.fillMaxSize()) {
                    BudgetsScreen(vm, txns, budgets, today,
                        app.prefs.historyStartMillis.takeIf { it > 0 }?.let { Dates.date(it) })
                }
            }
            composable(R2.EXPORT) {
                val instruments by vm.instruments.collectAsState()
                ExportScreen(txns, instruments, budgets, today) { nav.popBackStack() }
            }
            composable(R2.BACKUP) { BackupScreen { nav.popBackStack() } }
            composable(R2.IMPORT) { ImportScreen(onBack = { nav.popBackStack() }, onActivity = { nav.popBackStack(); nav.navigate(R2.activity()) }) }
            composable(R2.NEW_SPENDS) { NewSpendsScreen(app.prefs) { nav.popBackStack() } }
        }
        androidx.compose.animation.AnimatedVisibility(
            tab, Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.slideInVertically(slide) { it },
            exit = androidx.compose.animation.slideOutVertically(slide) { it },
        ) { FloatingNav(route, Modifier, onTab = { nav.tab(it) }, onAdd = { nav.navigate(R2.add(today)) }) }
    }
}

private val tabRoutes = setOf(R2.TODAY, R2.SPENDING, R2.BUDGETS, R2.SETTINGS)

private fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.isTabSwitch() =
    initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

private fun NavHostController.tab(route: String) = navigate(route) {
    popUpTo(R2.TODAY) { saveState = false }
    launchSingleTop = true
}

/**
 * Bottom nav, option A "Cream chip" (Rohit, 2026-10-31): a dark floating pill of icon-only tabs; the
 * selected tab sits in a cream circle. Add is the breathing orange circle in the middle.
 */
@Composable
private fun FloatingNav(route: String?, modifier: Modifier, onTab: (String) -> Unit, onAdd: () -> Unit) {
    Row(
        modifier.navigationBarsPadding().padding(start = 56.dp, end = 56.dp, bottom = 14.dp).fillMaxWidth().height(68.dp)
            .shadow(24.dp, CircleShape, ambientColor = Color(0x4D161412), spotColor = Color(0x4D161412))
            .clip(CircleShape).background(K.ink).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NavItem(L.Home, "Home", route == R2.TODAY) { onTab(R2.TODAY) }
        NavItem(L.Bars, "Spending", route == R2.SPENDING) { onTab(R2.SPENDING) }
        BreathingAdd(onAdd)
        NavItem(L.ChartPie, "Budgets", route == R2.BUDGETS) { onTab(R2.BUDGETS) }
        NavItem(L.Settings, "Settings", route == R2.SETTINGS) { onTab(R2.SETTINGS) }
    }
}

/**
 * The nav's + button breathes (nav spec): a 2400 ms loop, scale 1.00 → 1.06 → 1.00, with the orange
 * glow growing from 2 to 8 dp at the peak. No halo (Rohit, 2026-10-31).
 * Pressing pauses it at 0.94. Static when system animations are off.
 */
@Composable
private fun BreathingAdd(onAdd: () -> Unit) {
    val context = LocalContext.current
    val animate = remember { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val loop = androidx.compose.animation.core.rememberInfiniteTransition(label = "breath")
    val t by loop.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(2400, easing = androidx.compose.animation.core.LinearEasing)), label = "t")
    val live = animate && !pressed
    // 0 → 1 → 0 across the cycle, eased like FastOutSlowIn.
    val wave = if (live) FastOutSlowInEasing.transform(if (t < 0.5f) t * 2 else (1 - t) * 2) else 0f
    val pressScale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "press")
    val scale = pressScale * (1f + 0.06f * wave)
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(56.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow((2f + 6f * wave).dp, CircleShape, ambientColor = K.brandOrange.copy(alpha = 0.25f + 0.30f * wave), spotColor = K.brandOrange.copy(alpha = 0.25f + 0.30f * wave))
                .clip(CircleShape).background(K.brandOrange)
                .clickable(interactionSource = source, indication = null, onClick = onAdd)
                .semantics { contentDescription = "Add a spend" },
            contentAlignment = Alignment.Center,
        ) { Icon(lucideAdd, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
    }
}

/** The Add plus at stroke 2.2, as in the nav spec. */
private val lucideAdd by lazy { app.expenseslog.ui.kit.lucide("Add", "M5 12h14", "M12 5v14", stroke = 2.2f) }

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by androidx.compose.animation.animateColorAsState(if (selected) Color(0xFFF4F1EE) else Color.Transparent, tween(200), label = "navBg")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) K.ink else Color(0xFF8E867F), tween(200), label = "navFg")
    Box(
        Modifier.size(50.dp).clip(CircleShape).background(bg)
            .selectable(selected = selected, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = fg, modifier = Modifier.size(22.dp)) }
}

/**
 * 1.2 Unlock with fingerprint: the locked page reuses the Home header and a grey card with blurred-out
 * bars, so it reads as Home waiting behind a lock. Android's own fingerprint prompt sits on top; while it
 * is not up (after Back, or coming back to the app) the same sheet is drawn here, with the sensor
 * circle pulsing (off with Remove animations). Tapping the circle asks again.
 */
@Composable
private fun FingerprintLock(ask: () -> Unit, onPin: () -> Unit, onCancel: () -> Unit) {
    val today = LocalDate.now()
    val calm = app.expenseslog.ui.l2.animationsOff(LocalContext.current)
    Box(Modifier.fillMaxSize().background(Color.White)) {
        app.expenseslog.ui.canvas.CanvasSized { Column(Modifier.fillMaxSize().padding(top = 62.dp, start = 22.dp, end = 22.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    app.expenseslog.ui.canvas.T(today.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH), 30, 600, L2.ink, ls = -0.03f, lh = 1.1f)
                    app.expenseslog.ui.canvas.T(today.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM", java.util.Locale.ENGLISH)), 14, 400, L2.t3)
                }
                app.expenseslog.ui.l2.L2RoundButton(L.Search, "Search your spends", onClick = ask)
            }
            Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp)).background(L2.grey).padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L.Lock, null, tint = L2.ink, modifier = Modifier.size(28.dp)) }
                VGap(18.dp)
                app.expenseslog.ui.canvas.T("Kharcha is locked", 22, 600, L2.ink, ls = -0.02f)
                VGap(10.dp)
                app.expenseslog.ui.canvas.T("Your spends stay hidden until you unlock.", 14, 400, L2.t2, align = androidx.compose.ui.text.style.TextAlign.Center, lh = 1.5f, modifier = Modifier.widthIn(max = 260.dp))
                VGap(24.dp)
                Row(Modifier.width(220.dp).height(40.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    listOf(14, 22, 10, 30, 18, 8, 26, 34, 12, 20, 16, 28, 10, 24).forEach { h ->
                        Box(Modifier.weight(1f).height(h.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).background(L2.handle))
                    }
                }
            }
        } }
        // The sheet, as Android draws it (1.2). The system prompt covers it while it is up.
        Box(Modifier.fillMaxSize().background(Color(0x5214171C)))
        app.expenseslog.ui.canvas.CanvasSized { Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .shadow(24.dp, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Color.White)
            .navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp, 4.dp).clip(CircleShape).background(L2.handle))
            VGap(24.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                app.expenseslog.ui.l2.KharchaMark(22.dp); app.expenseslog.ui.canvas.T("Kharcha", 13, 400, L2.t3)
            }
            VGap(12.dp)
            app.expenseslog.ui.canvas.T("Unlock Kharcha", 22, 600, L2.ink, ls = -0.02f)
            VGap(6.dp)
            app.expenseslog.ui.canvas.T("Touch the fingerprint sensor", 14, 400, L2.t2)
            VGap(24.dp)
            app.expenseslog.ui.l2.PulseCircle(76, animate = !calm, onClick = ask) { Icon(L.Fingerprint, "Unlock with fingerprint", tint = L2.ink, modifier = Modifier.size(36.dp)) }
            VGap(24.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                app.expenseslog.ui.l2.L2Button("Use PIN", app.expenseslog.ui.l2.L2Btn.GREY, 52, modifier = Modifier.weight(1f), onClick = onPin)
                app.expenseslog.ui.l2.L2Button("Cancel", app.expenseslog.ui.l2.L2Btn.TEXT, 52, modifier = Modifier.weight(1f), onClick = onCancel)
            }
        } }
    }
}

@Composable
private fun SetPin(onDone: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.ui.window.Dialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        PinPad(if (first == null) "Choose a 4-digit PIN" else "Enter it again", "Just for this app", error, onPin = { pin ->
            when {
                first == null -> { first = pin; error = null }
                first == pin -> onDone(pin)
                else -> { first = null; error = "PINs didn't match. Choose again." }
            }
        })
    }
}

/** 1.2, 1.3, 1.3b, 1.3c. */
@Composable
private fun LockGate(activity: MainActivity, lockMode: String, onUnlocked: () -> Unit, onForgot: () -> Unit) {
    val prefs = LocalContext.current.app.prefs
    val fp = lockMode == "FINGERPRINT" && activity.fingerprintAvailable()
    var usePin by remember { mutableStateOf(!fp) }
    var error by remember { mutableStateOf<String?>(null) }
    var forgot by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var until by remember { mutableStateOf(prefs.pinWaitUntil) }
    fun good() { prefs.pinFails = 0; prefs.pinWaitUntil = 0; onUnlocked() }
    fun ask() = activity.askFingerprint(onPin = { usePin = true }, onCancel = {}) { good() }
    // Ask each time the lock comes to the front (first open, and coming back to the app). On start, not
    // resume: the prompt itself can pause the activity, and Back on it must leave the drawn sheet showing.
    androidx.lifecycle.compose.LifecycleStartEffect(usePin) { if (fp && !usePin) ask(); onStopOrDispose {} }
    LaunchedEffect(until) { while (System.currentTimeMillis() < until) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(250) }; now = System.currentTimeMillis() }
    if (!usePin) { FingerprintLock(ask = ::ask, onPin = { usePin = true }, onCancel = { activity.moveTaskToBack(true) }); return }
    val left = ((until - now + 999) / 1000).coerceAtLeast(0)
    PinPad("Enter your PIN", "The 4-digit code for Kharcha", error, onPin = { pin ->
        if (prefs.checkPin(pin)) good() else {
            val n = prefs.pinFails + 1; prefs.pinFails = n; error = "Wrong PIN. Try again."
            if (n >= 5) { val w = when (n) { 5 -> 30_000L; 6 -> 60_000L; 7 -> 300_000L; else -> 900_000L }; until = System.currentTimeMillis() + w; prefs.pinWaitUntil = until; now = System.currentTimeMillis() }
        }
    }, onFingerprint = if (fp) ({ usePin = false }) else null, onForgot = { forgot = true },
        waitLine = if (left > 0) "%d:%02d".format(left / 60, left % 60) else null, fails = prefs.pinFails, mark = true)
    if (forgot) app.expenseslog.ui.kit.KSheet({ forgot = false }) { app.expenseslog.ui.canvas.CanvasSized { Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        app.expenseslog.ui.canvas.T("Forgot your PIN?", 22, 600, L2.ink, ls = -0.02f)
        app.expenseslog.ui.canvas.T("Unlock with your phone's own screen lock instead. Then Kharcha asks you to set a new PIN.", 15, 400, L2.t2, lh = 1.5f)
        Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).background(L2.track.bg).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L.Shield, null, tint = L2.track.fg, modifier = Modifier.size(19.dp)) }
            Column(Modifier.padding(top = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                app.expenseslog.ui.canvas.T("Your spends stay exactly as they are", 15, 600, L2.ink)
                app.expenseslog.ui.canvas.T("Nothing is deleted or reset.", 13, 400, L2.track.t2, lh = 1.45f)
            }
        }
        VGap(6.dp)
        app.expenseslog.ui.l2.L2Button("Use phone screen lock") { forgot = false; activity.askScreenLock({ AppToast.show("This phone has no screen lock set up.", long = true) }) { prefs.pinFails = 0; prefs.pinWaitUntil = 0; onForgot() } }
        app.expenseslog.ui.l2.L2Button("Cancel", app.expenseslog.ui.l2.L2Btn.TEXT, 48) { forgot = false }
    } } }
}

/**
 * First launch: Welcome, privacy promise, then SMS or manual. SMS: explainer, Android permission,
 * notifications, import, categories, app lock, backup. Manual (or SMS refused): manual set-up, then the same last three.
 */
@Composable
private fun Onboarding(activity: MainActivity, vm: KharchaViewModel, hasSms: () -> Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    var step by rememberSaveable { mutableIntStateOf(0) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var reminder by rememberSaveable { mutableStateOf(true) }
    var setPinFor by remember { mutableStateOf<Boolean?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasSms()) { denied = false; Tracking.setManual(context, false); BackfillWorker.enqueue(context); step = 11 }
        else { denied = true; Tracking.setManual(context, true); step = 22 }
    }
    fun afterNotifications() { app.prefs.notificationStepDone = true; step = if (!app.prefs.manualMode && hasSms()) 2 else 40 }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { afterNotifications() }
    fun finish() { app.prefs.onboardingDone = true; onDone() }
    // Honest step counter (L2 rules): 8 on the SMS path, 6 when adding spends yourself, 7 after SMS is refused.
    val manualPath = app.prefs.manualMode
    val total = when { denied -> 7; manualPath && step != 1 && step != 11 && step != 2 -> 6; else -> 8 }
    val progress: Pair<Int, Int>? = when (step) {
        20 -> 1; 21 -> 2; 1 -> 3; 11 -> 4; 2 -> 5
        22 -> if (denied) 4 else 3
        40 -> if (denied) 5 else if (total == 6) 4 else 6
        3 -> if (denied) 6 else if (total == 6) 5 else 7
        42 -> if (denied) 7 else if (total == 6) 6 else 8
        else -> null
    }?.let { it to total }
    val back: (() -> Unit)? = when (step) { 20 -> ({ step = 0 }); 21 -> ({ step = 20 }); 1 -> ({ step = 21 }); 22 -> ({ step = if (denied) 1 else 21 }); 11 -> ({ step = 1 }); 2 -> ({ step = 11 }); 40 -> ({ step = if (manualPath) 22 else 2 }); 3 -> ({ step = 40 }); 42 -> ({ step = 3 }); else -> null }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalOnbProgress provides progress,
        LocalOnbBack provides back,
    ) {
    // Onboarding step ids aren't in visiting order, so direction comes from this list.
    val stepOrder = listOf(0, 30, 20, 21, 1, 22, 11, 2, 40, 3, 42)
    androidx.compose.animation.AnimatedContent(step, label = "onboarding", transitionSpec = {
        pushPop(stepOrder.indexOf(targetState) >= stepOrder.indexOf(initialState))
    }) { current ->
    when (current) {
        0 -> WelcomeL2(onStart = { step = 20 }, onRestore = { step = 30 })
        30 -> OnbRestoreScreen(onBack = { step = 0 }, onRestored = { step = 1 })
        20 -> PrivacyL2 { step = 21 }
        21 -> ChooseL2 { manual ->
            if (manual) { denied = false; Tracking.setManual(context, true); step = 22 } else { Tracking.setManual(context, false); step = 1 }
        }
        22 -> ManualL2(denied,
            onContinue = { app.prefs.dailyReminder = true; if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else step = 40 },
            onTryAgain = if (denied) ({ step = 1 }) else null)
        1 -> ExplainerL2(
            onAllow = { launcher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)) },
            onMyself = { denied = false; Tracking.setManual(context, true); step = 22 },
        )
        11 -> NotificationsL2(
            onAllow = {
                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else afterNotifications()
            },
            onNotNow = { afterNotifications() },
        )
        2 -> {
            val infos by WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveDataCompat(BackfillWorker.NAME)
            val txns by vm.txns.collectAsState()
            val instruments by vm.instruments.collectAsState()
            val info = infos?.firstOrNull()
            val done = info?.state == WorkInfo.State.SUCCEEDED
            val p = info?.progress
            val total = p?.getInt(BackfillWorker.PROGRESS_TOTAL, 0) ?: 0
            val doneN = p?.getInt(BackfillWorker.PROGRESS_DONE, 0) ?: 0
            val at = p?.getLong(BackfillWorker.PROGRESS_AT, 0L) ?: 0L
            ImportL2(
                ImportState(
                    found = txns.size,
                    fraction = if (done) 1f else if (total > 0) doneN.toFloat() / total else 0.05f,
                    upTo = if (at > 0) Dates.dayMonth(Dates.date(at)) else null,
                    done = done,
                    cats = txns.filter { Ledger.isSpend(it) && it.categoryKey != "uncategorized" }.groupingBy { it.categoryKey }.eachCount().entries.sortedByDescending { it.value }.take(4).map { it.key to it.value },
                    accounts = instruments.map { i -> (KharchaViewModel.shortBank(i.bank) + if (i.type.contains("CARD")) " card ••" + i.last4 else " ••" + i.last4) to txns.count { it.instrumentId == i.id } }
                        .sortedByDescending { it.second },
                ),
            ) { step = 40 }
        }
        40 -> CategoriesL2(vm) { step = 3 }
        42 -> OnbBackupScreen(onDone = { finish() })
        else -> {
            LockChoiceL2(activity.fingerprintAvailable(), onTurnOn = { fp -> setPinFor = fp }, onSkip = { step = 42 })
            setPinFor?.let { fp -> SetPin { pin -> app.prefs.setPin(pin); app.prefs.lockMode = if (fp) "FINGERPRINT" else "PIN"; setPinFor = null; step = 42 } }
        }
    }
    }
    }
}

@Composable
private fun WorkManager.getWorkInfosForUniqueWorkLiveDataCompat(name: String) =
    androidx.compose.runtime.produceState<List<WorkInfo>?>(null, name) {
        getWorkInfosForUniqueWorkFlow(name).collect { value = it }
    }

/** Settings › How you add spends: from bank SMS, or by yourself (manual-only mode). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SmsTrackingScreen(hasSms: () -> Boolean, monthsBanks: String, onBack: () -> Unit, onManualHome: () -> Unit) = app.expenseslog.ui.canvas.CanvasSized {
    val context = LocalContext.current
    val prefs = context.app.prefs
    val C = app.expenseslog.ui.canvas.C; val g = Color(0xFF5A6271)
    var manual by remember { mutableStateOf(prefs.manualMode) }
    var on by remember { mutableStateOf(hasSms()) }
    var ask by remember { mutableStateOf<Boolean?>(null) } // true = to manual, false = to SMS
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        on = hasSms()
        if (on) { Tracking.setManual(context, false); manual = false; prefs.backfillDone = false; BackfillWorker.enqueue(context) }
    }
    @Composable fun T(t: String, s: Int, w: Int = 400, c: Color = C.ink, m: Modifier = Modifier) = app.expenseslog.ui.canvas.T(t, s, w, c, lh = if (s <= 14) 1.45f else null, modifier = m)
    @Composable fun Radio(sel: Boolean) = Box(Modifier.size(24.dp).clip(CircleShape).background(if (sel) C.ink else C.white).then(if (sel) Modifier else Modifier.border(2.dp, Color(0xFFC5CAD3), CircleShape)), contentAlignment = Alignment.Center) { if (sel) Box(Modifier.size(9.dp).clip(CircleShape).background(C.white)) }
    Column(Modifier.fillMaxSize().background(C.ground).verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 8.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { app.expenseslog.ui.kit.CircleButton(L.KeyboardArrowLeft, "Back", onBack); T("How you add spends", 22, 600) }
        T(if (manual) "Right now you add spends yourself. SMS access is off." else if (on) "Right now Kharcha reads bank SMS. $monthsBanks." else "SMS access isn’t allowed right now. Pick bank SMS to allow it.", 14, 400, g, Modifier.padding(horizontal = 24.dp))
        listOf(false, true).forEach { m ->
            val sel = manual == m && (m || on)
            val s = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(s).background(C.white).border(if (sel) 2.dp else 0.dp, if (sel) C.ink else Color.Transparent, s).clickable { if (!sel) ask = m }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    app.expenseslog.ui.canvas.IconDisc(if (m) L.Pencil else L.Bolt, Color(0xFFF3F4F7), C.ink, 44, 22, 14)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        T(if (m) "I’ll add spends myself" else "Automatically from bank SMS", 17, 600)
                        if (!m) Box(Modifier.height(20.dp).clip(CircleShape).background(C.ink).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { T("Recommended", 11, 600, C.white) }
                    }
                    Radio(sel)
                }
                T(if (m) "No SMS access at all. You add each spend with the + button, in about five seconds." else "Kharcha reads only bank, card and UPI messages and sorts each spend for you. Your past 6 months fill in too.", 14, 400, g)
                if (!m) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("No typing", "OTPs never read", "Stays on your phone").forEach { Box(Modifier.height(28.dp).clip(CircleShape).background(C.line2).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { T(it, 12, 500) } }
                }
            }
        }
        T("Either way you can always add cash spends with +.", 13, 400, g, Modifier.padding(horizontal = 24.dp))
    }
    ask?.let { toManual ->
        app.expenseslog.ui.kit.KSheet({ ask = null }) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            app.expenseslog.ui.canvas.IconDisc(if (toManual) L.Pencil else L.Bolt, Color(0xFFF3F4F7), C.ink, 48, 22, 14)
            T(if (toManual) "Stop reading SMS?" else "Turn on SMS tracking?", 22, 600)
            T(if (toManual) "Everything already saved stays. Kharcha stops reading new messages, and you add spends yourself from now on. To remove the permission itself, open Android settings."
              else "Android will ask for SMS access. Kharcha can then fill in your past 6 months. Spends you added yourself stay, and the same spend from an SMS won’t be counted twice.", 15, 400, g)
            app.expenseslog.ui.canvas.CButton(if (toManual) "Switch to adding myself" else "Continue") {
                ask = null
                if (toManual) { Tracking.setManual(context, true); manual = true; onManualHome() } else launcher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS))
            }
            T(if (toManual) "Open Android settings" else "Not now", 15, 600, C.ink, Modifier.fillMaxWidth().clickable {
                ask = null
                if (toManual) context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)))
            }.padding(10.dp).wrapContentWidth())
        } } }
    }
}

@Composable
private fun YourDataScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(K.ground).verticalScroll(rememberScrollState())) {
        TopBar("Your data", onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
            listOf(
                "Everything stays on this phone" to "Kharcha has no server and no account. Your transactions never leave the device.",
                "Encrypted" to "The database is encrypted with a key kept in the phone's secure hardware.",
                "Only money messages" to "Bank, card and UPI SMS are read. OTPs and personal messages are skipped and never stored.",
                "No tracking" to "There are no ads, analytics or third-party SDKs that can see your spending.",
                "Not in cloud backups" to "Android backup and device transfer are switched off for Kharcha's data.",
            ).forEach { (t, b) ->
                KCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 16.dp) {
                    Text(t, style = KType.row, color = K.ink)
                    Text(b, style = KType.body, color = K.text2)
                }
            }
        }
    }
}
