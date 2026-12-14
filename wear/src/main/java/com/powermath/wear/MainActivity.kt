package com.powermath.wear

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.powermath.math.AngleMode
import com.powermath.math.ResultMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("mathlab_watch", Context.MODE_PRIVATE)
        setContent { WatchApp(prefs) }
    }
}

/** Angle unit and result mode survive closing the app. */
internal fun loadSettings(prefs: SharedPreferences): CalcUi {
    val angle = try { AngleMode.valueOf(prefs.getString("angle", "DEG") ?: "DEG") } catch (e: IllegalArgumentException) { AngleMode.DEG }
    val mode = try { ResultMode.valueOf(prefs.getString("mode", "EXACT") ?: "EXACT") } catch (e: IllegalArgumentException) { ResultMode.EXACT }
    return CalcUi(angle = angle, mode = mode)
}

internal fun saveSettings(prefs: SharedPreferences, ui: CalcUi) {
    prefs.edit().putString("angle", ui.angle.name).putString("mode", ui.mode.name).apply()
}
