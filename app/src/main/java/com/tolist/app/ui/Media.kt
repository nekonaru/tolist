package com.tolist.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.widget.VideoView
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.exifinterface.media.ExifInterface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tolist.app.R
import com.tolist.app.domain.AttachmentCopyResult
import com.tolist.app.domain.ImageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

fun decodeSampledFile(path: String, maxSize: Int = 2048): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        decoded?.let { applyExifOrientation(path, it) }
    } catch (e: Exception) {
        null
    }
}

/**
 * Turns a freshly decoded bitmap upright from the file's EXIF orientation.
 * The unrotated source is recycled when a new bitmap is created, since the
 * caller only ever sees the result.
 */
private fun applyExifOrientation(path: String, bitmap: Bitmap): Bitmap {
    val orientation = try {
        ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } catch (e: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }
    val transform = ImageOrientation.transform(orientation)
    if (transform.rotation == 0 && !transform.mirrorHorizontal) return bitmap
    return try {
        val matrix = Matrix()
        matrix.postRotate(transform.rotation.toFloat())
        if (transform.mirrorHorizontal) matrix.postScale(-1f, 1f)
        val upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (upright != bitmap) bitmap.recycle()
        upright
    } catch (e: Exception) {
        bitmap
    }
}

private const val MAX_ATTACHMENT_BYTES = 25_000_000L

/**
 * Copies a picked file into the attachment folder, stopping at [maxBytes].
 * A partial file is always removed, and the caller gets a reason it can show
 * to the user instead of a silent null.
 */
fun copyAttachment(
    context: Context,
    uri: Uri,
    kind: String,
    maxBytes: Long = MAX_ATTACHMENT_BYTES,
): AttachmentCopyResult {
    var target: File? = null
    var keep = false
    return try {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val mime = context.contentResolver.getType(uri)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: if (kind == "image") "jpg" else "m4a"
        val file = File(dir, "${UUID.randomUUID()}.$ext")
        target = file
        val input = context.contentResolver.openInputStream(uri)
        val result = if (input == null) {
            AttachmentCopyResult.ReadFailed
        } else {
            val written = input.use { source ->
                file.outputStream().use { output -> copyLimited(source, output, maxBytes) }
            }
            when {
                !written -> AttachmentCopyResult.TooLarge
                file.length() <= 0L -> AttachmentCopyResult.ReadFailed
                else -> AttachmentCopyResult.Success(file.absolutePath)
            }
        }
        keep = result is AttachmentCopyResult.Success
        result
    } catch (e: Exception) {
        AttachmentCopyResult.ReadFailed
    } finally {
        if (!keep) target?.delete()
    }
}

/** Copies [source] to [sink] and returns false as soon as [maxBytes] is passed. */
private fun copyLimited(source: java.io.InputStream, sink: java.io.OutputStream, maxBytes: Long): Boolean {
    val buffer = ByteArray(8192)
    var total = 0L
    var read = source.read(buffer)
    while (read >= 0) {
        total += read
        if (total > maxBytes) return false
        sink.write(buffer, 0, read)
        read = source.read(buffer)
    }
    return true
}

/**
 * Saves a cropped bitmap as JPEG. The pixels are already upright, so no EXIF
 * orientation is carried over (and none is needed).
 */
fun saveCroppedBitmap(context: Context, bitmap: Bitmap): String? {
    return try {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val target = File(dir, "${UUID.randomUUID()}.jpg")
        target.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
        }
        if (target.exists() && target.length() > 0) target.absolutePath else null
    } catch (e: Exception) {
        null
    }
}

@Composable
fun VideoPlayerDialog(path: String, onDismiss: () -> Unit) {
    AnimatedDialog { dialogModifier, close ->
        Dialog(onDismissRequest = { close(onDismiss) }) {
            Surface(modifier = dialogModifier, shape = RoundedCornerShape(16.dp)) {
                Column {
                    AndroidView(
                        factory = { context ->
                            VideoView(context).apply {
                                setVideoPath(path)
                                setOnPreparedListener { prepared ->
                                    prepared.isLooping = false
                                    start()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                    )
                    TextButton(
                        onClick = { close(onDismiss) },
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(8.dp),
                    ) { Text(stringResource(R.string.done_word)) }
                }
            }
        }
    }
}

private enum class CropHandle { NONE, MOVE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

@Composable
fun CropDialog(
    sourcePath: String,
    onDismiss: () -> Unit,
    onUseOriginal: () -> Unit,
    onCropped: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(sourcePath) { mutableStateOf<Bitmap?>(null) }
    var crop by remember(sourcePath) { mutableStateOf<Rect?>(null) }
    var aspect by remember(sourcePath) { mutableStateOf(0f) }
    var failed by remember(sourcePath) { mutableStateOf(false) }

    LaunchedEffect(sourcePath) {
        bitmap = withContext(Dispatchers.IO) { decodeSampledFile(sourcePath, 2048) }
        val loaded = bitmap
        if (loaded == null) {
            failed = true
        } else {
            crop = centeredRect(loaded.width.toFloat(), loaded.height.toFloat(), 0f)
        }
    }

    AnimatedDialog { dialogModifier, close ->
        Dialog(
            onDismissRequest = { close(onDismiss) },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp).then(dialogModifier)) {
                    Text(text = stringResource(R.string.crop_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(12.dp))
                    val loaded = bitmap
                    if (loaded == null) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Text(
                                text = stringResource(if (failed) R.string.crop_failed else R.string.app_name),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            CropCanvas(
                                bitmap = loaded,
                                crop = crop ?: Rect(0f, 0f, loaded.width.toFloat(), loaded.height.toFloat()),
                                aspect = aspect,
                                onCropChange = { updated, aspectValue ->
                                    if (aspectValue > 0f) {
                                        crop = constrainAspect(updated, aspectValue, loaded.width.toFloat(), loaded.height.toFloat())
                                    } else {
                                        crop = updated
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(
                            0f to R.string.crop_free,
                            1f to R.string.crop_square,
                            4f / 3f to R.string.crop_landscape,
                            16f / 9f to R.string.crop_wide,
                        ).forEachIndexed { index, (value, labelRes) ->
                            if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                            AppChip(
                                text = stringResource(labelRes),
                                selected = aspect == value,
                                onClick = {
                                    aspect = value
                                    val current = bitmap
                                    if (current != null) {
                                        crop = centeredRect(current.width.toFloat(), current.height.toFloat(), value)
                                    }
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { close(onDismiss) }) { Text(stringResource(R.string.cancel_word)) }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(onClick = { close(onUseOriginal) }) { Text(stringResource(R.string.crop_use_original)) }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            enabled = bitmap != null && crop != null,
                            onClick = {
                                val current = bitmap ?: return@Button
                                val rect = crop ?: return@Button
                                val left = rect.left.roundToInt().coerceIn(0, current.width - 1)
                                val top = rect.top.roundToInt().coerceIn(0, current.height - 1)
                                val right = rect.right.roundToInt().coerceIn(left + 1, current.width)
                                val bottom = rect.bottom.roundToInt().coerceIn(top + 1, current.height)
                                val cropped = Bitmap.createBitmap(current, left, top, right - left, bottom - top)
                                val saved = saveCroppedBitmap(context, cropped)
                                if (saved != null) {
                                    // The cropped file replaces the original,
                                    // which is removed only once the new one
                                    // is safely on disk.
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            try {
                                                File(sourcePath).delete()
                                            } catch (e: Exception) {
                                                // The orphan cleanup catches it later.
                                            }
                                        }
                                        close { onCropped(saved) }
                                    }
                                } else {
                                    failed = true
                                }
                            },
                        ) { Text(stringResource(R.string.crop_apply)) }
                    }
                }
            }
        }
    }
}

private fun centeredRect(width: Float, height: Float, aspect: Float): Rect {
    if (aspect <= 0f) {
        val inset = min(width, height) * 0.08f
        return Rect(inset, inset, width - inset, height - inset)
    }
    var w = width
    var h = w / aspect
    if (h > height) {
        h = height
        w = h * aspect
    }
    val left = (width - w) / 2f
    val top = (height - h) / 2f
    return Rect(left, top, left + w, top + h)
}

private fun constrainAspect(rect: Rect, aspect: Float, maxWidth: Float, maxHeight: Float): Rect {
    val centerX = rect.center.x
    val centerY = rect.center.y
    var w = rect.width
    var h = w / aspect
    if (h > rect.height) {
        h = rect.height
        w = h * aspect
    }
    w = min(w, maxWidth)
    h = min(h, maxHeight)
    var left = centerX - w / 2f
    var top = centerY - h / 2f
    left = left.coerceIn(0f, max(0f, maxWidth - w))
    top = top.coerceIn(0f, max(0f, maxHeight - h))
    return Rect(left, top, left + w, top + h)
}

@Composable
private fun CropCanvas(
    bitmap: Bitmap,
    crop: Rect,
    aspect: Float,
    onCropChange: (Rect, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var handle by remember { mutableStateOf(CropHandle.NONE) }
    val aspectValue = aspect
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val handleRadius = 40f

    fun scale(size: Size): Float {
        if (size.width <= 0f || size.height <= 0f) return 1f
        return min(size.width / bitmap.width, size.height / bitmap.height)
    }

    fun offset(size: Size, currentScale: Float): Offset {
        return Offset(
            (size.width - bitmap.width * currentScale) / 2f,
            (size.height - bitmap.height * currentScale) / 2f,
        )
    }

    Canvas(
        modifier = modifier.pointerInput(bitmap) {
            detectDragGestures(
                onDragStart = { position ->
                    val currentScale = scale(canvasSize)
                    val origin = offset(canvasSize, currentScale)
                    val display = Rect(
                        origin.x + crop.left * currentScale,
                        origin.y + crop.top * currentScale,
                        origin.x + crop.right * currentScale,
                        origin.y + crop.bottom * currentScale,
                    )
                    val corners = mapOf(
                        CropHandle.TOP_LEFT to Offset(display.left, display.top),
                        CropHandle.TOP_RIGHT to Offset(display.right, display.top),
                        CropHandle.BOTTOM_LEFT to Offset(display.left, display.bottom),
                        CropHandle.BOTTOM_RIGHT to Offset(display.right, display.bottom),
                    )
                    handle = corners.entries
                        .minByOrNull { (_, point) -> (point - position).getDistance() }
                        ?.takeIf { (_, point) -> (point - position).getDistance() < handleRadius }
                        ?.key
                        ?: if (display.contains(position)) CropHandle.MOVE else CropHandle.NONE
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    if (handle == CropHandle.NONE) return@detectDragGestures
                    val currentScale = scale(canvasSize)
                    if (currentScale <= 0f) return@detectDragGestures
                    val delta = dragAmount / currentScale
                    val minSize = 48f
                    var updated = crop
                    when (handle) {
                        CropHandle.MOVE -> {
                            val dx = delta.x.coerceIn(-crop.left, bitmap.width - crop.right)
                            val dy = delta.y.coerceIn(-crop.top, bitmap.height - crop.bottom)
                            updated = crop.translate(dx, dy)
                        }
                        CropHandle.TOP_LEFT -> updated = Rect(
                            (crop.left + delta.x).coerceIn(0f, crop.right - minSize),
                            (crop.top + delta.y).coerceIn(0f, crop.bottom - minSize),
                            crop.right,
                            crop.bottom,
                        )
                        CropHandle.TOP_RIGHT -> updated = Rect(
                            crop.left,
                            (crop.top + delta.y).coerceIn(0f, crop.bottom - minSize),
                            (crop.right + delta.x).coerceIn(crop.left + minSize, bitmap.width.toFloat()),
                            crop.bottom,
                        )
                        CropHandle.BOTTOM_LEFT -> updated = Rect(
                            (crop.left + delta.x).coerceIn(0f, crop.right - minSize),
                            crop.top,
                            crop.right,
                            (crop.bottom + delta.y).coerceIn(crop.top + minSize, bitmap.height.toFloat()),
                        )
                        CropHandle.BOTTOM_RIGHT -> updated = Rect(
                            crop.left,
                            crop.top,
                            (crop.right + delta.x).coerceIn(crop.left + minSize, bitmap.width.toFloat()),
                            (crop.bottom + delta.y).coerceIn(crop.top + minSize, bitmap.height.toFloat()),
                        )
                        CropHandle.NONE -> Unit
                    }
                    onCropChange(updated, aspectValue)
                },
            )
        },
    ) {
        canvasSize = size
        val currentScale = scale(size)
        val origin = offset(size, currentScale)
        drawImage(
            image = image,
            dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
            dstSize = IntSize(
                (bitmap.width * currentScale).roundToInt(),
                (bitmap.height * currentScale).roundToInt(),
            ),
        )
        val display = Rect(
            origin.x + crop.left * currentScale,
            origin.y + crop.top * currentScale,
            origin.x + crop.right * currentScale,
            origin.y + crop.bottom * currentScale,
        )
        val scrim = Color.Black.copy(alpha = 0.55f)
        drawRect(scrim, topLeft = Offset(0f, 0f), size = Size(size.width, display.top))
        drawRect(scrim, topLeft = Offset(0f, display.bottom), size = Size(size.width, size.height - display.bottom))
        drawRect(scrim, topLeft = Offset(0f, display.top), size = Size(display.left, display.height))
        drawRect(scrim, topLeft = Offset(display.right, display.top), size = Size(size.width - display.right, display.height))
        drawRect(
            color = Color.White,
            topLeft = display.topLeft,
            size = display.size,
            style = Stroke(width = 3f),
        )
        listOf(display.topLeft, display.topRight, display.bottomLeft, display.bottomRight).forEach { corner ->
            drawCircle(color = Color.White, radius = 10f, center = corner)
        }
    }
}
