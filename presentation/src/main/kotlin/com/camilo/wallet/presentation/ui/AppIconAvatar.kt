package com.camilo.wallet.presentation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.camilo.wallet.domain.model.DefaultCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private object AppIconBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    fun put(packageName: String, bitmap: ImageBitmap) {
        cache.put(packageName, bitmap)
    }
}

private val FALLBACK_APP_COLORS = listOf(
    0xFF1565C0L,
    0xFF2E7D32L,
    0xFF6A1B9AL,
    0xFF00838FL,
    0xFFE65100L,
    0xFFC62828L,
    0xFF3949ABL
)

private fun drawableToImageBitmap(drawable: Drawable, sizePx: Int = 96): ImageBitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
        return drawable.bitmap.asImageBitmap()
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
    val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}

private fun fallbackColorForApp(packageName: String, displayName: String): Color {
    val presetMatch = DefaultCatalog.bankPresetsCatalog.firstOrNull { inst ->
        inst.linkedPackageNames.any { it.equals(packageName, ignoreCase = true) }
    }
    if (presetMatch != null) return Color(presetMatch.colorHex)
    val idx = abs(displayName.lowercase().hashCode()) % FALLBACK_APP_COLORS.size
    return Color(FALLBACK_APP_COLORS[idx])
}

@Composable
fun AppIconAvatar(
    packageName: String,
    displayName: String,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = AppIconBitmapCache.get(packageName),
        key1 = packageName
    ) {
        if (value == null && packageName.isNotBlank()) {
            val loaded = withContext(Dispatchers.Default) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    drawableToImageBitmap(drawable)
                }.getOrNull()
            }
            if (loaded != null) {
                AppIconBitmapCache.put(packageName, loaded)
                value = loaded
            }
        }
    }

    val shape = RoundedCornerShape(10.dp)
    val bmp = iconBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        val accent = fallbackColorForApp(packageName, displayName)
        val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(accent.copy(alpha = 0.16f))
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
