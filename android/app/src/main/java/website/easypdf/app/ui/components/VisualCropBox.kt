package website.easypdf.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import website.easypdf.app.data.CropBox
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private enum class DragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MOVE,
}

/**
 * Interactive visual crop box overlay with darkened outside scrim, rule-of-thirds grid,
 * corner handles, and optional exam aspect-ratio locking.
 */
@Composable
fun VisualCropBox(
    bitmap: Bitmap,
    cropBox: CropBox,
    targetAspectRatio: Float, // width / height
    lockAspect: Boolean,
    accentColor: Color,
    onCropChange: (CropBox) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imgAspect = (bitmap.width.toFloat() / max(1, bitmap.height).toFloat()).coerceIn(0.35f, 3.5f)
    val latestCrop by rememberUpdatedState(cropBox)
    val latestLock by rememberUpdatedState(lockAspect)
    val latestTargetAspect by rememberUpdatedState(targetAspectRatio)
    val latestOnChange by rememberUpdatedState(onCropChange)
    var activeHandle by remember { mutableStateOf(DragHandle.NONE) }

    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    val minSizeNorm = 0.14f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 210.dp, max = 360.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A1626)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(imgAspect, matchHeightConstraintsFirst = maxWidth / maxHeight > imgAspect)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Crop source",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(imgAspect) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val c = latestCrop
                                val lx = c.left * w
                                val ty = c.top * h
                                val rx = c.right * w
                                val by = c.bottom * h

                                val dTL = hypot(start.x - lx, start.y - ty)
                                val dTR = hypot(start.x - rx, start.y - ty)
                                val dBL = hypot(start.x - lx, start.y - by)
                                val dBR = hypot(start.x - rx, start.y - by)

                                activeHandle = when {
                                    dTL <= hitRadiusPx && dTL <= min(dTR, min(dBL, dBR)) -> DragHandle.TOP_LEFT
                                    dTR <= hitRadiusPx && dTR <= min(dBL, dBR) -> DragHandle.TOP_RIGHT
                                    dBL <= hitRadiusPx && dBL <= dBR -> DragHandle.BOTTOM_LEFT
                                    dBR <= hitRadiusPx -> DragHandle.BOTTOM_RIGHT
                                    start.x in lx..rx && start.y in ty..by -> DragHandle.MOVE
                                    else -> DragHandle.NONE
                                }
                            },
                            onDragEnd = { activeHandle = DragHandle.NONE },
                            onDragCancel = { activeHandle = DragHandle.NONE },
                            onDrag = { change, dragAmount ->
                                if (activeHandle == DragHandle.NONE) return@detectDragGestures
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val dx = dragAmount.x / w
                                val dy = dragAmount.y / h
                                val c = latestCrop

                                // ratioNorm = (cropW / cropH) required so actual pixel aspect == targetAspectRatio
                                val ratioNorm = (latestTargetAspect / imgAspect).coerceIn(0.2f, 5f)

                                val next = when (activeHandle) {
                                    DragHandle.MOVE -> {
                                        val bw = c.width
                                        val bh = c.height
                                        val nl = (c.left + dx).coerceIn(0f, 1f - bw)
                                        val nt = (c.top + dy).coerceIn(0f, 1f - bh)
                                        CropBox(nl, nt, nl + bw, nt + bh)
                                    }
                                    DragHandle.TOP_LEFT -> {
                                        var nl = (c.left + dx).coerceIn(0f, c.right - minSizeNorm)
                                        var nt = (c.top + dy).coerceIn(0f, c.bottom - minSizeNorm)
                                        if (latestLock) {
                                            val bw = c.right - nl
                                            val bh = (bw / ratioNorm).coerceAtLeast(minSizeNorm)
                                            if (c.bottom - bh < 0f) {
                                                val maxH = c.bottom
                                                val maxW = (maxH * ratioNorm).coerceAtMost(c.right)
                                                nl = c.right - maxW
                                                nt = c.bottom - (maxW / ratioNorm)
                                            } else {
                                                nt = c.bottom - bh
                                            }
                                        }
                                        CropBox(nl.coerceIn(0f, 1f), nt.coerceIn(0f, 1f), c.right, c.bottom)
                                    }
                                    DragHandle.TOP_RIGHT -> {
                                        var nr = (c.right + dx).coerceIn(c.left + minSizeNorm, 1f)
                                        var nt = (c.top + dy).coerceIn(0f, c.bottom - minSizeNorm)
                                        if (latestLock) {
                                            val bw = nr - c.left
                                            val bh = (bw / ratioNorm).coerceAtLeast(minSizeNorm)
                                            if (c.bottom - bh < 0f) {
                                                val maxH = c.bottom
                                                val maxW = (maxH * ratioNorm).coerceAtMost(1f - c.left)
                                                nr = c.left + maxW
                                                nt = c.bottom - (maxW / ratioNorm)
                                            } else {
                                                nt = c.bottom - bh
                                            }
                                        }
                                        CropBox(c.left, nt.coerceIn(0f, 1f), nr.coerceIn(0f, 1f), c.bottom)
                                    }
                                    DragHandle.BOTTOM_LEFT -> {
                                        var nl = (c.left + dx).coerceIn(0f, c.right - minSizeNorm)
                                        var nb = (c.bottom + dy).coerceIn(c.top + minSizeNorm, 1f)
                                        if (latestLock) {
                                            val bw = c.right - nl
                                            val bh = (bw / ratioNorm).coerceAtLeast(minSizeNorm)
                                            if (c.top + bh > 1f) {
                                                val maxH = 1f - c.top
                                                val maxW = (maxH * ratioNorm).coerceAtMost(c.right)
                                                nl = c.right - maxW
                                                nb = c.top + (maxW / ratioNorm)
                                            } else {
                                                nb = c.top + bh
                                            }
                                        }
                                        CropBox(nl.coerceIn(0f, 1f), c.top, c.right, nb.coerceIn(0f, 1f))
                                    }
                                    DragHandle.BOTTOM_RIGHT -> {
                                        var nr = (c.right + dx).coerceIn(c.left + minSizeNorm, 1f)
                                        var nb = (c.bottom + dy).coerceIn(c.top + minSizeNorm, 1f)
                                        if (latestLock) {
                                            val bw = nr - c.left
                                            val bh = (bw / ratioNorm).coerceAtLeast(minSizeNorm)
                                            if (c.top + bh > 1f) {
                                                val maxH = 1f - c.top
                                                val maxW = (maxH * ratioNorm).coerceAtMost(1f - c.left)
                                                nr = c.left + maxW
                                                nb = c.top + (maxW / ratioNorm)
                                            } else {
                                                nb = c.top + bh
                                            }
                                        }
                                        CropBox(c.left, c.top, nr.coerceIn(0f, 1f), nb.coerceIn(0f, 1f))
                                    }
                                    DragHandle.NONE -> c
                                }
                                latestOnChange(next)
                            },
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val l = cropBox.left * w
                val t = cropBox.top * h
                val r = cropBox.right * w
                val b = cropBox.bottom * h
                val bw = (r - l).coerceAtLeast(1f)
                val bh = (b - t).coerceAtLeast(1f)

                val scrim = Color.Black.copy(alpha = 0.56f)
                // Top, Bottom, Left, Right scrim strips
                drawRect(scrim, topLeft = Offset.Zero, size = Size(w, t))
                drawRect(scrim, topLeft = Offset(0f, b), size = Size(w, (h - b).coerceAtLeast(0f)))
                drawRect(scrim, topLeft = Offset(0f, t), size = Size(l, bh))
                drawRect(scrim, topLeft = Offset(r, t), size = Size((w - r).coerceAtLeast(0f), bh))

                // Rule of thirds subtle grid
                val gridColor = Color.White.copy(alpha = 0.42f)
                drawLine(gridColor, Offset(l + bw / 3f, t), Offset(l + bw / 3f, b), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(l + bw * 2f / 3f, t), Offset(l + bw * 2f / 3f, b), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(l, t + bh / 3f), Offset(r, t + bh / 3f), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(l, t + bh * 2f / 3f), Offset(r, t + bh * 2f / 3f), strokeWidth = 1.dp.toPx())

                // Crisp border
                drawRect(
                    color = Color.White,
                    topLeft = Offset(l, t),
                    size = Size(bw, bh),
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Prominent L-shaped corner handles
                val arm = min(22.dp.toPx(), min(bw, bh) * 0.35f)
                val strokeW = 4.dp.toPx()
                val cornerColor = if (activeHandle != DragHandle.NONE) accentColor else Color.White

                // TL
                drawLine(cornerColor, Offset(l, t), Offset(l + arm, t), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(l, t), Offset(l, t + arm), strokeW, StrokeCap.Round)
                // TR
                drawLine(cornerColor, Offset(r - arm, t), Offset(r, t), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(r, t), Offset(r, t + arm), strokeW, StrokeCap.Round)
                // BL
                drawLine(cornerColor, Offset(l, b - arm), Offset(l, b), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(l, b), Offset(l + arm, b), strokeW, StrokeCap.Round)
                // BR
                drawLine(cornerColor, Offset(r - arm, b), Offset(r, b), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(r, b - arm), Offset(r, b), strokeW, StrokeCap.Round)
            }
        }
    }
}
