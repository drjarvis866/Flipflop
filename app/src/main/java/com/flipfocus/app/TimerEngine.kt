package com.flipfocus.app

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Mode(val label: String) { POMODORO("Pomodoro"), DEEP("52 / 17"), COUNTDOWN("Countdown"), STOPWATCH("Stopwatch") }

class TimerEngine(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    private val boot = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
    private val sameBoot = store.p.getInt("boot", -1) == boot

    var config by mutableStateOf(store.load()); private set
    var mode by mutableStateOf(Mode.entries[store.p.getInt("mode", 0)]); private set
    var isBreak by mutableStateOf(store.p.getBoolean("break", false)); private set
    var running by mutableStateOf(sameBoot && store.p.getBoolean("running", false)); private set
    private var base by mutableLongStateOf(store.p.getLong("base", 0))
    private var startedAt = store.p.getLong("start", 0)
    private var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    var finished by mutableIntStateOf(0); private set

    val phased get() = mode == Mode.POMODORO || mode == Mode.DEEP
    val active get() = running || base > 0 || isBreak
    private val duration get() = 60_000L * when (mode) {
        Mode.POMODORO -> if (isBreak) config.rest else config.work
        Mode.DEEP -> if (isBreak) 17 else 52
        Mode.COUNTDOWN -> config.countdown
        Mode.STOPWATCH -> 0
    }
    private fun elapsed() = base + if (running) (now - startedAt).coerceAtLeast(0) else 0
    val seconds: Long get() = if (mode == Mode.STOPWATCH) elapsed() / 1000
        else ((duration - elapsed()).coerceAtLeast(0) + 999) / 1000

    init { viewModelScope.launch { while (true) { tick(); delay(200) } } }

    fun update(c: Config) { config = c; store.save(c) }

    fun toggle() {
        now = SystemClock.elapsedRealtime()
        if (running) base = elapsed() else startedAt = now
        running = !running
        save()
    }
    fun reset() { running = false; base = 0; isBreak = false; save() }
    fun skip() { running = false; base = 0; isBreak = !isBreak; save() }
    fun select(m: Mode) { mode = m; reset() }

    private fun tick() {
        now = SystemClock.elapsedRealtime()
        if (!running || mode == Mode.STOPWATCH || elapsed() < duration) return
        if (!isBreak) store.addSession((duration / 60_000).toInt())
        if (phased) skip() else reset()
        finished++
        alert()
    }

    private fun save() = store.p.edit()
        .putInt("mode", mode.ordinal).putBoolean("break", isBreak).putBoolean("running", running)
        .putLong("base", base).putLong("start", startedAt).putInt("boot", boot).apply()

    private fun alert() {
        runCatching {
            getApplication<Application>().getSystemService(Vibrator::class.java)
                .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 100, 180), -1))
        }
        viewModelScope.launch {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 400)
                delay(600)
                tone.release()
            }
        }
    }
}
