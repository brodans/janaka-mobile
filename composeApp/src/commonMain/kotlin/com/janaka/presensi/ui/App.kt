package com.janaka.presensi.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.janaka.presensi.domain.Session
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.JanakaTheme
import com.janaka.presensi.ui.theme.isDark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val LEAVE = "leave"
    const val LEAVE_FORM = "leave-form"
    const val PROFILE = "profile"
    const val PUNCH = "punch"
    const val ACTIVITY = "activity"
    const val SCHEDULE = "schedule"
    const val RECAP = "recap"
    const val ZONE = "zone"
    const val INFO = "info"
    const val NOTICES = "notices"
    const val SETTINGS = "settings"
    const val HELP = "help"
}

@Composable
fun Messages(flow: Flow<String>) {
    val snackbar = LocalSnackbar.current
    LaunchedEffect(flow) { flow.collect { snackbar.showSnackbar(it) } }
}

@Composable
fun JanakaApp(app: AppViewModel = koinViewModel()) {
    val prefs by app.preferences.collectAsStateWithLifecycle()
    val session by app.session.collectAsStateWithLifecycle()
    var intro by rememberSaveable { mutableStateOf(true) }
    val dark = isDark(prefs.theme)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { app.onForeground() }
    LaunchedEffect(session is Session.Active) { if (session is Session.Active) app.onForeground() }

    JanakaTheme(dark) {
        CompositionLocalProvider(LocalSnackbar provides remember { SnackbarHostState() }) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val stage = when {
                    intro || session is Session.Loading -> 0
                    session is Session.Active -> 2
                    else -> 1
                }
                AnimatedContent(stage, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) }) { s ->
                    when (s) {
                        0 -> SplashScreen { intro = false }
                        1 -> LoginScreen(app)
                        else -> Main(app, dark)
                    }
                }
                if (stage != 0) UpdateSheet(app)
            }
        }
    }
}

@Composable
private fun Main(app: AppViewModel, dark: Boolean) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    // Milik Main, sehingga pesan tetap tampil setelah layar formulir ditutup.
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val done: (String) -> Unit = { message ->
        nav.popBackStack()
        scope.launch { snackbar.showSnackbar(message) }
    }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    SystemBars(darkIcons = !dark && route != Routes.HOME && route != Routes.PUNCH && route != null)

    val bar: @Composable () -> Unit = { BottomBar(route, nav) }
    NavHost(
        nav, Routes.HOME,
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 } },
        // Layar lama tetap utuh di bawah, sehingga bar bawah tidak berkedip saat pindah tab.
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 12 } },
    ) {
        composable(Routes.HOME) { HomeScreen(app, bar) { nav.go(it) } }
        composable(Routes.HISTORY) { HistoryScreen(bar) { nav.go(it) } }
        composable(Routes.LEAVE) { LeaveScreen(bar) { nav.go(Routes.LEAVE_FORM) } }
        composable(Routes.LEAVE_FORM) { LeaveFormScreen(back, done) }
        composable(Routes.PROFILE) { ProfileScreen(app, bar) { nav.go(it) } }
        composable(Routes.PUNCH) {
            PunchScreen(back) { nav.popBackStack(); nav.go(Routes.ACTIVITY) }
        }
        composable(Routes.ACTIVITY) { ActivityScreen(back, done) }
        composable(Routes.SCHEDULE) { ScheduleScreen(back) }
        composable(Routes.RECAP) { RecapScreen(back) }
        composable(Routes.ZONE) { ZoneScreen(back) }
        composable(Routes.INFO) { InfoScreen(back) }
        composable(Routes.NOTICES) { NoticeScreen(back) }
        composable(Routes.SETTINGS) { SettingsScreen(app, back) }
        composable(Routes.HELP) { HelpScreen(back) }
    }
}

private val TABS = setOf(Routes.HOME, Routes.HISTORY, Routes.LEAVE, Routes.PROFILE)

private fun NavHostController.go(route: String) = navigate(route) {
    launchSingleTop = true
    if (route in TABS) {
        popUpTo(Routes.HOME) { saveState = true }
        restoreState = true
    }
}

@Composable
private fun BottomBar(route: String?, nav: NavHostController) {
    Box(contentAlignment = Alignment.TopCenter) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(top = 22.dp)) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().navigationBarsPadding().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tab(Icons.Rounded.Home, "Beranda", route == Routes.HOME, Modifier.weight(1f)) { nav.go(Routes.HOME) }
                    Tab(Icons.Rounded.History, "Riwayat", route == Routes.HISTORY, Modifier.weight(1f)) { nav.go(Routes.HISTORY) }
                    Column(
                        Modifier.weight(1f).height(66.dp).clickable(remember { MutableInteractionSource() }, null) { nav.go(Routes.PUNCH) }.padding(bottom = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                    ) { Text("Presensi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Tab(Icons.AutoMirrored.Rounded.EventNote, "Izin", route == Routes.LEAVE, Modifier.weight(1f)) { nav.go(Routes.LEAVE) }
                    Tab(Icons.Rounded.Person, "Profil", route == Routes.PROFILE, Modifier.weight(1f)) { nav.go(Routes.PROFILE) }
                }
            }
        }
        Box(
            Modifier.size(62.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(Brand.Gold)
                .clickable(role = Role.Button) { nav.go(Routes.PUNCH) }.semantics { contentDescription = "Mulai presensi" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.CameraAlt, null, Modifier.size(28.dp), tint = Brand.NavyDeep) }
    }
}

@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.height(66.dp).selectable(selected, remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) { Icon(icon, null, Modifier.size(22.dp), tint = color) }
        Text(label, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
