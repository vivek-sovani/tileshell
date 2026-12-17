package com.tileshell.feature.livetiles.health

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.colorTokens

/**
 * Health Connect's "how does this app use my data" screen, opened from Health Connect's own
 * permission settings (declared in app/src/healthConnect/AndroidManifest.xml). Plain words and
 * a link to the privacy policy.
 */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_NO
        val tokens = colorTokens(dark)
        val accent = TileAccents.forId("green")
        setContent {
            Column(Modifier.fillMaxSize().background(tokens.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("HEALTH CONNECT", color = tokens.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text("how tileshell uses it", color = tokens.fg, fontSize = 40.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                Text(
                    "tileshell's health hub reads your steps, sleep, heart rate and workouts (walks and runs, with their distance, speed, calories and route) from Health Connect, to show them on the hub and on its Start tile. " +
                        "when you allow it, it also saves the walks you record in tileshell to Health Connect, with their distance and route, so other apps can see them.\n\n" +
                        "everything is read only while the hub or Start is on screen, and kept on this phone. nothing is sent to a server, and nothing from Health Connect is put in tileshell's backups. " +
                        "you can switch each kind off in the hub's settings, or take the permissions away in Health Connect.",
                    color = tokens.fg, fontSize = 16.sp, lineHeight = 22.sp,
                )
                Text(
                    "privacy policy ›", color = accent, fontSize = 16.sp,
                    modifier = Modifier.padding(top = 18.dp).clickable {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
                    },
                )
            }
        }
    }

    private companion object {
        const val PRIVACY_URL = "https://vivek-sovani.github.io/tileshell/"
    }
}
