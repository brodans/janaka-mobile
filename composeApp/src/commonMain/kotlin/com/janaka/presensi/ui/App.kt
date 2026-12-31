@file:OptIn(FlowPreview::class)

package com.janaka.presensi.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.read
import com.janaka.presensi.domain.NetworkKind
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.Session
import com.janaka.presensi.ui.account.AboutScreen
import com.janaka.presensi.ui.account.CareerScreen
import com.janaka.presensi.ui.account.HelpScreen
import com.janaka.presensi.ui.account.IdCardScreen
import com.janaka.presensi.ui.account.LockScreen
import com.janaka.presensi.ui.account.OnboardingScreen
import com.janaka.presensi.ui.account.OutboxScreen
import com.janaka.presensi.ui.account.PinSetupScreen
import com.janaka.presensi.ui.account.ProfileScreen
import com.janaka.presensi.ui.account.ReadinessScreen
import com.janaka.presensi.ui.account.SettingsScreen
import com.janaka.presensi.ui.activity.ActivityScreen
import com.janaka.presensi.ui.components.LocalHaptics
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.components.Motion
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.ProvideHaptics
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.pressable
import com.janaka.presensi.ui.home.HomeScreen
import com.janaka.presensi.ui.home.ServicesScreen
import com.janaka.presensi.ui.info.InfoReaderScreen
import com.janaka.presensi.ui.info.InfoScreen
import com.janaka.presensi.ui.info.NoticeScreen
import com.janaka.presensi.ui.info.ZoneScreen
import com.janaka.presensi.ui.leave.LeaveDetailScreen
import com.janaka.presensi.ui.leave.LeaveFormScreen
import com.janaka.presensi.ui.leave.LeaveScreen
import com.janaka.presensi.ui.performance.PerformanceScreen
import com.janaka.presensi.ui.performance.TaskFormScreen
import com.janaka.presensi.ui.performance.TasksScreen
import com.janaka.presensi.ui.records.ActivityDetailScreen
import com.janaka.presensi.ui.records.DayDetailScreen
import com.janaka.presensi.ui.records.HistoryScreen
import com.janaka.presensi.ui.records.RecapScreen
import com.janaka.presensi.ui.records.ScheduleScreen
import com.janaka.presensi.ui.records.StatisticsScreen
import com.janaka.presensi.ui.records.YearScreen
import com.janaka.presensi.ui.team.ApprovalScreen
import com.janaka.presensi.ui.team.MemberScreen
import com.janaka.presensi.ui.team.MembersScreen
import com.janaka.presensi.ui.team.TeamScreen
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.JanakaTheme
import com.janaka.presensi.ui.theme.isDark
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val LEAVE = "leave"
    const val PROFILE = "profile"
    const val SERVICES = "services"
    const val LEAVE_FORM = "leave-form"
    const val PUNCH = "punch"
    const val ACTIVITY = "activity"
    const val SCHEDULE = "schedule"
    const val RECAP = "recap"
    const val YEAR = "year"
    const val STATISTICS = "statistics"
    const val PERFORMANCE = "performance"
    const val TASKS = "tasks"
    const val TASK_FORM = "task-form"
    const val ZONE = "zone"
    const val INFO = "info"
    const val NOTICES = "notices"
    const val SETTINGS = "settings"
    const val PIN = "pin"
    const val OUTBOX = "outbox"
    const val READINESS = "readiness"
    const val ID_CARD = "id-card"
    const val CAREER = "career"
    const val HELP = "help"
    const val ABOUT = "about"
    const val TEAM = "team"
    const val MEMBERS = "members"
    const val APPROVAL = "approval"

    fun day(day: String) = "day/$day"

    fun activity(day: String, id: String) = "activity/$day/$id"

    fun leave(id: String) = "leave/$id"

    fun info(id: String) = "info/$id"

    fun member(id: String) = "member/$id"

    val TABS = listOf(HOME, HISTORY, LEAVE, PROFILE)

    /** Tujuan yang boleh dibuka dari pintasan, widget, dan notifikasi. */
    val EXTERNAL = setOf(HOME, PUNCH, ACTIVITY, LEAVE_FORM, HISTORY, NOTICES, OUTBOX)
}

private fun NavBackStackEntry.arg(name: String): String =
    arguments?.read { getStringOrNull(name) }.orEmpty()

@Composable
fun Messages(flow: Flow<String>) {
    val snackbar = LocalSnackbar.current
    LaunchedEffect(flow) { flow.collect { snackbar.showSnackbar(it) } }
}

private enum class Stage {
    SPLASH,
    INTRO,
    LOGIN,
    LOCK,
    MAIN,
}

/** [target] berisi tujuan dari pintasan atau widget; [onTargetOpened] mengosongkannya. */
@Composable
fun JanakaApp(
    target: String? = null,
    onTargetOpened: () -> Unit = {},
    app: AppViewModel = koinViewModel(),
) {
    val prefs by app.preferences.collectAsStateWithLifecycle()
    val session by app.session.collectAsStateWithLifecycle()
    val locked by app.locked.collectAsStateWithLifecycle()
    var splash by rememberSaveable { mutableStateOf(true) }
    val dark = isDark(prefs.theme)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { app.onForeground() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { app.lockIfAway() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { app.onBackground() }
    LaunchedEffect(session::class) {
        if (session is Session.Active) app.onForeground()
        // PIN milik akun yang sudah keluar tidak boleh mengunci akun berikutnya.
        if (session is Session.SignedOut && prefs.appLock) app.disableLock()
    }

    JanakaTheme(dark) {
        CompositionLocalProvider(LocalSnackbar provides remember { SnackbarHostState() }) {
            ProvideHaptics(prefs.haptics) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val stage =
                        when {
                            splash || session is Session.Loading -> Stage.SPLASH
                            !prefs.onboarded -> Stage.INTRO
                            session !is Session.Active -> Stage.LOGIN
                            locked -> Stage.LOCK
                            else -> Stage.MAIN
                        }
                    AnimatedContent(
                        stage,
                        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                    ) { s ->
                        when (s) {
                            Stage.SPLASH -> SplashScreen { splash = false }
                            Stage.INTRO -> OnboardingScreen(app::finishOnboarding)
                            Stage.LOGIN -> LoginScreen(app)
                            Stage.LOCK -> LockScreen(app)
                            Stage.MAIN -> Main(app, dark, target, onTargetOpened)
                        }
                    }
                    if (stage == Stage.LOGIN || stage == Stage.MAIN) UpdateSheet(app)
                }
            }
        }
    }
}

private val BAR_HEIGHT = 88.dp

@Composable
private fun Main(app: AppViewModel, dark: Boolean, target: String?, onTargetOpened: () -> Unit) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.go(it) }
    // Milik Main, sehingga pesan tetap tampil setelah layar formulir ditutup.
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val done: (String) -> Unit = { message ->
        nav.popBackStack()
        scope.launch { snackbar.showSnackbar(message) }
    }
    val session by app.session.collectAsStateWithLifecycle()
    val me = rememberUpdatedState((session as? Session.Active)?.profile)
    val isStaff = me.value?.isStaff == true
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val immersive = route == Routes.PUNCH || route == Routes.PIN
    // Kepala Beranda berwarna gelap; setelah digulir lewat, ikon status bar harus ikut berganti.
    var heroVisible by remember { mutableStateOf(true) }
    val overHero = route == Routes.HOME && heroVisible
    SystemBars(
        darkIcons = !dark && route != null && !overHero && !immersive,
        darkNavigation = !dark && !immersive,
    )
    LaunchedEffect(Unit) {
        // Perpindahan Wi-Fi ke seluler sempat terputus sesaat; yang diberitahukan hanya hasilnya.
        app.network
            .map { it.kind }
            .debounce(1_500)
            .distinctUntilChanged()
            .drop(1)
            .collect {
                snackbar.showSnackbar(
                    if (it == NetworkKind.NONE) "Internet terputus. Data tetap disimpan di HP."
                    else "Tersambung lewat ${it.label}."
                )
            }
    }
    LaunchedEffect(target, route != null) {
        if (target == null || route == null) return@LaunchedEffect
        if (target in Routes.EXTERNAL) nav.go(target)
        onTargetOpened()
    }

    Box(Modifier.fillMaxSize()) {
        // Bar bawah digambar sekali di atas semua layar; layar tab hanya menyisakan tempatnya.
        val room: @Composable () -> Unit = {
            Spacer(Modifier.navigationBarsPadding().height(BAR_HEIGHT))
        }
        NavHost(
            nav,
            Routes.HOME,
            enterTransition = {
                if (betweenTabs())
                    fadeIn(tween(Motion.NORMAL)) + scaleIn(tween(Motion.NORMAL), 0.985f)
                else
                    slideInHorizontally(tween(Motion.NORMAL, easing = FastOutSlowInEasing)) {
                        it / 5
                    } + fadeIn(tween(Motion.FAST))
            },
            // Layar lama tetap utuh di bawah layar baru, sehingga tidak ada kedipan latar.
            exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = {
                if (betweenTabs()) fadeOut(tween(Motion.FAST))
                else
                    slideOutHorizontally(tween(Motion.NORMAL, easing = FastOutSlowInEasing)) {
                        it / 5
                    } + fadeOut(tween(Motion.FAST))
            },
        ) {
            composable(Routes.HOME) { HomeScreen(app, { heroVisible = it }, room, go) }
            composable(Routes.HISTORY) { HistoryScreen(app, room, go) }
            composable(Routes.LEAVE) { LeaveScreen(app, room, go) }
            composable(Routes.PROFILE) { ProfileScreen(app, room, go) }
            composable(Routes.SERVICES) { ServicesScreen(back, go) }
            composable(Routes.PUNCH) {
                PunchScreen(back) {
                    nav.popBackStack()
                    nav.go(Routes.ACTIVITY)
                }
            }
            composable(Routes.ACTIVITY) { ActivityScreen(back, done) }
            records(back, go)
            work(back, go, done)
            account(app, back, go, done)
            // Yang ditangkap hanya perannya, supaya perubahan profil tidak membangun ulang
            // navigasi.
            if (isStaff) staff({ me.value }, back, go)
        }
        AnimatedVisibility(
            route == null || route in Routes.TABS,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(Motion.NORMAL)) { it } + fadeIn(tween(Motion.FAST)),
            exit = slideOutVertically(tween(Motion.NORMAL)) { it } + fadeOut(tween(Motion.FAST)),
        ) {
            BottomBar(route ?: Routes.HOME, go)
        }
    }
}

private fun NavGraphBuilder.records(back: () -> Unit, go: (String) -> Unit) {
    composable("day/{day}") { DayDetailScreen(it.arg("day"), back, go) }
    composable("activity/{day}/{id}") { ActivityDetailScreen(it.arg("day"), it.arg("id"), back) }
    composable(Routes.SCHEDULE) { ScheduleScreen(back) }
    composable(Routes.RECAP) { RecapScreen(back, go) }
    composable(Routes.YEAR) { YearScreen(back, go) }
    composable(Routes.STATISTICS) { StatisticsScreen(back) }
    composable(Routes.ZONE) { ZoneScreen(back) }
}

private fun NavGraphBuilder.work(back: () -> Unit, go: (String) -> Unit, done: (String) -> Unit) {
    composable(Routes.PERFORMANCE) { PerformanceScreen(back, go) }
    composable(Routes.TASKS) { TasksScreen(back) { go(Routes.TASK_FORM) } }
    composable(Routes.TASK_FORM) { TaskFormScreen(back, done) }
    composable(Routes.LEAVE_FORM) { LeaveFormScreen(back, done) }
    composable("leave/{id}") { LeaveDetailScreen(it.arg("id"), back) }
    composable(Routes.INFO) { InfoScreen(back, go) }
    composable("info/{id}") { InfoReaderScreen(it.arg("id"), back) }
    composable(Routes.NOTICES) { NoticeScreen(back, go) }
}

private fun NavGraphBuilder.account(
    app: AppViewModel,
    back: () -> Unit,
    go: (String) -> Unit,
    done: (String) -> Unit,
) {
    composable(Routes.SETTINGS) { SettingsScreen(app, back, go) }
    composable(Routes.PIN) { PinSetupScreen(app, back, done) }
    composable(Routes.OUTBOX) { OutboxScreen(app, back) }
    composable(Routes.READINESS) { ReadinessScreen(back) }
    composable(Routes.ID_CARD) { IdCardScreen(back) }
    composable(Routes.CAREER) { CareerScreen(back) }
    composable(Routes.HELP) { HelpScreen(back, go) }
    composable(Routes.ABOUT) { AboutScreen(app, back) }
}

/** Didaftarkan hanya untuk peran admin. Server tetap memeriksa setiap permintaan. */
private fun NavGraphBuilder.staff(me: () -> Profile?, back: () -> Unit, go: (String) -> Unit) {
    composable(Routes.TEAM) { TeamScreen(back, go) }
    composable(Routes.MEMBERS) { MembersScreen(back, go) }
    composable("member/{id}") { MemberScreen(it.arg("id"), me(), back) }
    composable(Routes.APPROVAL) { ApprovalScreen(me(), back) }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.route in Routes.TABS && targetState.destination.route in Routes.TABS

private fun NavHostController.go(route: String) =
    navigate(route) {
        launchSingleTop = true
        if (route in Routes.TABS) {
            popUpTo(Routes.HOME) { saveState = true }
            restoreState = true
        }
    }

private class TabItem(val route: String, val label: String, val icon: ImageVector)

private val TAB_ITEMS =
    listOf(
        TabItem(Routes.HOME, "Beranda", Icons.Rounded.Home),
        TabItem(Routes.HISTORY, "Riwayat", Icons.Rounded.History),
        null,
        TabItem(Routes.LEAVE, "Izin", Icons.AutoMirrored.Rounded.EventNote),
        TabItem(Routes.PROFILE, "Profil", Icons.Rounded.Person),
    )

@Composable
private fun BottomBar(route: String, go: (String) -> Unit) {
    val haptics = LocalHaptics.current
    Box(contentAlignment = Alignment.TopCenter) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(top = 22.dp),
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().height(65.dp)) {
                    val slot = maxWidth / TAB_ITEMS.size
                    val at = TAB_ITEMS.indexOfFirst { it?.route == route }.coerceAtLeast(0)
                    val x by
                        animateDpAsState(
                            slot * at + (slot - 54.dp) / 2,
                            spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
                        )
                    Box(
                        Modifier.offset { IntOffset(x.roundToPx(), 9.dp.roundToPx()) }
                            .size(54.dp, 30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Row(Modifier.fillMaxSize()) {
                        TAB_ITEMS.forEach { t ->
                            if (t == null)
                                Column(
                                    Modifier.weight(1f)
                                        .fillMaxHeight()
                                        .clickable(remember { MutableInteractionSource() }, null) {
                                            go(Routes.PUNCH)
                                        }
                                        .padding(bottom = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    MutedText(
                                        "Presensi",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            else
                                TabButton(t, t.route == route, Modifier.weight(1f)) {
                                    haptics?.tick()
                                    go(t.route)
                                }
                        }
                    }
                }
            }
        }
        Box(
            Modifier.size(62.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Brand.Gold)
                .pressable {
                    haptics?.confirm()
                    go(Routes.PUNCH)
                }
                .semantics { contentDescription = "Mulai presensi" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.CameraAlt, null, Modifier.size(28.dp), tint = Brand.NavyDeep)
        }
    }
}

@Composable
private fun TabButton(t: TabItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    Column(
        modifier
            .fillMaxHeight()
            .selectable(
                selected,
                remember { MutableInteractionSource() },
                null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(top = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(t.icon, null, Modifier.size(22.dp), tint = color)
        Text(
            t.label,
            Modifier.padding(top = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
