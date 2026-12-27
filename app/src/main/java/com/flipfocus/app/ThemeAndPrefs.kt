package com.flipfocus.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import java.time.LocalDate

enum class Palette(val label: String, val bg: Color, val tile: Color, val ink: Color, val accent: Color) {
    OBSIDIAN("Obsidian", Color(0xFF000000), Color(0xFF141414), Color(0xFFE8E6E1), Color(0xFFD97742)),
    PAPER("Warm Paper", Color(0xFFF2EFE9), Color(0xFFE5E0D5), Color(0xFF1E1D1B), Color(0xFF8C3B2B)),
    SLATE("Graphite", Color(0xFF111315), Color(0xFF1B1E22), Color(0xFFD4D7DC), Color(0xFF7FA08E))
}
enum class Face(val label: String) { FLIP("Flip"), ANALOG("Analog"), HYBRID("Hybrid") }

data class Config(
    val palette: Palette = Palette.OBSIDIAN, val face: Face = Face.FLIP,
    val h24: Boolean = true, val seconds: Boolean = false, val keepOn: Boolean = true,
    val work: Int = 25, val rest: Int = 5, val countdown: Int = 30
)

class Store(context: Context) {
    val p = context.getSharedPreferences("clock", Context.MODE_PRIVATE)

    fun load() = Config(
        Palette.entries[p.getInt("palette", 0)], Face.entries[p.getInt("face", 0)],
        p.getBoolean("h24", true), p.getBoolean("seconds", false), p.getBoolean("keepOn", true),
        p.getInt("work", 25), p.getInt("rest", 5), p.getInt("countdown", 30)
    )
    fun save(c: Config) = p.edit()
        .putInt("palette", c.palette.ordinal).putInt("face", c.face.ordinal)
        .putBoolean("h24", c.h24).putBoolean("seconds", c.seconds).putBoolean("keepOn", c.keepOn)
        .putInt("work", c.work).putInt("rest", c.rest).putInt("countdown", c.countdown).apply()

    fun today(): Pair<Int, Int> =
        if (p.getString("day", "") == LocalDate.now().toString())
            p.getInt("sessions", 0) to p.getInt("minutes", 0) else 0 to 0

    fun addSession(min: Int) {
        val (s, m) = today()
        p.edit().putString("day", LocalDate.now().toString())
            .putInt("sessions", s + 1).putInt("minutes", m + min).apply()
    }
}
