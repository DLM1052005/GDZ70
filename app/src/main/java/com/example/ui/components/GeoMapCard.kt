package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.geo.GeoMapRenderer
import com.example.data.geo.GeoObjectKind
import com.example.data.geo.parseGeoMapBlock
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeoMapCard(
    raw: String,
    isClosed: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val parsed = remember(raw) { parseGeoMapBlock(raw) }
    var renderedBitmap by remember(raw, isClosed) { mutableStateOf<Bitmap?>(null) }
    var renderError by remember(raw, isClosed) { mutableStateOf<String?>(null) }
    var showFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(raw, isClosed) {
        if (!isClosed) return@LaunchedEffect
        renderError = null
        try {
            val res = withContext(Dispatchers.Default) {
                GeoMapRenderer.render(context, parsed)
            }
            renderedBitmap = res.bitmap
        } catch (t: Throwable) {
            renderError = t.localizedMessage ?: "Ошибка построения карты"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF06101E))
            .border(1.dp, GeometryEmerald.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(10.dp)
            .testTag("geo_map_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = null,
                    tint = GeometryEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = parsed.title.uppercase(),
                        color = GeometryEmerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${parsed.mapId.titleRu} • ${parsed.mapId.subtitleRu}",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            if (renderedBitmap != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardSurfaceDark)
                        .border(1.dp, GeometryEmerald.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .clickable { showFullscreen = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("geo_map_zoom_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "Увеличить карту",
                        tint = CyanGlow,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Атлас",
                        color = CyanGlow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        when {
            !isClosed || (renderedBitmap == null && renderError == null) -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 4.dp)
                        .testTag("geo_map_loading")
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = GeometryEmerald,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Построение футуристической карты...",
                        color = GeometryEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            renderedBitmap != null -> {
                Image(
                    bitmap = renderedBitmap!!.asImageBitmap(),
                    contentDescription = "Карта: ${parsed.title}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showFullscreen = true }
                        .testTag("geo_map_image")
                )
            }

            else -> {
                Text(
                    text = renderError ?: "Не удалось отобразить карту",
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp
                )
            }
        }

        if (parsed.markers.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                parsed.markers.forEach { marker ->
                    val accent = geoMarkerComposeColor(marker.kind)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("geo_map_legend_${marker.number}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = marker.number.toString(),
                                color = Color(0xFF04101D),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = marker.name,
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showFullscreen && renderedBitmap != null) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }

        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF5020813))
            ) {
                Image(
                    bitmap = renderedBitmap!!.asImageBitmap(),
                    contentDescription = "Полноэкранная карта: ${parsed.title}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4.5f)
                                scale = nextScale
                                if (nextScale > 1.02f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color(0xB806101E))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = parsed.title,
                            color = GeometryEmerald,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Сведите/разведите пальцы для масштаба (${"%.1f".format(scale)}×)",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = { showFullscreen = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть карту",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun geoMarkerComposeColor(kind: GeoObjectKind): Color {
    return when (kind) {
        GeoObjectKind.SEA, GeoObjectKind.OCEAN, GeoObjectKind.STRAIT, GeoObjectKind.GULF, GeoObjectKind.LAKE, GeoObjectKind.RIVER -> CyanGlow
        GeoObjectKind.CITY, GeoObjectKind.STATION -> GoldCoin
        GeoObjectKind.MOUNTAIN, GeoObjectKind.CAPE -> Color(0xFFFB923C)
        GeoObjectKind.COUNTRY, GeoObjectKind.ISLAND, GeoObjectKind.PENINSULA -> GeometryEmerald
        else -> IndigoAura
    }
}
