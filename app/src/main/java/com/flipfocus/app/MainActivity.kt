package com.flipfocus.app

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val vm: TimerEngine by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setContent {
            SideEffect {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (vm.config.keepOn) window.addFlags(flag) else window.clearFlags(flag)
            }
            App(vm)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun App(vm: TimerEngine) {
    val c = vm.config
    val pal = c.palette
    val haptic = LocalHapticFeedback.current
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var controls by rememberSaveable { mutableStateOf(true) }
    var focus by rememberSaveable { mutableStateOf(vm.active) }
    var sheet by remember { mutableStateOf(false) }
    var seen by rememberSaveable { mutableIntStateOf(vm.finished) }
    var wall by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) { wall = LocalDateTime.now(); delay(1000 - System.currentTimeMillis() % 1000) }
    }
    LaunchedEffect(vm.running, controls, sheet) {
        if (vm.running && controls && !sheet) { delay(4000); controls = false }
    }
    LaunchedEffect(vm.finished) {
        if (vm.finished > seen) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); controls = true }
        seen = vm.finished
    }

    fun two(n: Long) = "%02d".format(n)
    val s = vm.seconds
    val values = if (focus) {
        if (s >= 3600) listOf("${s / 3600}", two(s / 60 % 60), two(s % 60))
        else listOf(two(s / 60), two(s % 60))
    } else {
        val hour = if (c.h24) two(wall.hour.toLong()) else "${(wall.hour + 11) % 12 + 1}"
        listOfNotNull(hour, two(wall.minute.toLong()), if (c.seconds) two(wall.second.toLong()) else null)
    }
    val caption = if (focus) {
        vm.mode.label + if (vm.phased) (if (vm.isBreak) "   break" else "   focus") else ""
    } else {
        wall.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
            if (c.h24) "" else if (wall.hour < 12) "   am" else "   pm"
    }
    val shown by animateFloatAsState(if (controls) 1f else 0f, tween(220), label = "controls")
    fun tap(action: () -> Unit) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); action() }

    Box(
        Modifier.fillMaxSize().background(pal.bg)
            .clickable(remember { MutableInteractionSource() }, null) { controls = !controls }
    ) {
        Column(
            Modifier.fillMaxSize().displayCutoutPadding().padding(24.dp)
                .padding(bottom = (if (wide) 64.dp else 112.dp) * shown),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Label(caption, pal.ink.copy(alpha = 0.6f))
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp)) {
                when (c.face) {
                    Face.FLIP -> FlipCards(values, pal, Modifier.fillMaxSize())
                    Face.ANALOG -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogDial(pal, Modifier.weight(1f).fillMaxWidth())
                        if (focus) Label(values.joinToString(":"), pal.accent)
                    }
                    Face.HYBRID -> if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        AnalogDial(pal, Modifier.weight(1f).fillMaxHeight())
                        FlipCards(values, pal, Modifier.weight(1f).fillMaxHeight(0.5f), stack = false)
                    } else Column(Modifier.fillMaxSize()) {
                        AnalogDial(pal, Modifier.weight(2f).fillMaxWidth())
                        FlipCards(values, pal, Modifier.weight(1f).fillMaxWidth(), stack = false)
                    }
                }
            }
        }
        if (shown > 0.01f) {
            val dock = Modifier.align(Alignment.BottomCenter).padding(16.dp).alpha(shown)
            val transport: @Composable () -> Unit = {
                if (focus) Pill(pal) {
                    Btn(if (vm.running) "Pause" else if (vm.active) "Resume" else "Start", pal, true) { tap(vm::toggle) }
                    Btn("Reset", pal) { tap(vm::reset) }
                    if (vm.phased) Btn("Skip", pal) { tap(vm::skip) }
                }
            }
            val nav: @Composable () -> Unit = {
                Pill(pal) {
                    Btn(if (focus) "Clock" else "Focus", pal) { tap { focus = !focus } }
                    Btn(c.face.label, pal) { tap { vm.update(c.copy(face = Face.entries[(c.face.ordinal + 1) % 3])) } }
                    Btn("More", pal) { sheet = true }
                }
            }
            if (wide) Row(dock, horizontalArrangement = Arrangement.spacedBy(8.dp)) { transport(); nav() }
            else Column(dock, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { transport(); nav() }
        }
    }
    if (sheet) MoreSheet(vm, ::tap) { sheet = false }
}

@Composable
private fun Pill(pal: Palette, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.clip(CircleShape).background(pal.tile).padding(4.dp), content = content)

@Composable
private fun Btn(text: String, pal: Palette, on: Boolean = false, enabled: Boolean = true, click: () -> Unit) =
    Box(
        Modifier.clip(CircleShape).background(if (on) pal.accent else pal.tile)
            .clickable(enabled = enabled, onClick = click)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Label(text, (if (on) pal.bg else pal.ink).copy(alpha = if (enabled) 1f else 0.35f)) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreSheet(vm: TimerEngine, tap: (() -> Unit) -> Unit, close: () -> Unit) {
    val c = vm.config
    val pal = c.palette
    val (sessions, minutes) = remember(vm.finished) { vm.store.today() }

    @Composable
    fun Choices(content: @Composable RowScope.() -> Unit) =
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp), content = content)

    @Composable
    fun Stepper(name: String, value: Int, max: Int, set: (Int) -> Config) =
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Label("$name  $value min", pal.ink, Modifier.weight(1f))
            val step = if (value > 5) 5 else 1
            val down = if (value > 5) step else 1
            Btn("−", pal, enabled = !vm.active && value > 1) { tap { vm.update(set(value - down)) } }
            Btn("+", pal, enabled = !vm.active && value < max) {
                tap { vm.update(set((value + if (value >= 5) 5 else 1).coerceAtMost(max))) }
            }
        }

    ModalBottomSheet(onDismissRequest = close, containerColor = pal.tile, dragHandle = null) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Label("Today   $sessions sessions   $minutes min focused", pal.accent)
            Choices { Mode.entries.forEach { Btn(it.label, pal, vm.mode == it, !vm.active) { tap { vm.select(it) } } } }
            if (vm.active) Label("Reset the timer to change it", pal.ink.copy(alpha = 0.6f))
            Stepper("Work", c.work, 120) { c.copy(work = it) }
            Stepper("Break", c.rest, 60) { c.copy(rest = it) }
            Stepper("Countdown", c.countdown, 180) { c.copy(countdown = it) }
            Choices { Palette.entries.forEach { Btn(it.label, pal, pal == it) { tap { vm.update(c.copy(palette = it)) } } } }
            Choices {
                Btn("24 hour", pal, c.h24) { tap { vm.update(c.copy(h24 = !c.h24)) } }
                Btn("Seconds", pal, c.seconds) { tap { vm.update(c.copy(seconds = !c.seconds)) } }
                Btn("Keep screen on", pal, c.keepOn) { tap { vm.update(c.copy(keepOn = !c.keepOn)) } }
            }
        }
    }
}
