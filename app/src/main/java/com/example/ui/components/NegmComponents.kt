package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.VideoRendererEngine
import com.example.model.AspectRatioOption
import com.example.model.ScriptScene
import com.example.model.VideoStyle
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmGlassFill
import com.example.ui.theme.NegmSurface
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import kotlinx.coroutines.delay

@Composable
fun NegmBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    showWordmark: Boolean = true,
    isArabic: Boolean = false,
) {
    val pulse by rememberInfiniteTransition(label = "logo_pulse").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "logo_glow",
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val grad = Brush.linearGradient(
                colors = listOf(NegmViolet, NegmElectricBlue),
                start = Offset.Zero,
                end = Offset(w, h),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NegmViolet.copy(alpha = 0.35f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.6f,
                ),
                radius = w * 0.5f,
            )
            val star = Path().apply {
                moveTo(cx, h * 0.06f)
                lineTo(cx + w * 0.12f, cy - h * 0.12f)
                lineTo(w * 0.94f, cy)
                lineTo(cx + w * 0.12f, cy + h * 0.12f)
                lineTo(cx, h * 0.94f)
                lineTo(cx - w * 0.12f, cy + h * 0.12f)
                lineTo(w * 0.06f, cy)
                lineTo(cx - w * 0.12f, cy - h * 0.12f)
                close()
            }
            drawPath(star, brush = grad, style = Stroke(width = w * 0.06f))
            val play = Path().apply {
                moveTo(cx - w * 0.08f, cy - h * 0.12f)
                lineTo(cx + w * 0.15f, cy)
                lineTo(cx - w * 0.08f, cy + h * 0.12f)
                close()
            }
            drawPath(play, brush = grad)
        }
        if (showWordmark) {
            Column {
                Text(
                    text = "NEGM AI STUDIO",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isArabic) "أبدع بلا حدود • Create Beyond Imagination" else "Create Beyond Imagination.",
                    style = MaterialTheme.typography.labelSmall,
                    color = NegmElectricBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NegmViolet.copy(alpha = 0.35f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(borderColor, NegmElectricBlue.copy(alpha = 0.22f)),
            ),
            shape = RoundedCornerShape(20.dp),
        ),
        shape = RoundedCornerShape(20.dp),
        color = NegmSurface.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(NegmGlassFill, Color.Transparent),
                    )
                )
                .padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = NegmElectricBlue,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.4f),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = accent,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = NegmTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun coverDrawableForKey(key: String): Int = when (key) {
    "pencil" -> R.drawable.img_pencil_anime_cover_1797279927610
    "cinema" -> R.drawable.img_cinematic_anime_cover_1797279927053
    "space" -> R.drawable.img_scifi_cosmos_cover_1797279928949
    else -> R.drawable.img_hero_studio_1797279930460
}

@Composable
fun CoverArtThumbnail(
    coverKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(14.dp))) {
        Image(
            painter = painterResource(id = coverDrawableForKey(coverKey)),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC05060D)),
                    )
                ),
        )
        if (!badge.isNullOrBlank()) {
            StatusPill(
                text = badge,
                color = NegmEmerald,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
        }
    }
}

@Composable
fun LiveAnimatedSceneCanvas(
    style: VideoStyle,
    scene: ScriptScene,
    title: String,
    aspectRatio: AspectRatioOption,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember(context) { VideoRendererEngine(context) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, scene.sceneNumber, style) {
        while (isPlaying) {
            frameTick = (frameTick + 1) % 300
            delay(55L)
        }
    }

    val ratioFloat = aspectRatio.widthRatio.toFloat() / aspectRatio.heightRatio.toFloat()
    val bitmap: Bitmap = remember(frameTick, style, scene.sceneNumber, scene.subtitleText, aspectRatio) {
        val w = when (aspectRatio) {
            AspectRatioOption.RATIO_9_16 -> 360
            AspectRatioOption.RATIO_1_1 -> 440
            AspectRatioOption.RATIO_16_9 -> 560
        }
        val h = when (aspectRatio) {
            AspectRatioOption.RATIO_9_16 -> 640
            AspectRatioOption.RATIO_1_1 -> 440
            AspectRatioOption.RATIO_16_9 -> 315
        }
        renderer.renderPreviewBitmap(
            style = style,
            scene = scene,
            frameIdx = frameTick,
            sceneProgress = (frameTick % 90) / 90f,
            title = title,
            width = w,
            height = h,
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratioFloat.coerceIn(0.56f, 1.85f))
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, NegmElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}
