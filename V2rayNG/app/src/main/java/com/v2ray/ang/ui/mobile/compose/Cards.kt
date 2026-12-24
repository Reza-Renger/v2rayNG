package com.v2ray.ang.ui.mobile.compose

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

val CardShape = RoundedCornerShape(12.dp)
val ControlShape = RoundedCornerShape(8.dp)

/** The one card of the app: flat, thin border, no shadow. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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

@Composable
fun ProtocolTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private val pingAmber = Color(0xFFC98A1B)

fun pingColor(delayMillis: Long): Color = when {
    delayMillis < 0L -> colorPingRed
    delayMillis <= 600L -> colorPing
    else -> pingAmber
}

/** Nothing for an untested server, a red cross mark text for one that did not answer. */
@Composable
fun PingText(delayMillis: Long, modifier: Modifier = Modifier) {
    val text = when {
        delayMillis == 0L -> ""
        delayMillis < 0L -> stringResource(R.string.gb_ping_failed)
        else -> stringResource(R.string.server_test_delay_value, delayMillis)
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = pingColor(delayMillis),
        maxLines = 1,
        softWrap = false
    )
}
