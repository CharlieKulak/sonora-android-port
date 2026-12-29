package org.sonorahq.sonora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.EqualizerPreset
import org.sonorahq.sonora.core.Service
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.layout.ScreenForm
import org.sonorahq.sonora.ui.layout.screenFormLabel
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette
import org.sonorahq.sonora.ui.theme.SonoraPalettes
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    controller: SonoraController,
    onPickService: (Service) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val ui by controller.uiSettings.collectAsState()
    val accounts by controller.accounts.collectAsState()
    val activeSlug by controller.activeAccountSlug.collectAsState()
    val services by controller.services.collectAsState()
    val corePrefs by controller.corePreferences.collectAsState()

    val activeScale = ui.manualScaleFor(layout.form)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.foreground,
            )
        }

        // 1. Retroid Pocket Duo Display & Scaling
        item(key = "scaling_card") {
            SettingsCard(title = "Display & Retroid Duo Scaling") {
                Text(
                    text = "Active screen: ${screenFormLabel(layout.form)} · ${layout.widthDp.roundToInt()}×${layout.heightDp.roundToInt()} dp (${String.format("%.2f", layout.aspectRatio)}:1)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                )
                Spacer(Modifier.height(6.dp))

                ToggleRow(
                    title = "Auto-calibrate for handheld screens",
                    subtitle = "Automatically tunes density for 4:3 (1280×960) and 16:9 (1920×1080) displays",
                    checked = ui.autoScaleHandheld,
                    onCheckedChange = { controller.preferences.setAutoScaleHandheld(it) },
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val label = when (layout.form) {
                        ScreenForm.DuoBottom4x3 -> "4:3 Bottom Screen Scale"
                        ScreenForm.DuoTop16x9 -> "16:9 Top Screen Scale"
                        ScreenForm.PortraitPhone -> "Portrait UI Scale"
                    }
                    Text(
                        text = "$label: ${(activeScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.foreground,
                    )
                    OutlinedButton(
                        onClick = { controller.preferences.setScaleFor(layout.form, 1.0f) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Slider(
                    value = activeScale,
                    onValueChange = { controller.preferences.setScaleFor(layout.form, it) },
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.progressBar,
                        inactiveTrackColor = palette.muted,
                    ),
                )
                Text(
                    text = "Saved per aspect ratio: 4:3 = ${(ui.scale4x3 * 100).roundToInt()}% · 16:9 = ${(ui.scale16x9 * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                )

                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = "Gamepad & shoulder shortcuts",
                    subtitle = "L1/R1 Prev/Next · Y Play/Pause · X Now Playing · D-pad navigate",
                    checked = ui.gamepadShortcuts,
                    onCheckedChange = { controller.preferences.setGamepadShortcuts(it) },
                )
            }
        }

        // 2. Accounts & Services
        item(key = "accounts_card") {
            SettingsCard(title = "Accounts & Streaming Services") {
                if (accounts.isNotEmpty()) {
                    accounts.forEach { acc ->
                        val isActive = acc.slug == activeSlug
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isActive) palette.primary.copy(alpha = 0.14f) else palette.muted.copy(alpha = 0.4f))
                                .clickable { controller.selectAccount(acc.slug) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.service,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isActive) palette.primary else palette.foreground,
                                )
                                Text(
                                    text = buildString {
                                        append(acc.name)
                                        if (!acc.authenticated) append(" (Guest)")
                                        if (acc.away) append(" · Offline")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedForeground,
                                )
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            IconButton(
                                onClick = { controller.signOut(acc.slug) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Logout,
                                    contentDescription = "Sign out",
                                    tint = palette.mutedForeground,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                Text(
                    text = "Add or sign in to a service:",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedForeground,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    services.forEach { svc ->
                        OutlinedButton(
                            onClick = { onPickService(svc) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(svc.name, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // 3. Appearance & Sonora Themes
        item(key = "theme_card") {
            SettingsCard(title = "Appearance & Themes") {
                ToggleRow(
                    title = "Adaptive cover-art accent",
                    subtitle = "Subtly tints surfaces using the currently playing album cover",
                    checked = ui.adaptiveTint,
                    onCheckedChange = { controller.preferences.setAdaptiveTint(it) },
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SonoraPalettes.All.forEach { p ->
                        val selected = ui.themeId == p.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.background)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.primary else p.border,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { controller.preferences.setTheme(p.id) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(p.primary)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = p.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = p.foreground,
                            )
                        }
                    }
                }
            }
        }

        // 4. Audio & 10-Band Equalizer
        corePrefs?.let { prefs ->
            item(key = "audio_card") {
                SettingsCard(title = "Playback & Audio Engine") {
                    prefs.gapless?.let { gapless ->
                        ToggleRow(
                            title = "Gapless playback",
                            subtitle = "Seamless transitions between consecutive album tracks",
                            checked = gapless,
                            onCheckedChange = { controller.setGapless(it) },
                        )
                    }
                    prefs.normalisation?.let { norm ->
                        ToggleRow(
                            title = "Loudness normalisation",
                            subtitle = "Keep volume consistent across albums and services",
                            checked = norm,
                            onCheckedChange = { controller.setNormalisation(it) },
                        )
                    }
                    prefs.sponsorblock?.let { sb ->
                        ToggleRow(
                            title = "SponsorBlock",
                            subtitle = "Skip non-music intros, outros, and sponsor segments",
                            checked = sb,
                            onCheckedChange = { controller.setSponsorblock(it) },
                        )
                    }
                    prefs.blockAi?.let { ai ->
                        ToggleRow(
                            title = "Skip AI-generated music",
                            subtitle = "Exclude flagged AI tracks from queues and autoplay",
                            checked = ai,
                            onCheckedChange = { controller.setBlockAi(it) },
                        )
                    }

                    prefs.equalizer?.let { eq ->
                        Spacer(Modifier.height(8.dp))
                        ToggleRow(
                            title = "Equalizer",
                            subtitle = "Real-time DSP equalizer in Sonora's native audio engine",
                            checked = eq.on,
                            onCheckedChange = { controller.setEqualizer(it) },
                        )
                        ToggleRow(
                            title = "Peak limiter",
                            subtitle = "Prevent digital clipping when boosting bass or treble",
                            checked = eq.limiter,
                            onCheckedChange = { controller.setLimiter(it) },
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EqualizerPreset.entries.forEach { preset ->
                                val selected = eq.on && eq.preset == preset
                                Button(
                                    onClick = { controller.playEqPreset(preset) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) palette.primary else palette.muted,
                                        contentColor = if (selected) palette.primaryForeground else palette.foreground,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp),
                                ) {
                                    Text(
                                        text = preset.name.lowercase().replace('_', ' ')
                                            .replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Bass: ${String.format("%+.1f dB", eq.bass)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground,
                        )
                        Slider(
                            value = eq.bass.toFloat(),
                            onValueChange = { controller.setEqTone(it.toDouble(), eq.treble, settled = true) },
                            valueRange = -12f..12f,
                        )
                        Text(
                            text = "Treble: ${String.format("%+.1f dB", eq.treble)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground,
                        )
                        Slider(
                            value = eq.treble.toFloat(),
                            onValueChange = { controller.setEqTone(eq.bass, it.toDouble(), settled = true) },
                            valueRange = -12f..12f,
                        )
                    }
                }
            }

            item(key = "lyrics_card") {
                SettingsCard(title = "Lyrics") {
                    ToggleRow(
                        title = "Show synced lyrics",
                        subtitle = "Fetch from LRCLIB, NetEase, Kugou, Genius & streaming providers",
                        checked = prefs.lyrics.on,
                        onCheckedChange = { controller.setLyricsEnabled(it) },
                    )
                    ToggleRow(
                        title = "Word-by-word karaoke highlight",
                        subtitle = "Animate individual syllables when timed lyrics are available",
                        checked = prefs.lyrics.karaoke,
                        onCheckedChange = { controller.setKaraoke(it) },
                    )
                    ToggleRow(
                        title = "Romanized lyrics",
                        subtitle = "Show Latin transliteration for Japanese, Korean, Chinese & more",
                        checked = prefs.lyrics.romanized,
                        onCheckedChange = { controller.setRomanizedLyrics(it) },
                    )
                }
            }
        }

        item(key = "about") {
            Text(
                text = "Sonora for Android (arm64-v8a) · Powered by sonora-core 0.55",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedForeground,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.secondary)
            .border(0.75.dp, palette.border.copy(alpha = 0.25f), shape)
            .padding(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.foreground,
        )
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.foreground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedForeground,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.primaryForeground,
                checkedTrackColor = palette.primary,
            ),
        )
    }
}
