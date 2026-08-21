package com.sunlitlabs.rokidassistant.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.sunlitlabs.rokidassistant.glasses.HudCard
import com.sunlitlabs.rokidassistant.ui.theme.HudBackground
import com.sunlitlabs.rokidassistant.ui.theme.HudGreen

/**
 * Visually approximates the RV101's monochrome green HUD on a normal phone screen, so
 * HUD cards/notifications/streaming text/menus can be developed and demoed with zero
 * glasses hardware. Aspect ratio is a rough stand-in for the ~480x398-per-eye panel
 * documented in docs/ROKID_RESEARCH.md (exact figures are unconfirmed pending hardware).
 */
@Composable
fun HudSimulator(card: HudCard?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(480f / 398f)
            .background(HudBackground)
            .border(2.dp, HudGreen.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center,
    ) {
        if (card == null) {
            Text(
                text = "HUD OFF",
                color = HudGreen.copy(alpha = 0.3f),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelLarge,
            )
        } else {
            Column(modifier = Modifier.padding(16.dp)) {
                card.title?.let {
                    Text(
                        text = it,
                        color = HudGreen,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                card.lines.forEach { line ->
                    Text(
                        text = line,
                        color = HudGreen,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                card.footer?.let {
                    Text(
                        text = it,
                        color = HudGreen.copy(alpha = 0.6f),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
