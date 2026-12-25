package com.v2ray.ang.ui.mobile.compose

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val CardShape = RoundedCornerShape(20.dp)
val ControlShape = RoundedCornerShape(14.dp)

/** The one card of the app: a calm surface without border or shadow. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(content = content)
    }
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private val flagCache = ConcurrentHashMap<String, ImageBitmap>()

/** A picture, because many phones and all desktop fonts draw some flag emoji as two letters. */
@Composable
fun FlagIcon(countryCode: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val code = countryCode?.lowercase().orEmpty()
    val flag by produceState(flagCache[code], code) {
        value = flagCache[code] ?: if (code.length != 2) null else withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("flags/$code.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            }.getOrNull()?.also { flagCache[code] = it }
        }
    }
    // The box has one size for both cases, so rows never move when a flag appears.
    Box(modifier.size(width = 26.dp, height = 20.dp), contentAlignment = Alignment.Center) {
        val bitmap = flag
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = countryCode,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(26.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_gb_globe),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** The flag on a round base, so rows with and without a known country look alike. */
@Composable
fun FlagBadge(countryCode: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        FlagIcon(countryCode)
    }
}

/** An icon on a soft square, used in front of settings and actions. */
@Composable
fun IconBadge(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Nothing for an untested server, a colored pill for a result. */
@Composable
fun PingText(delayMillis: Long, modifier: Modifier = Modifier) {
    if (delayMillis == 0L) return
    val color = when {
        delayMillis < 0L -> MaterialTheme.colorScheme.error
        delayMillis <= 600L -> successColor()
        else -> warningColor()
    }
    Text(
        text = if (delayMillis < 0L) stringResource(R.string.gb_ping_failed)
        else stringResource(R.string.server_test_delay_value, delayMillis),
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        softWrap = false
    )
}
