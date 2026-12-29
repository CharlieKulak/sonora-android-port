package org.sonorahq.sonora.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

/**
 * Sonora's signature 5-bar symmetrical waveform mark (matching `assets/icon.svg`).
 */
@Composable
fun SonoraLogo(
    modifier: Modifier = Modifier,
    color: Color = LocalSonoraPalette.current.foreground,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.085f).coerceAtLeast(2f)
        val bars = listOf(
            Triple(0.208f, 0.427f, 0.573f),
            Triple(0.354f, 0.318f, 0.682f),
            Triple(0.500f, 0.208f, 0.792f),
            Triple(0.646f, 0.318f, 0.682f),
            Triple(0.792f, 0.427f, 0.573f),
        )
        bars.forEach { (xFrac, y1Frac, y2Frac) ->
            drawLine(
                color = color,
                start = Offset(w * xFrac, h * y1Frac),
                end = Offset(w * xFrac, h * y2Frac),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun CoverArt(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    placeholderIcon: ImageVector = Icons.Rounded.MusicNote,
) {
    val palette = LocalSonoraPalette.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.muted)
            .border(0.75.dp, palette.border.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = placeholderIcon,
            contentDescription = null,
            tint = palette.mutedForeground.copy(alpha = 0.6f),
            modifier = Modifier.size(22.dp),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun SonoraMediaCard(
    title: String,
    subtitle: String,
    coverModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    placeholderIcon: ImageVector = if (circular) Icons.Rounded.Person else Icons.Rounded.Album,
) {
    val palette = LocalSonoraPalette.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val cardShape = RoundedCornerShape(10.dp)
    val artShape = if (circular) CircleShape else RoundedCornerShape(8.dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(if (focused) palette.secondaryHover else palette.secondary.copy(alpha = 0.6f))
            .border(
                width = if (focused) 1.5.dp else 0.75.dp,
                color = if (focused) palette.primary else palette.border.copy(alpha = 0.2f),
                shape = cardShape,
            )
            .focusable(interactionSource = interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(8.dp),
    ) {
        CoverArt(
            model = coverModel,
            contentDescription = title,
            shape = artShape,
            placeholderIcon = placeholderIcon,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedForeground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SonoraTrackRow(
    title: String,
    subtitle: String,
    coverModel: Any?,
    durationMs: Long,
    isPlaying: Boolean,
    explicit: Boolean = false,
    indexNumber: Int? = null,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSonoraPalette.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val rowShape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(
                when {
                    isPlaying -> palette.primary.copy(alpha = 0.14f)
                    focused -> palette.secondaryHover
                    else -> Color.Transparent
                }
            )
            .then(
                if (focused) Modifier.border(1.25.dp, palette.primary, rowShape)
                else Modifier
            )
            .focusable(interactionSource = interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indexNumber != null) {
            Box(
                modifier = Modifier.width(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(
                        text = indexNumber.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.mutedForeground,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
        }

        if (coverModel != null || indexNumber == null) {
            CoverArt(
                model = coverModel,
                contentDescription = title,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(10.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isPlaying) palette.primary else palette.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (explicit) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Explicit,
                        contentDescription = "Explicit",
                        tint = palette.mutedForeground,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (durationMs > 0L) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedForeground,
            )
        }

        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = palette.mutedForeground,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
