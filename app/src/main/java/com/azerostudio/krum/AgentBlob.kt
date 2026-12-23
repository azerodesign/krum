package com.azerostudio.krum

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Avatar blob per agent (v1.8.7, permintaan owner): tiap agent punya
 * blob lembut glowing sendiri — bentuk, warna, dan ekspresi beda,
 * mata putih simpel ala referensi owner. Digambar native Compose
 * Canvas (tanpa aset gambar), jadi tajam di semua ukuran: daftar tim,
 * header chat, bubble agent, status lane, sesi, thread.
 *
 * - Muse     : kubah/egg ember-orange, knob kecil di atas (ketua),
 *              mata oval tegak tenang + senyum tipis.
 * - jcode    : blob lebar-ceper kuning emas, jambul runcing miring,
 *              satu mata kedip (wink) + mulut grin terbuka (cepat/energik).
 * - opencode : blob kotak-membulat sage-green, tonjolan telinga samping,
 *              mata pipih fokus + mulut garis datar (terminal).
 * - Kumi     : blob bulat rose-pink, kuping nub, mata lengkung bahagia
 *              + blush (maskot pendukung).
 * - Tim      : trio blob tumpang-tindih, Muse di depan tengah.
 *
 * working=true: blob "bernapas" pelan (squash + bob halus) selama lane
 * kerja; diam total saat idle biar tidak boros baterai / berisik.
 *
 * v1.8.8 interaktif: interactive=true -> tap = squash spring sekali
 * (bukan loop) + label nama/peran muncul sebentar di atas blob.
 * Reduce-motion sistem (animator duration scale 0) dihormati: squash
 * dan napas kerja dimatikan, label tetap tampil.
 */

private enum class BlobShape { DOME, WIDE, SQUARE, ROUND }
private enum class BlobFace { CALM, WINK, FOCUS, HAPPY }

private data class BlobSpec(
    val label: String,
    val light: Color,
    val base: Color,
    val dark: Color,
    val shape: BlobShape,
    val face: BlobFace,
)

private fun blobSpec(id: String): BlobSpec = when (id.lowercase()) {
    "claude" -> BlobSpec(
        "Muse", Color(0xFFFFC08A), Color(0xFFF08A3C), Color(0xFFC75B12),
        BlobShape.DOME, BlobFace.CALM,
    )
    "jcode" -> BlobSpec(
        "jcode", Color(0xFFFFE29A), Color(0xFFF2C94C), Color(0xFFD99A16),
        BlobShape.WIDE, BlobFace.WINK,
    )
    "opencode" -> BlobSpec(
        "opencode", Color(0xFFC4E8B0), Color(0xFF8FCB6E), Color(0xFF5E9A45),
        BlobShape.SQUARE, BlobFace.FOCUS,
    )
    "kumi", "krum" -> BlobSpec(
        "Kumi", Color(0xFFFFD3DE), Color(0xFFF4A7BC), Color(0xFFDE7E9C),
        BlobShape.ROUND, BlobFace.HAPPY,
    )
    else -> BlobSpec(
        id.ifBlank { "agent" }, Color(0xFFD8CFC4), Color(0xFFB8A99A), Color(0xFF8A7D6F),
        BlobShape.ROUND, BlobFace.CALM,
    )
}

/** Warna aksen blob per agent (buat teks/chip yang harus cocok avatar). */
fun blobColor(id: String): Color = blobSpec(id).base

/** Reduce-motion sistem: animator duration scale 0 = animasi mati. */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) {
        runCatching {
            Settings.Global.getFloat(
                ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Bungkus blob interaktif v1.8.8: tap -> squash spring sekali +
 * label melayang sebentar. Tanpa interactive, nol overhead animasi.
 */
@Composable
private fun InteractiveBlob(
    label: String,
    interactive: Boolean,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    if (!interactive) { content(modifier); return }
    val reduce = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val squash = remember { Animatable(0f) }
    var showLabel by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
        content(
            Modifier
                .graphicsLayer {
                    // squash 0..1: melebar + memendek, pivot dasar blob.
                    scaleX = 1f + squash.value * 0.14f
                    scaleY = 1f - squash.value * 0.16f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    showLabel = true
                    scope.launch {
                        if (!reduce) {
                            squash.animateTo(1f, spring(stiffness = Spring.StiffnessHigh))
                            squash.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                        delay(1400)
                        showLabel = false
                    }
                },
        )
        AnimatedVisibility(
            visible = showLabel,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier.offset(y = (-6).dp),
        ) {
            Text(
                label, color = Color(0xFFF7F0E8), fontSize = 10.sp,
                fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier
                    .background(Color(0xFF26201B), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
fun AgentBlob(
    id: String, size: Dp, working: Boolean = false, modifier: Modifier = Modifier,
    interactive: Boolean = false, label: String? = null,
) {
    val spec = blobSpec(id)
    val desc = "Avatar ${spec.label}"
    val reduce = rememberReduceMotion()
    InteractiveBlob(label ?: spec.label, interactive, modifier) { m ->
        if (working && !reduce) {
            val transition = rememberInfiniteTransition(label = "blob-${spec.label}")
            val phase by transition.animateFloat(
                initialValue = 0f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
                label = "blobPhase",
            )
            Canvas(
                m.size(size).semantics { contentDescription = desc },
            ) { drawBlob(spec, phase) }
        } else {
            Canvas(
                m.size(size).semantics { contentDescription = desc },
            ) { drawBlob(spec, 0.5f) }
        }
    }
}

/** Avatar mode Tim penuh: trio blob, Muse ketua di depan tengah. */
@Composable
fun TeamBlob(
    size: Dp, working: Boolean = false, modifier: Modifier = Modifier,
    interactive: Boolean = false, label: String? = null,
) {
    val desc = "Avatar Tim Krum"
    val reduce = rememberReduceMotion()
    InteractiveBlob(label ?: "Tim Krum · Muse ketua", interactive, modifier) { m ->
        if (working && !reduce) {
            val transition = rememberInfiniteTransition(label = "blob-tim")
            val phase by transition.animateFloat(
                initialValue = 0f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
                label = "blobTimPhase",
            )
            Canvas(m.size(size).semantics { contentDescription = desc }) { drawTeamBlob(phase) }
        } else {
            Canvas(m.size(size).semantics { contentDescription = desc }) { drawTeamBlob(0.5f) }
        }
    }
}

private fun DrawScope.drawTeamBlob(phase: Float) {
    val w = size.width
    val h = size.height
    // Anggota di belakang kiri/kanan, ketua di depan tengah lebih besar.
    drawBlobAt(blobSpec("jcode"), cx = w * 0.27f, cy = h * 0.58f, bw = w * 0.52f, bh = h * 0.52f, phase = phase)
    drawBlobAt(blobSpec("opencode"), cx = w * 0.73f, cy = h * 0.58f, bw = w * 0.52f, bh = h * 0.52f, phase = phase)
    drawBlobAt(blobSpec("Muse"), cx = w * 0.50f, cy = h * 0.54f, bw = w * 0.62f, bh = h * 0.72f, phase = phase)
}

private fun DrawScope.drawBlob(spec: BlobSpec, phase: Float) {
    // Sisakan ruang buat glow; badan blob tidak mepet tepi canvas.
    val bw = size.width * 0.84f
    val bh = size.height * 0.84f
    drawBlobAt(spec, cx = size.width / 2f, cy = size.height / 2f, bw = bw, bh = bh, phase = phase)
}

private fun DrawScope.drawBlobAt(
    spec: BlobSpec, cx: Float, cy: Float, bw: Float, bh: Float, phase: Float,
) {
    // Squash + bob halus saat kerja (phase 0..1 bolak-balik).
    val squash = 1f + (phase - 0.5f) * 0.07f
    val bob = (phase - 0.5f) * bh * 0.035f
    translate(top = bob) {
        scale(scaleX = 2f - squash, scaleY = squash, pivot = Offset(cx, cy + bh / 2f)) {
            drawBlobBody(spec, cx, cy, bw, bh)
        }
    }
}

private fun DrawScope.drawBlobBody(spec: BlobSpec, cx: Float, cy: Float, bw: Float, bh: Float) {
    val left = cx - bw / 2f
    val top = cy - bh / 2f
    val right = cx + bw / 2f
    val bottom = cy + bh / 2f

    // Glow lembut di belakang badan.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.base.copy(alpha = 0.42f), spec.base.copy(alpha = 0f)),
            center = Offset(cx, cy), radius = bw * 0.72f,
        ),
        radius = bw * 0.72f, center = Offset(cx, cy),
    )
    // Bayangan tanah tipis.
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(cx - bw * 0.34f, bottom - bh * 0.045f),
        size = Size(bw * 0.68f, bh * 0.09f),
    )

    val bodyBrush = Brush.verticalGradient(
        colors = listOf(spec.light, spec.base, spec.dark),
        startY = top, endY = bottom,
    )

    // Tonjolan khas per bentuk (di belakang/di atas badan).
    when (spec.shape) {
        BlobShape.DOME -> {
            // Knob ketua di puncak kubah.
            drawCircle(spec.light, radius = bw * 0.085f, center = Offset(cx, top + bh * 0.015f))
            drawCircle(
                Color.White.copy(alpha = 0.75f), radius = bw * 0.028f,
                center = Offset(cx - bw * 0.03f, top - bh * 0.01f),
            )
        }
        BlobShape.SQUARE -> {
            // Telinga samping ala terminal/headset.
            drawCircle(spec.base, radius = bw * 0.11f, center = Offset(left + bw * 0.02f, cy))
            drawCircle(spec.base, radius = bw * 0.11f, center = Offset(right - bw * 0.02f, cy))
        }
        BlobShape.ROUND -> {
            // Kuping nub Kumi.
            drawCircle(spec.base, radius = bw * 0.13f, center = Offset(cx - bw * 0.30f, top + bh * 0.10f))
            drawCircle(spec.base, radius = bw * 0.13f, center = Offset(cx + bw * 0.30f, top + bh * 0.10f))
            drawCircle(spec.light, radius = bw * 0.065f, center = Offset(cx - bw * 0.30f, top + bh * 0.10f))
            drawCircle(spec.light, radius = bw * 0.065f, center = Offset(cx + bw * 0.30f, top + bh * 0.10f))
        }
        BlobShape.WIDE -> Unit // jambul runcing menyatu di path badan
    }

    // Badan blob: path bezier lembut, siluet beda per agent.
    val path = Path().apply {
        when (spec.shape) {
            BlobShape.DOME -> {
                // Kubah/egg tegak: puncak sempit membulat, dasar lebar.
                moveTo(cx, top + bh * 0.04f)
                cubicTo(
                    cx + bw * 0.34f, top + bh * 0.04f,
                    right, cy - bh * 0.18f,
                    right - bw * 0.03f, cy + bh * 0.16f,
                )
                cubicTo(
                    right - bw * 0.06f, bottom - bh * 0.10f,
                    cx + bw * 0.26f, bottom,
                    cx, bottom,
                )
                cubicTo(
                    cx - bw * 0.26f, bottom,
                    left + bw * 0.06f, bottom - bh * 0.10f,
                    left + bw * 0.03f, cy + bh * 0.16f,
                )
                cubicTo(
                    left, cy - bh * 0.18f,
                    cx - bw * 0.34f, top + bh * 0.04f,
                    cx, top + bh * 0.04f,
                )
            }
            BlobShape.WIDE -> {
                // Lebar-ceper dengan jambul runcing miring di kanan atas.
                moveTo(left + bw * 0.06f, cy + bh * 0.10f)
                cubicTo(
                    left, top + bh * 0.22f,
                    cx - bw * 0.22f, top + bh * 0.10f,
                    cx + bw * 0.05f, top + bh * 0.14f,
                )
                // Jambul: naik runcing lalu turun lagi.
                quadraticBezierTo(cx + bw * 0.20f, top - bh * 0.06f, cx + bw * 0.30f, top + bh * 0.16f)
                cubicTo(
                    right - bw * 0.04f, top + bh * 0.24f,
                    right, cy + bh * 0.02f,
                    right - bw * 0.04f, cy + bh * 0.22f,
                )
                cubicTo(
                    right - bw * 0.08f, bottom - bh * 0.06f,
                    cx + bw * 0.24f, bottom,
                    cx, bottom,
                )
                cubicTo(
                    cx - bw * 0.24f, bottom,
                    left + bw * 0.08f, bottom - bh * 0.06f,
                    left + bw * 0.06f, cy + bh * 0.10f,
                )
            }
            BlobShape.SQUARE -> {
                // Kotak membulat: sisi lebih tegak, sudut lembut besar.
                moveTo(cx - bw * 0.30f, top + bh * 0.06f)
                cubicTo(
                    cx - bw * 0.08f, top, cx + bw * 0.08f, top,
                    cx + bw * 0.30f, top + bh * 0.06f,
                )
                cubicTo(
                    right - bw * 0.02f, top + bh * 0.10f,
                    right, cy - bh * 0.10f,
                    right - bw * 0.02f, cy + bh * 0.22f,
                )
                cubicTo(
                    right - bw * 0.04f, bottom - bh * 0.08f,
                    cx + bw * 0.24f, bottom,
                    cx, bottom,
                )
                cubicTo(
                    cx - bw * 0.24f, bottom,
                    left + bw * 0.04f, bottom - bh * 0.08f,
                    left + bw * 0.02f, cy + bh * 0.22f,
                )
                cubicTo(
                    left, cy - bh * 0.10f,
                    left + bw * 0.02f, top + bh * 0.10f,
                    cx - bw * 0.30f, top + bh * 0.06f,
                )
            }
            BlobShape.ROUND -> {
                // Bulat penuh, sedikit melebar di bawah.
                moveTo(cx, top + bh * 0.05f)
                cubicTo(
                    cx + bw * 0.36f, top + bh * 0.05f,
                    right, cy - bh * 0.14f,
                    right - bw * 0.02f, cy + bh * 0.18f,
                )
                cubicTo(
                    right - bw * 0.05f, bottom - bh * 0.08f,
                    cx + bw * 0.25f, bottom,
                    cx, bottom,
                )
                cubicTo(
                    cx - bw * 0.25f, bottom,
                    left + bw * 0.05f, bottom - bh * 0.08f,
                    left + bw * 0.02f, cy + bh * 0.18f,
                )
                cubicTo(
                    left, cy - bh * 0.14f,
                    cx - bw * 0.36f, top + bh * 0.05f,
                    cx, top + bh * 0.05f,
                )
            }
        }
        close()
    }
    drawPath(path, bodyBrush)

    // Highlight lembut kiri-atas + titik kilau (kesan glossy/glowing).
    drawOval(
        color = Color.White.copy(alpha = 0.34f),
        topLeft = Offset(cx - bw * 0.30f, top + bh * 0.10f),
        size = Size(bw * 0.30f, bh * 0.17f),
    )
    drawCircle(
        Color.White.copy(alpha = 0.55f), radius = bw * 0.035f,
        center = Offset(cx - bw * 0.20f, top + bh * 0.15f),
    )

    // Blush pipi sangat tipis (Kumi lebih kelihatan).
    val blushAlpha = if (spec.face == BlobFace.HAPPY) 0.30f else 0.16f
    drawOval(
        color = Color(0xFFFF8FA8).copy(alpha = blushAlpha),
        topLeft = Offset(cx - bw * 0.38f, cy + bh * 0.10f),
        size = Size(bw * 0.17f, bh * 0.09f),
    )
    drawOval(
        color = Color(0xFFFF8FA8).copy(alpha = blushAlpha),
        topLeft = Offset(cx + bw * 0.21f, cy + bh * 0.10f),
        size = Size(bw * 0.17f, bh * 0.09f),
    )

    drawBlobFace(spec, cx, cy, bw, bh)
}

private fun DrawScope.drawBlobFace(spec: BlobSpec, cx: Float, cy: Float, bw: Float, bh: Float) {
    val eyeY = cy - bh * 0.04f
    val eyeDx = bw * 0.165f
    val strokeW = (bw * 0.05f).coerceAtLeast(1.4f)
    val white = Color.White
    // Bayangan wajah tipis biar mata putih tetap kebaca di warna terang.
    val shadow = spec.dark.copy(alpha = 0.35f)

    fun eyeOval(ex: Float, w: Float, h: Float) {
        drawOval(shadow, topLeft = Offset(ex - w / 2f, eyeY - h / 2f + bh * 0.018f), size = Size(w, h))
        drawOval(white, topLeft = Offset(ex - w / 2f, eyeY - h / 2f), size = Size(w, h))
    }
    fun eyeArc(ex: Float, happy: Boolean) {
        // Lengkung mata: happy = ∩ (mata senyum), wink = ∪ tipis miring.
        val w = bw * 0.17f
        val h = bh * 0.13f
        val arc = Path().apply {
            if (happy) {
                moveTo(ex - w / 2f, eyeY + h * 0.25f)
                quadraticBezierTo(ex, eyeY - h * 0.85f, ex + w / 2f, eyeY + h * 0.25f)
            } else {
                moveTo(ex - w / 2f, eyeY - h * 0.20f)
                quadraticBezierTo(ex, eyeY + h * 0.55f, ex + w / 2f, eyeY - h * 0.30f)
            }
        }
        drawPath(arc, shadow, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        translate(top = -bh * 0.018f) {
            drawPath(arc, white, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        }
    }
    fun smile(widthFrac: Float, depthFrac: Float, dyFrac: Float = 0.13f) {
        val w = bw * widthFrac
        val my = cy + bh * dyFrac
        val arc = Path().apply {
            moveTo(cx - w / 2f, my)
            quadraticBezierTo(cx, my + bh * depthFrac, cx + w / 2f, my)
        }
        drawPath(arc, shadow, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        translate(top = -bh * 0.018f) {
            drawPath(arc, white, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        }
    }

    when (spec.face) {
        BlobFace.CALM -> {
            // Muse: mata oval tegak + senyum kecil tenang.
            eyeOval(cx - eyeDx, bw * 0.085f, bh * 0.145f)
            eyeOval(cx + eyeDx, bw * 0.085f, bh * 0.145f)
            smile(0.20f, 0.11f)
        }
        BlobFace.WINK -> {
            // jcode: kiri bulat, kanan kedip, grin terbuka lebar.
            eyeOval(cx - eyeDx, bw * 0.10f, bh * 0.15f)
            eyeArc(cx + eyeDx, happy = false)
            val mw = bw * 0.26f
            val my = cy + bh * 0.10f
            val grin = Path().apply {
                moveTo(cx - mw / 2f, my)
                quadraticBezierTo(cx, my + bh * 0.24f, cx + mw / 2f, my)
                quadraticBezierTo(cx, my + bh * 0.05f, cx - mw / 2f, my)
                close()
            }
            drawPath(grin, white)
        }
        BlobFace.FOCUS -> {
            // opencode: mata pipih fokus (pill horizontal) + mulut datar.
            for (ex in listOf(cx - eyeDx, cx + eyeDx)) {
                val w = bw * 0.15f
                val h = bh * 0.065f
                drawRoundRect(
                    shadow, topLeft = Offset(ex - w / 2f, eyeY - h / 2f + bh * 0.018f),
                    size = Size(w, h), cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
                drawRoundRect(
                    white, topLeft = Offset(ex - w / 2f, eyeY - h / 2f),
                    size = Size(w, h), cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
            }
            val mw = bw * 0.16f
            val my = cy + bh * 0.16f
            drawLine(
                shadow, Offset(cx - mw / 2f, my + bh * 0.018f),
                Offset(cx + mw / 2f, my - bh * 0.012f),
                strokeWidth = strokeW, cap = StrokeCap.Round,
            )
            drawLine(
                white, Offset(cx - mw / 2f, my),
                Offset(cx + mw / 2f, my - bh * 0.03f),
                strokeWidth = strokeW, cap = StrokeCap.Round,
            )
        }
        BlobFace.HAPPY -> {
            // Kumi: mata lengkung bahagia + senyum terbuka kecil.
            eyeArc(cx - eyeDx, happy = true)
            eyeArc(cx + eyeDx, happy = true)
            smile(0.22f, 0.14f)
        }
    }
}
