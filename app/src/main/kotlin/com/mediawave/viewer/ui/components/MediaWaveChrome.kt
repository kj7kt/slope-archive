package com.mediawave.viewer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import kotlinx.coroutines.launch
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mediawave.viewer.data.BottomTab
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.ui.LightboxMediaItem
import com.mediawave.viewer.ui.LightboxPreview
import com.mediawave.viewer.ui.formatDurationSeconds
import com.mediawave.viewer.ui.theme.MwOnPrimary
import com.mediawave.viewer.ui.theme.MwOnSurface
import com.mediawave.viewer.ui.theme.SlopeTheme
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.foundation.border
import com.mediawave.viewer.ui.theme.MwOnSurfaceVariant
import com.mediawave.viewer.ui.theme.MwOutline
import com.mediawave.viewer.ui.theme.MwPrimary
import com.mediawave.viewer.ui.theme.MwPrimaryContainer
import com.mediawave.viewer.ui.theme.MwSecondary
import com.mediawave.viewer.ui.theme.MwSurface
import com.mediawave.viewer.ui.theme.MwSurfaceContainer
import com.mediawave.viewer.ui.theme.MwSurfaceContainerHigh
import com.mediawave.viewer.ui.theme.MwSurfaceContainerLow
import com.mediawave.viewer.ui.theme.MwSurfaceContainerLowest
import android.provider.DocumentsContract
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

internal object AssetBitmapCache {
    // 48 MB byte-weighted LRU cache so hundreds of grid thumbnails stay resident
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4).coerceAtLeast(1024)
        }
    }

    val imageDecodeDispatcher = Dispatchers.IO.limitedParallelism(6)
    val videoFrameDispatcher = Dispatchers.IO.limitedParallelism(2)

    fun getCached(path: String, maxDim: Int): ImageBitmap? {
        return cache.get("$path@$maxDim") ?: cache.get(path)
    }

    fun getCacheSizeBytes(context: Context): Long {
        val memBytes = cache.size().toLong()
        val cacheRoot = context.applicationContext.cacheDir
        val dirNames = listOf("thumb_cache", "gdrive_media", "gdrive_text", "thumb_cache_v1", "gdrive_media_cache")
        val diskBytes = dirNames.sumOf { name ->
            File(cacheRoot, name).listFiles()?.sumOf { it.length() } ?: 0L
        }
        return memBytes + diskBytes
    }

    fun clearCache(context: Context) {
        cache.evictAll()
        GoogleDriveFolderImporter.clearMemoryTextCache()
        runCatching {
            val cacheRoot = context.applicationContext.cacheDir
            val dirNames = listOf("thumb_cache", "gdrive_media", "gdrive_text", "thumb_cache_v1", "gdrive_media_cache")
            dirNames.forEach { name ->
                File(cacheRoot, name).listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun isExternalOrVideoUri(path: String): Boolean {
        return path.startsWith("content://") ||
            path.startsWith("file://") ||
            path.startsWith("/") ||
            path.startsWith("gdrive://") ||
            path.startsWith("video#")
    }

    fun loadBundledAsset(context: Context, assetPath: String): ImageBitmap? {
        cache.get(assetPath)?.let { return it }
        return runCatching {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()?.also { bmp ->
            cache.put(assetPath, bmp)
        }
    }

    suspend fun loadExternalOrVideoAsync(
        context: Context,
        path: String,
        maxDim: Int = 640
    ): ImageBitmap? {
        val cacheKey = "$path@$maxDim"
        cache.get(cacheKey)?.let { return it }
        if (maxDim >= 640) {
            cache.get(path)?.let { return it }
        }

        val dispatcher = if (path.startsWith("video#")) videoFrameDispatcher else imageDecodeDispatcher
        return withContext(dispatcher) {
            cache.get(cacheKey)?.let { return@withContext it }
            loadExternalOrVideoBlocking(context, path, maxDim)
        }
    }

    private fun loadExternalOrVideoBlocking(
        context: Context,
        path: String,
        maxDim: Int
    ): ImageBitmap? {
        val cacheKey = "$path@$maxDim"
        val thumbDir = File(context.applicationContext.cacheDir, "thumb_cache").apply { mkdirs() }
        val diskThumbFile = File(thumbDir, "thumb_${abs(path.hashCode())}_${maxDim}.jpg")

        // Check persistent disk thumbnail cache first for video frames and small thumbnails
        if ((path.startsWith("video#") || maxDim <= 480) && diskThumbFile.isFile && diskThumbFile.length() > 0L) {
            runCatching {
                BitmapFactory.decodeFile(diskThumbFile.absolutePath)?.asImageBitmap()
            }.getOrNull()?.let { img ->
                cache.put(cacheKey, img)
                return img
            }
        }

        val decoded: Bitmap? = when {
            path.startsWith("video#") -> {
                val rawUri = path.removePrefix("video#")
                val frameBmp = if (GoogleDriveFolderImporter.isGoogleDriveUri(rawUri)) {
                    val thumbBytes = GoogleDriveFolderImporter.fetchThumbnailBytes(context, rawUri)
                    val thumbBmp = thumbBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (thumbBmp != null) {
                        scaleBitmapIfNeeded(thumbBmp, maxDim)
                    } else {
                        val localFile = GoogleDriveFolderImporter.ensureLocalMediaFile(context, rawUri)
                        localFile?.let { extractVideoFrame(context, it.absolutePath, maxDim) }
                    }
                } else {
                    extractVideoFrame(context, rawUri, maxDim)
                }
                if (frameBmp != null) {
                    saveBitmapToDiskCache(frameBmp, diskThumbFile)
                }
                frameBmp
            }

            GoogleDriveFolderImporter.isGoogleDriveUri(path) -> {
                // For grid thumbnails / avatars, try lightweight Drive thumbnail first before full download
                val bmp = if (maxDim <= 480) {
                    val thumbBytes = GoogleDriveFolderImporter.fetchThumbnailBytes(context, path)
                    val thumbBmp = thumbBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (thumbBmp != null) {
                        scaleBitmapIfNeeded(thumbBmp, maxDim)
                    } else {
                        val localFile = GoogleDriveFolderImporter.ensureLocalMediaFile(context, path)
                        localFile?.let { decodeSampledUriBitmap(context, it.absolutePath, maxDim) }
                    }
                } else {
                    val localFile = GoogleDriveFolderImporter.ensureLocalMediaFile(context, path)
                    if (localFile != null) {
                        decodeSampledUriBitmap(context, localFile.absolutePath, maxDim)
                    } else {
                        val thumbBytes = GoogleDriveFolderImporter.fetchThumbnailBytes(context, path)
                        thumbBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    }
                }
                if (bmp != null && maxDim <= 480) {
                    saveBitmapToDiskCache(bmp, diskThumbFile)
                }
                bmp
            }

            else -> {
                val bmp = decodeSampledUriBitmap(context, path, maxDim)
                if (bmp != null && maxDim <= 360) {
                    saveBitmapToDiskCache(bmp, diskThumbFile)
                }
                bmp
            }
        }

        return decoded?.asImageBitmap()?.also { img ->
            cache.put(cacheKey, img)
            if (maxDim >= 640) {
                cache.put(path, img)
            }
        }
    }

    private fun saveBitmapToDiskCache(bitmap: Bitmap, targetFile: File) {
        runCatching {
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            FileOutputStream(tmpFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            tmpFile.renameTo(targetFile)
        }
    }

    private fun scaleBitmapIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bmp.width, bmp.height)
        if (largest > maxDim && largest > 0) {
            val scale = maxDim.toFloat() / largest.toFloat()
            val targetW = (bmp.width * scale).toInt().coerceAtLeast(1)
            val targetH = (bmp.height * scale).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
        }
        return bmp
    }

    private fun resolveDirectLocalFile(uriOrPath: String): File? {
        if (uriOrPath.startsWith("/")) {
            return File(uriOrPath).takeIf { it.isFile && it.canRead() }
        }
        if (uriOrPath.startsWith("content://")) {
            runCatching {
                val uri = Uri.parse(uriOrPath)
                val docId = DocumentsContract.getDocumentId(uri)
                if (docId.startsWith("primary:")) {
                    val relPath = docId.removePrefix("primary:")
                    if (!relPath.contains("..")) {
                        val baseDir = File("/storage/emulated/0")
                        val direct = File(baseDir, relPath)
                        val baseCanonical = baseDir.canonicalPath
                        val directCanonical = direct.canonicalPath
                        if (directCanonical.startsWith("$baseCanonical${File.separator}") &&
                            direct.isFile && direct.canRead()
                        ) {
                            return direct
                        }
                    }
                }
            }
        }
        return null
    }

    fun extractRotationAwareVideoAspectRatio(context: Context, uriOrPath: String): Float? {
        val cleanPath = uriOrPath.removePrefix("video#")
        val retriever = MediaMetadataRetriever()
        return try {
            val directFile = resolveDirectLocalFile(cleanPath)
            when {
                directFile != null -> retriever.setDataSource(directFile.absolutePath)
                cleanPath.startsWith("content://") || cleanPath.startsWith("file://") ->
                    retriever.setDataSource(context, Uri.parse(cleanPath))
                cleanPath.startsWith("/") ->
                    retriever.setDataSource(cleanPath)
                else -> {
                    val afd = context.assets.openFd(cleanPath)
                    retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rawW > 0 && rawH > 0) {
                val isRotated = rot == 90 || rot == 270
                val dispW = if (isRotated) rawH else rawW
                val dispH = if (isRotated) rawW else rawH
                (dispW.toFloat() / dispH.toFloat()).coerceIn(0.35f, 3.0f)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractVideoFrame(context: Context, uriOrPath: String, maxDim: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val directFile = resolveDirectLocalFile(uriOrPath)
            if (directFile != null) {
                retriever.setDataSource(directFile.absolutePath)
            } else if (uriOrPath.startsWith("content://") || uriOrPath.startsWith("file://")) {
                retriever.setDataSource(context, Uri.parse(uriOrPath))
            } else {
                retriever.setDataSource(uriOrPath)
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val isRotated = rot == 90 || rot == 270
            val dispW = if (isRotated) rawH else rawW
            val dispH = if (isRotated) rawW else rawH

            val rawFrame = if (
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1 &&
                dispW > 0 && dispH > 0
            ) {
                val scale = maxDim.toFloat() / max(dispW, dispH).toFloat()
                val dstW = (dispW * scale).toInt().coerceAtLeast(1)
                val dstH = (dispH * scale).toInt().coerceAtLeast(1)
                retriever.getScaledFrameAtTime(
                    200_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    dstW,
                    dstH
                ) ?: retriever.getFrameAtTime(200_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                retriever.getFrameAtTime(200_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: retriever.getFrameAtTime()

            rawFrame?.let { scaleBitmapIfNeeded(it, maxDim) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledUriBitmap(context: Context, uriOrPath: String, maxDim: Int): Bitmap? {
        return try {
            val directFile = resolveDirectLocalFile(uriOrPath)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (directFile != null) {
                BitmapFactory.decodeFile(directFile.absolutePath, boundsOpts)
            } else {
                openStreamForPath(context, uriOrPath)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
            }
            val width = boundsOpts.outWidth
            val height = boundsOpts.outHeight
            if (width <= 0 || height <= 0) return null

            var sampleSize = 1
            while ((width / sampleSize) > maxDim || (height / sampleSize) > maxDim) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = if (maxDim <= 360) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            val decoded = if (directFile != null) {
                BitmapFactory.decodeFile(directFile.absolutePath, decodeOpts)
            } else {
                openStreamForPath(context, uriOrPath)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
            decoded?.let { scaleBitmapIfNeeded(it, maxDim) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun openStreamForPath(context: Context, uriOrPath: String) = when {
        uriOrPath.startsWith("content://") || uriOrPath.startsWith("file://") ->
            context.contentResolver.openInputStream(Uri.parse(uriOrPath))
        else ->
            File(uriOrPath).takeIf { it.isFile && it.canRead() }?.inputStream()
    }
}

val LocalArchiveUserName = staticCompositionLocalOf { "" }

fun formatArchiveUserNameText(rawText: String, userName: String): String {
    if (rawText.isEmpty()) return rawText
    if (!rawText.contains("%%%") && !rawText.contains("％％％")) return rawText
    val replacement = userName.trim().ifEmpty { "あなた" }
    return rawText
        .replace("%%%", replacement)
        .replace("％％％", replacement)
}

@Composable
fun DriveLazyText(
    rawText: String,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = SlopeTheme.colors.textPrimary,
    hideIfEmpty: Boolean = false,
    modifier: Modifier = Modifier
) {
    val userName = LocalArchiveUserName.current
    if (!GoogleDriveFolderImporter.isDriveTextUri(rawText)) {
        if (!hideIfEmpty || rawText.isNotEmpty()) {
            val formatted = remember(rawText, userName) {
                formatArchiveUserNameText(rawText, userName)
            }
            Text(text = formatted, style = style, color = color, modifier = modifier)
        }
        return
    }

    val context = LocalContext.current
    val colors = SlopeTheme.colors
    val fileId = remember(rawText) { GoogleDriveFolderImporter.extractDriveTextFileId(rawText) }
    if (fileId == null) return

    val initialCached = remember(fileId) { GoogleDriveFolderImporter.getCachedDriveTextInMemory(fileId) }
    var resolved by remember(fileId) { mutableStateOf(initialCached) }
    var isLoading by remember(fileId) { mutableStateOf(initialCached == null) }
    var failed by remember(fileId) { mutableStateOf(false) }
    var retryTick by remember(fileId) { mutableIntStateOf(0) }

    LaunchedEffect(fileId, retryTick) {
        if (resolved == null) {
            isLoading = true
            failed = false
            val fetched = GoogleDriveFolderImporter.fetchDriveTextAsync(context, fileId)
            if (fetched != null) {
                resolved = fetched
                failed = false
            } else {
                failed = true
            }
            isLoading = false
        }
    }

    when {
        resolved != null -> {
            val txt = resolved.orEmpty()
            if (!hideIfEmpty || txt.isNotEmpty()) {
                val formatted = remember(txt, userName) {
                    formatArchiveUserNameText(txt, userName)
                }
                Text(text = formatted, style = style, color = color, modifier = modifier)
            }
        }
        isLoading -> {
            val shimmer = rememberInfiniteTransition(label = "drive_text_shimmer")
            val alpha by shimmer.animateFloat(
                initialValue = 0.4f,
                targetValue = 0.85f,
                animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                label = "shimmer_alpha"
            )
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceHigh.copy(alpha = alpha))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceHigh.copy(alpha = alpha))
                )
            }
        }
        failed -> {
            Text(
                text = "本文を読み込めませんでした（タップして再試行）",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentPrimaryDeep,
                modifier = modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { retryTick++ }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
fun rememberResolvedDriveTextLabel(rawText: String, fallback: String = ""): String {
    val userName = LocalArchiveUserName.current
    if (!GoogleDriveFolderImporter.isDriveTextUri(rawText)) {
        return remember(rawText, userName) { formatArchiveUserNameText(rawText, userName) }
    }
    val context = LocalContext.current
    val fileId = remember(rawText) { GoogleDriveFolderImporter.extractDriveTextFileId(rawText) }
        ?: return remember(fallback, userName) { formatArchiveUserNameText(fallback, userName) }
    val initial = remember(fileId) { GoogleDriveFolderImporter.getCachedDriveTextInMemory(fileId) }
    var resolved by remember(fileId) { mutableStateOf(initial) }
    LaunchedEffect(fileId) {
        if (resolved == null) {
            resolved = GoogleDriveFolderImporter.fetchDriveTextAsync(context, fileId)
        }
    }
    val effective = resolved?.takeIf { it.isNotBlank() } ?: fallback
    return remember(effective, userName) { formatArchiveUserNameText(effective, userName) }
}

@Composable
fun AssetImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxDim: Int = 640
) {
    val context = LocalContext.current
    val isExternal = remember(assetPath) { AssetBitmapCache.isExternalOrVideoUri(assetPath) }

    val bitmap: ImageBitmap? = if (!isExternal) {
        remember(assetPath) { AssetBitmapCache.loadBundledAsset(context, assetPath) }
    } else {
        val cached = remember(assetPath, maxDim) { AssetBitmapCache.getCached(assetPath, maxDim) }
        var asyncBitmap by remember(assetPath, maxDim) { mutableStateOf(cached) }
        LaunchedEffect(assetPath, maxDim) {
            if (asyncBitmap == null) {
                asyncBitmap = AssetBitmapCache.loadExternalOrVideoAsync(context, assetPath, maxDim)
            }
        }
        cached ?: asyncBitmap
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(MwPrimaryContainer.copy(alpha = 0.35f), MwSurfaceContainerHigh)
                )
            )
        )
    }
}

@Composable
fun rememberAssetAspectRatio(
    assetPath: String,
    defaultRatio: Float = 16f / 9f,
    maxDim: Int = 640
): Float {
    val context = LocalContext.current
    val isExternal = remember(assetPath) { AssetBitmapCache.isExternalOrVideoUri(assetPath) }

    val bitmap: ImageBitmap? = if (!isExternal) {
        remember(assetPath) { AssetBitmapCache.loadBundledAsset(context, assetPath) }
    } else {
        val cached = remember(assetPath, maxDim) { AssetBitmapCache.getCached(assetPath, maxDim) }
        var asyncBitmap by remember(assetPath, maxDim) { mutableStateOf(cached) }
        LaunchedEffect(assetPath, maxDim) {
            if (asyncBitmap == null) {
                asyncBitmap = AssetBitmapCache.loadExternalOrVideoAsync(context, assetPath, maxDim)
            }
        }
        cached ?: asyncBitmap
    }

    return if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
        (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.35f, 3.0f)
    } else {
        defaultRatio
    }
}

@Composable
fun MediaWaveTopBar(
    subtitle: String,
    logoAsset: String = "",
    profileAsset: String = "",
    onSearchClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {}
) {
    val colors = SlopeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceCanvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(58.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = subtitle.ifBlank { "Slope Archive" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.outlineVariant.copy(alpha = 0.7f))
        )
    }
}

@Composable
fun MediaWaveBottomBar(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit
) {
    val colors = SlopeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceCard)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.outlineVariant)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(66.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val tint = if (isSelected) colors.accentPrimaryDeep else colors.textMuted
                val icon = when (tab) {
                    BottomTab.ROOMS -> if (isSelected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
                    BottomTab.GALLERY -> if (isSelected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
                    BottomTab.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accentPrimaryContainer else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = tint
                    )
                }
            }
        }
    }
}

@Composable
fun WaveformBars(
    heights: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    playedColor: Color = MwSecondary,
    unplayedColor: Color = Color(0xFF34343A),
    barWidth: Dp = 3.dp,
    barGap: Dp = 2.5.dp,
    maxHeight: Dp = 28.dp
) {
    val activeCount = (heights.size * progress.coerceIn(0f, 1f)).toInt()
    Row(
        modifier = modifier.height(maxHeight),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(barGap)
    ) {
        heights.forEachIndexed { index, fraction ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight(fraction.coerceIn(0.15f, 1f))
                    .clip(CircleShape)
                    .background(if (index < activeCount) playedColor else unplayedColor)
            )
        }
    }
}

@Composable
fun LightboxImageDialog(
    items: List<LightboxMediaItem>,
    currentIndex: Int = 0,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onSelectIndex: ((Int) -> Unit)? = null,
    onSaveMedia: ((assetPath: String) -> Unit)? = null,
    onDismiss: (lastPositionSeconds: Int) -> Unit
) {
    if (items.isEmpty()) return
    val colors = SlopeTheme.colors
    val safeInitialPage = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = safeInitialPage,
        pageCount = { items.size }
    )

    LaunchedEffect(currentIndex, items.size) {
        val target = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (pagerState.settledPage != target && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settled = pagerState.settledPage
        if (settled != currentIndex && settled in items.indices) {
            if (onSelectIndex != null) {
                onSelectIndex(settled)
            } else if (settled == (currentIndex + 1) % items.size) {
                onNext()
            } else if (settled == (currentIndex - 1 + items.size) % items.size) {
                onPrevious()
            }
        }
    }

    val activePageIndex = pagerState.settledPage.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val currentItem = items.getOrNull(activePageIndex) ?: items.first()
    val title = rememberResolvedDriveTextLabel(currentItem.title, fallback = currentItem.artist ?: "")
    val badge = currentItem.badge
    val initialPositionSeconds = currentItem.initialPositionSeconds
    val isCurrentVideo = remember(currentItem.assetPath, currentItem.isVideo, currentItem.isAudio) {
        isLightboxVideoItem(currentItem)
    }

    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    var latestVideoPositionSeconds by remember(activePageIndex, currentItem.assetPath) {
        mutableIntStateOf(initialPositionSeconds)
    }
    var isCurrentPageZoomed by remember(activePageIndex) { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var activeVideoPlaying by remember(activePageIndex, currentItem.assetPath) { mutableStateOf(false) }
    var chromeInteractionNonce by remember { mutableIntStateOf(0) }

    // Auto-hide chrome 3 seconds after last interaction while video is actively playing
    LaunchedEffect(chromeVisible, isCurrentVideo, activeVideoPlaying, chromeInteractionNonce) {
        if (chromeVisible && isCurrentVideo && activeVideoPlaying) {
            delay(3000L)
            chromeVisible = false
        }
    }

    // Show chrome immediately when video pauses or page changes
    LaunchedEffect(activePageIndex) {
        chromeVisible = true
    }

    val dismissWithCurrentPos = remember(onDismiss, activePageIndex, currentItem.assetPath) {
        {
            onDismiss(latestVideoPositionSeconds)
        }
    }

    val viewerBg = Color(0xFF0B0F14) // 100% opaque obsidian dark — zero background bleed-through

    Dialog(
        onDismissRequest = dismissWithCurrentPos,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(viewerBg)
                .focusRequester(focusRequester)
                .focusable()
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.DirectionLeft -> {
                                if (pagerState.currentPage > 0) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                    true
                                } else false
                            }
                            Key.DirectionRight -> {
                                if (pagerState.currentPage < items.size - 1) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                    true
                                } else false
                            }
                            Key.Escape -> {
                                dismissWithCurrentPos()
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            // Full-Viewport Media Pager (Photos & Videos fit 100% cleanly on Fold unfolded & phones)
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = items.size > 1 && !isCurrentPageZoomed,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageItem = items.getOrNull(pageIndex) ?: return@HorizontalPager
                val isActivePage = pageIndex == activePageIndex

                LightboxMediaPageContent(
                    item = pageItem,
                    isActivePage = isActivePage,
                    chromeVisible = chromeVisible,
                    accentColor = colors.accentPrimary,
                    onToggleChrome = {
                        chromeVisible = !chromeVisible
                        chromeInteractionNonce++
                    },
                    onChromeInteraction = {
                        chromeVisible = true
                        chromeInteractionNonce++
                    },
                    onZoomChanged = { zoomed ->
                        if (isActivePage) {
                            isCurrentPageZoomed = zoomed
                        }
                    },
                    onVideoPlayingChanged = { playing ->
                        if (isActivePage) {
                            activeVideoPlaying = playing
                            if (!playing) {
                                chromeVisible = true
                            } else {
                                chromeInteractionNonce++
                            }
                        }
                    },
                    onVideoPositionChanged = { posSec ->
                        if (isActivePage) {
                            latestVideoPositionSeconds = posSec
                        }
                    }
                )
            }

            // Top Overlay Chrome (Close, Counter, Title/Member, Save)
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xE60B0F14),
                                    Color(0x990B0F14),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = dismissWithCurrentPos,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1A222D))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "閉じる",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (items.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF1D2734))
                                        .padding(horizontal = 9.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${activePageIndex + 1} / ${items.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                            if (!badge.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.accentPrimary.copy(alpha = 0.22f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentPrimary
                                    )
                                }
                            }
                        }
                        if (!currentItem.artist.isNullOrBlank()) {
                            Text(
                                text = currentItem.artist,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF1F5F9),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (onSaveMedia != null) {
                        IconButton(
                            onClick = {
                                chromeInteractionNonce++
                                onSaveMedia(currentItem.assetPath.removePrefix("video#"))
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A222D))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "保存",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(42.dp))
                    }
                }
            }

            // Bottom Caption Overlay for Photos (Videos render their integrated bottom control bar directly)
            AnimatedVisibility(
                visible = chromeVisible && !isCurrentVideo && (title.isNotBlank() || items.size > 1),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xB30B0F14),
                                    Color(0xEB0B0F14)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF1F5F9),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (items.size > 1) {
                        Text(
                            text = if (isCurrentPageZoomed) {
                                "ダブルタップでズーム解除 • ドラッグで移動"
                            } else {
                                "左右スワイプで切替 • タップでUI表示/非表示 • ダブルタップで拡大"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

private fun isLightboxVideoItem(item: LightboxMediaItem): Boolean {
    if (item.isAudio) return false
    if (item.isVideo) return true
    val lower = item.assetPath.lowercase(java.util.Locale.ROOT)
    return item.assetPath.startsWith("video#") ||
        lower.endsWith(".mp4") ||
        lower.endsWith(".mov") ||
        lower.endsWith(".m4v") ||
        lower.endsWith(".webm") ||
        lower.endsWith(".mkv") ||
        lower.endsWith(".3gp") ||
        lower.endsWith(".avi") ||
        lower.contains("ext=mp4") ||
        lower.contains("ext=mov") ||
        lower.contains("ext=m4v") ||
        lower.contains("ext=webm") ||
        lower.contains("ext=mkv")
}

@Composable
private fun LightboxMediaPageContent(
    item: LightboxMediaItem,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    accentColor: Color,
    onToggleChrome: () -> Unit,
    onChromeInteraction: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onVideoPlayingChanged: (Boolean) -> Unit,
    onVideoPositionChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    val assetPath = item.assetPath
    val isVideo = remember(assetPath, item.isVideo, item.isAudio) { isLightboxVideoItem(item) }

    val resolvedUri = remember(assetPath) {
        assetPath.removePrefix("video#").removePrefix("audio#")
    }
    val isDriveMedia = remember(resolvedUri) {
        GoogleDriveFolderImporter.isGoogleDriveUri(resolvedUri)
    }
    var playableVideoUri by remember(resolvedUri) {
        mutableStateOf(if (isDriveMedia) null else resolvedUri)
    }
    LaunchedEffect(resolvedUri, isDriveMedia, isActivePage, isVideo) {
        if (isVideo && isDriveMedia && isActivePage) {
            playableVideoUri = withContext(Dispatchers.IO) {
                GoogleDriveFolderImporter.ensureLocalMediaFile(context, resolvedUri)?.absolutePath
            }
        } else if (!isDriveMedia) {
            playableVideoUri = resolvedUri
        }
    }

    val isPlayableVideoSource = isVideo && (
        resolvedUri.startsWith("content://") ||
            resolvedUri.startsWith("file://") ||
            resolvedUri.startsWith("/") ||
            resolvedUri.startsWith("gdrive://")
        )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (isPlayableVideoSource) {
            LaunchedEffect(isActivePage) {
                if (isActivePage) onZoomChanged(false)
            }
            val thumbAspect = rememberAssetAspectRatio(assetPath = assetPath, defaultRatio = 16f / 9f)
            var detectedVideoRatio by remember(resolvedUri) { mutableStateOf<Float?>(null) }
            val readyUri = playableVideoUri

            LaunchedEffect(readyUri) {
                if (readyUri != null) {
                    val rotAware = withContext(Dispatchers.IO) {
                        AssetBitmapCache.extractRotationAwareVideoAspectRatio(context, readyUri)
                    }
                    if (rotAware != null && rotAware > 0f) {
                        detectedVideoRatio = rotAware
                    }
                }
            }

            val effectiveAspectRatio = (detectedVideoRatio ?: thumbAspect).coerceIn(0.35f, 3.0f)
            val resolvedCaption = rememberResolvedDriveTextLabel(item.title, fallback = "")

            if (isActivePage && readyUri != null) {
                LightboxVideoPlayer(
                    videoUri = readyUri,
                    posterAssetPath = assetPath,
                    caption = resolvedCaption,
                    initialPositionSeconds = item.initialPositionSeconds,
                    videoAspectRatio = effectiveAspectRatio,
                    chromeVisible = chromeVisible,
                    accentColor = accentColor,
                    onToggleChrome = onToggleChrome,
                    onChromeInteraction = onChromeInteraction,
                    onVideoAspectRatioDetected = { detectedRatio ->
                        if (detectedVideoRatio == null) {
                            detectedVideoRatio = detectedRatio.coerceIn(0.35f, 3.0f)
                        }
                    },
                    onPlayingChanged = onVideoPlayingChanged,
                    onPositionChanged = onVideoPositionChanged,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!isActivePage) {
                AssetImage(
                    assetPath = assetPath,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = accentColor)
                    Text(
                        text = "Google Driveから動画を読み込み中...",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        } else {
            ZoomableLightboxImage(
                assetPath = assetPath,
                title = item.title,
                isActivePage = isActivePage,
                onTap = onToggleChrome,
                onZoomChanged = onZoomChanged
            )
        }
    }
}

@Composable
private fun ZoomableLightboxImage(
    assetPath: String,
    title: String,
    isActivePage: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    var scale by remember(assetPath) { mutableFloatStateOf(1f) }
    var offsetX by remember(assetPath) { mutableFloatStateOf(0f) }
    var offsetY by remember(assetPath) { mutableFloatStateOf(0f) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && scale != 1f) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
            onZoomChanged(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(assetPath, onTap) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            offsetX = 0f
                            offsetY = 0f
                            onZoomChanged(true)
                        }
                    },
                    onTap = { onTap() }
                )
            }
            .pointerInput(assetPath) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 4.5f)
                            scale = newScale
                            if (newScale > 1.02f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
                                offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
                                onZoomChanged(true)
                                event.changes.forEach { change ->
                                    if (change.position != change.previousPosition) {
                                        change.consume()
                                    }
                                }
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                                onZoomChanged(false)
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AssetImage(
            assetPath = assetPath,
            contentDescription = title,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
            contentScale = ContentScale.Fit,
            maxDim = 1600
        )
    }
}

@Composable
private fun LightboxVideoPlayer(
    videoUri: String,
    posterAssetPath: String,
    caption: String,
    initialPositionSeconds: Int,
    videoAspectRatio: Float,
    chromeVisible: Boolean,
    accentColor: Color,
    onToggleChrome: () -> Unit,
    onChromeInteraction: () -> Unit,
    onVideoAspectRatioDetected: (Float) -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onPositionChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPrepared by remember(videoUri) { mutableStateOf(false) }
    var isPlaying by remember(videoUri) { mutableStateOf(false) }
    var isMuted by remember(videoUri) { mutableStateOf(false) }
    var isLooping by remember(videoUri) { mutableStateOf(true) }
    var playbackSpeed by remember(videoUri) { mutableFloatStateOf(1.0f) }
    var currentPosSec by remember(videoUri) { mutableIntStateOf(initialPositionSeconds.coerceAtLeast(0)) }
    var totalDurationSec by remember(videoUri) { mutableIntStateOf(1) }
    var mediaPlayerRef by remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember(videoUri) { mutableStateOf<Surface?>(null) }
    var textureViewRef by remember(videoUri) { mutableStateOf<TextureView?>(null) }

    fun applySpeed(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
            }
        }
    }

    fun togglePlayPause() {
        onChromeInteraction()
        mediaPlayerRef?.let { mp ->
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                    val pos = (mp.currentPosition / 1000).coerceAtLeast(0)
                    currentPosSec = pos
                    onPositionChanged(pos)
                    isPlaying = false
                    onPlayingChanged(false)
                } else {
                    applySpeed(mp, playbackSpeed)
                    mp.start()
                    isPlaying = true
                    onPlayingChanged(true)
                }
            }
        }
    }

    LaunchedEffect(videoUri, isPrepared, isPlaying) {
        while (isActive && isPrepared && isPlaying) {
            delay(250)
            mediaPlayerRef?.let { mp ->
                runCatching {
                    if (mp.isPlaying) {
                        val pos = (mp.currentPosition / 1000).coerceAtLeast(0)
                        currentPosSec = pos
                        onPositionChanged(pos)
                    }
                }
            }
        }
    }

    DisposableEffect(videoUri) {
        var released = false
        val mp = MediaPlayer()
        mediaPlayerRef = mp

        runCatching {
            when {
                videoUri.startsWith("content://") || videoUri.startsWith("file://") -> {
                    val parsed = Uri.parse(videoUri)
                    val pfd = context.contentResolver.openFileDescriptor(parsed, "r")
                    if (pfd != null) {
                        pfd.use { mp.setDataSource(it.fileDescriptor) }
                    } else {
                        mp.setDataSource(context, parsed)
                    }
                }
                videoUri.startsWith("/") -> {
                    File(videoUri).inputStream().use { fis ->
                        mp.setDataSource(fis.fd)
                    }
                }
                else -> {
                    val afd = context.assets.openFd(videoUri)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }
            }

            surfaceRef?.let { s ->
                if (s.isValid) {
                    runCatching { mp.setSurface(s) }
                }
            }

            mp.setOnVideoSizeChangedListener { _, w, h ->
                if (!released && w > 0 && h > 0) {
                    val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.35f, 3.0f)
                    onVideoAspectRatioDetected(ratio)
                    textureViewRef?.let { tv ->
                        val effective = (tv.tag as? Float)?.takeIf { it > 0f } ?: ratio
                        applyLightboxVideoTransform(tv, tv.width, tv.height, effective)
                    }
                }
            }

            mp.setOnCompletionListener { player ->
                if (released) return@setOnCompletionListener
                if (!player.isLooping) {
                    isPlaying = false
                    onPlayingChanged(false)
                }
            }

            mp.setOnPreparedListener { player ->
                if (released) return@setOnPreparedListener
                isPrepared = true
                if (player.videoWidth > 0 && player.videoHeight > 0) {
                    val ratio = (player.videoWidth.toFloat() / player.videoHeight.toFloat()).coerceIn(0.35f, 3.0f)
                    onVideoAspectRatioDetected(ratio)
                    textureViewRef?.let { tv ->
                        val effective = (tv.tag as? Float)?.takeIf { it > 0f } ?: ratio
                        applyLightboxVideoTransform(tv, tv.width, tv.height, effective)
                    }
                }
                val durMs = player.duration
                if (durMs > 0) {
                    totalDurationSec = ((durMs + 500) / 1000).coerceAtLeast(1)
                }
                surfaceRef?.let { s ->
                    if (s.isValid) {
                        runCatching { player.setSurface(s) }
                    }
                }
                player.isLooping = isLooping
                if (initialPositionSeconds > 0) {
                    runCatching { player.seekTo(initialPositionSeconds * 1000) }
                }
                runCatching {
                    player.start()
                    isPlaying = true
                    onPlayingChanged(true)
                }
            }

            mp.prepareAsync()
        }

        onDispose {
            released = true
            onPlayingChanged(false)
            runCatching {
                if (isPrepared) {
                    onPositionChanged((mp.currentPosition / 1000).coerceAtLeast(0))
                }
            }
            runCatching { mp.setSurface(null) }
            runCatching { mp.stop() }
            runCatching { mp.release() }
            mediaPlayerRef = null
            textureViewRef = null
            surfaceRef?.let { s -> runCatching { s.release() } }
            surfaceRef = null
        }
    }

    Box(
        modifier = modifier
            .pointerInput(videoUri, onToggleChrome) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { togglePlayPause() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (!isPrepared) {
            AssetImage(
                assetPath = posterAssetPath,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    tag = videoAspectRatio
                    textureViewRef = this
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        val tv = v as? TextureView ?: return@addOnLayoutChangeListener
                        val ratio = (tv.tag as? Float) ?: videoAspectRatio
                        applyLightboxVideoTransform(tv, tv.width, tv.height, ratio)
                    }
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val ratio = (this@apply.tag as? Float) ?: videoAspectRatio
                            applyLightboxVideoTransform(this@apply, width, height, ratio)
                            surfaceRef?.let { old -> runCatching { old.release() } }
                            val s = Surface(surfaceTexture)
                            surfaceRef = s
                            mediaPlayerRef?.let { mp ->
                                runCatching { mp.setSurface(s) }
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val ratio = (this@apply.tag as? Float) ?: videoAspectRatio
                            applyLightboxVideoTransform(this@apply, width, height, ratio)
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            mediaPlayerRef?.let { mp ->
                                runCatching { mp.setSurface(null) }
                            }
                            surfaceRef?.let { s ->
                                runCatching { s.release() }
                            }
                            surfaceRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            },
            update = { textureView ->
                textureView.tag = videoAspectRatio
                textureViewRef = textureView
                applyLightboxVideoTransform(
                    textureView,
                    textureView.width,
                    textureView.height,
                    videoAspectRatio
                )
                val st = textureView.surfaceTexture
                if (st != null && surfaceRef == null) {
                    val s = Surface(st)
                    surfaceRef = s
                    mediaPlayerRef?.let { mp ->
                        runCatching { mp.setSurface(s) }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Center Play/Pause Overlay Button (shown when chrome is visible or video is paused)
        AnimatedVisibility(
            visible = isPrepared && (chromeVisible || !isPlaying),
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC0F172A))
                    .border(1.dp, Color(0x44FFFFFF), CircleShape)
                    .clickable { togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "一時停止" else "再生",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        // Integrated Bottom Video Control Bar (Play/Pause, Scrubber, Speed, Mute, Loop — zero bounce!)
        AnimatedVisibility(
            visible = isPrepared && chromeVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            val speedLabel = if (playbackSpeed % 1f == 0f) {
                String.format(java.util.Locale.US, "%.1fx", playbackSpeed)
            } else {
                String.format(java.util.Locale.US, "%.2gx", playbackSpeed)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xCC0B0F14),
                                Color(0xF50B0F14)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (caption.isNotBlank()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2E8F0),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Scrubber + Timestamps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = formatDurationSeconds(currentPosSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFFE2E8F0)
                    )
                    Slider(
                        value = currentPosSec.coerceIn(0, totalDurationSec).toFloat(),
                        onValueChange = { newSec ->
                            onChromeInteraction()
                            val target = newSec.toInt().coerceIn(0, totalDurationSec)
                            currentPosSec = target
                            onPositionChanged(target)
                            mediaPlayerRef?.let { mp ->
                                runCatching { mp.seekTo(target * 1000) }
                            }
                        },
                        valueRange = 0f..totalDurationSec.coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                    )
                    Text(
                        text = formatDurationSeconds(totalDurationSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFF94A3B8)
                    )
                }

                // Bottom Utility Controls: Play/Pause | Speed | Loop | Mute
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1D2734))
                                .clickable { togglePlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "一時停止" else "再生",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF1D2734))
                                .border(1.dp, Color(0xFF2D3E50), CircleShape)
                                .clickable {
                                    onChromeInteraction()
                                    val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                                    val idx = speeds.indexOfFirst { it == playbackSpeed }.takeIf { it >= 0 } ?: 0
                                    val next = speeds[(idx + 1) % speeds.size]
                                    playbackSpeed = next
                                    mediaPlayerRef?.let { mp ->
                                        if (mp.isPlaying) applySpeed(mp, next)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = speedLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLooping) accentColor.copy(alpha = 0.24f) else Color(0xFF1D2734)
                                )
                                .clickable {
                                    onChromeInteraction()
                                    val next = !isLooping
                                    isLooping = next
                                    mediaPlayerRef?.let { mp ->
                                        runCatching { mp.isLooping = next }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "ループ",
                                tint = if (isLooping) accentColor else Color(0xFF94A3B8),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMuted) Color(0x33EF4444) else Color(0xFF1D2734)
                                )
                                .clickable {
                                    onChromeInteraction()
                                    val nextMute = !isMuted
                                    isMuted = nextMute
                                    mediaPlayerRef?.let { mp ->
                                        val vol = if (nextMute) 0f else 1f
                                        runCatching { mp.setVolume(vol, vol) }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "ミュート解除" else "ミュート",
                                tint = if (isMuted) Color(0xFFFCA5A5) else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun applyLightboxVideoTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    targetAspectRatio: Float
) {
    if (viewWidth <= 0 || viewHeight <= 0 || targetAspectRatio <= 0f) return
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val scaleX: Float
    val scaleY: Float
    if (targetAspectRatio > viewAspect) {
        scaleX = 1f
        scaleY = viewAspect / targetAspectRatio
    } else {
        scaleX = targetAspectRatio / viewAspect
        scaleY = 1f
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.setTransform(matrix)
}

@Composable
fun LightboxImageDialog(
    assetPath: String,
    title: String,
    badge: String? = null,
    initialPositionSeconds: Int = 0,
    onSaveMedia: ((assetPath: String) -> Unit)? = null,
    onDismiss: (lastPositionSeconds: Int) -> Unit
) {
    LightboxImageDialog(
        items = listOf(
            LightboxMediaItem(
                assetPath = assetPath,
                title = title,
                badge = badge,
                initialPositionSeconds = initialPositionSeconds
            )
        ),
        currentIndex = 0,
        onNext = {},
        onPrevious = {},
        onSaveMedia = onSaveMedia,
        onDismiss = onDismiss
    )
}

@Composable
fun MediaWaveNavigationRail(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit,
    onAddFolderClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(80.dp)
            .background(colors.surfaceCard)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentPrimaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = "Slope Archive",
                        tint = colors.accentPrimaryDeep,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BottomTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val tint = if (isSelected) colors.accentPrimaryDeep else colors.textMuted
                        val icon = when (tab) {
                            BottomTab.ROOMS -> if (isSelected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
                            BottomTab.GALLERY -> if (isSelected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
                            BottomTab.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectTab(tab) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.accentPrimaryContainer else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint
                            )
                        }
                    }
                }
            }

            if (onAddFolderClick != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.accentPrimaryContainer)
                        .clickable(onClick = onAddFolderClick)
                        .pointerHoverIcon(PointerIcon.Hand),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "フォルダーを追加",
                        tint = colors.accentPrimaryDeep,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.outlineVariant)
        )
    }
}

@Composable
fun RoomDetailPlaceholder(
    onSelectFirstRoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = null,
                    tint = colors.accentPrimaryDeep,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = "メンバーを選択してください",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = "左側のアーカイブ一覧からメンバーを選択すると、保存されたメッセージ・写真・動画・ボイスがここに表示されます。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp)
            )
            if (onSelectFirstRoom != null) {
                Button(
                    onClick = onSelectFirstRoom,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentPrimary,
                        contentColor = colors.onPrimary
                    ),
                    shape = CircleShape,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubble,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("最初のトークを開く")
                }
            }
        }
    }
}
