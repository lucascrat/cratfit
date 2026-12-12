package com.fitcrat.app.ui.run

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.run.RoutePoint
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

private val RouteColor = Color(0xFF16A34A)

/**
 * Trajeto da atividade. Usa o Google Maps quando há chave configurada (android/local.properties);
 * sem chave, cai no desenho simples (RouteCanvas).
 *
 * @param follow true = acompanha a posição atual (gravando); false = enquadra a rota inteira (revisão).
 */
@Composable
fun RouteView(
    route: List<RoutePoint>,
    follow: Boolean,
    modifier: Modifier = Modifier,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    capture: MapCapture? = null,
    /** Permite arrastar e dar zoom. Padrão: só quando não está acompanhando a gravação. */
    gestures: Boolean = !follow,
    /** Margem (px) ao enquadrar a rota; o estúdio de vídeo usa mais, para sobrar mapa ao girar. */
    fitPaddingPx: Int = 80,
) {
    if (!BuildConfig.MAPS_ENABLED) {
        RouteCanvas(route, modifier)
        return
    }
    RouteMap(route, follow, modifier, bottomInset, capture, gestures, fitPaddingPx)
}

@Composable
@OptIn(com.google.maps.android.compose.MapsComposeExperimentalApi::class)
private fun RouteMap(route: List<RoutePoint>, follow: Boolean, modifier: Modifier, bottomInset: androidx.compose.ui.unit.Dp, capture: MapCapture?, gestures: Boolean, fitPaddingPx: Int) {
    val style = MapStyles.current(androidx.compose.ui.platform.LocalContext.current)
    var hideRoute by remember { mutableStateOf(false) }
    val camera = rememberCameraPositionState()
    var loaded by remember { mutableStateOf(false) }
    val points = remember(route.size) { route.map { LatLng(it.lat, it.lng) } }

    LaunchedEffect(loaded, points.size, follow, fitPaddingPx) {
        if (!loaded || points.isEmpty()) return@LaunchedEffect
        runCatching {
            if (follow || points.size < 2) {
                camera.animate(CameraUpdateFactory.newLatLngZoom(points.last(), 17f))
            } else {
                fitRoute(camera, points, fitPaddingPx)
            }
        }
    }

    GoogleMap(
        modifier = modifier,
        // os cartões cobrem a parte de baixo: centraliza a posição na área visível
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = bottomInset),
        cameraPositionState = camera,
        properties = MapProperties(isMyLocationEnabled = false, mapType = style.type, mapStyleOptions = style.options),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
            scrollGesturesEnabled = gestures,
            zoomGesturesEnabled = gestures,
            rotationGesturesEnabled = gestures,
            tiltGesturesEnabled = gestures,
        ),
        onMapLoaded = { loaded = true },
    ) {
        if (capture != null) {
            com.google.maps.android.compose.MapEffect(capture, points.size, style) { map ->
                capture.shooter = shooter@{
                    if (!loaded) return@shooter null
                    // esconde a rota (o vídeo desenha ela aos poucos), espera o mapa redesenhar e tira a foto
                    hideRoute = true
                    kotlinx.coroutines.delay(if (style.type == com.google.maps.android.compose.MapType.NORMAL) 700 else 1200)
                    val bmp = kotlinx.coroutines.withTimeoutOrNull(4000) {
                        kotlinx.coroutines.suspendCancellableCoroutine<android.graphics.Bitmap?> { cont ->
                            map.snapshot { b -> if (cont.isActive) cont.resume(b) { } }
                        }
                    }
                    val proj = map.projection
                    val pts = points.map { proj.toScreenLocation(it).let { s -> android.graphics.PointF(s.x.toFloat(), s.y.toFloat()) } }
                    hideRoute = false
                    bmp?.let { com.fitcrat.app.video.MapShot(it, pts) }
                }
            }
        }
        if (!hideRoute && points.size >= 2) Polyline(points = points, color = RouteColor, width = 16f, jointType = com.google.android.gms.maps.model.JointType.ROUND)
        if (!hideRoute) points.firstOrNull()?.let { Circle(center = it, radius = 6.0, fillColor = Color.White, strokeColor = RouteColor) }
        if (!hideRoute) points.lastOrNull()?.let { Circle(center = it, radius = 7.0, fillColor = RouteColor, strokeColor = Color.White) }
    }
}

private suspend fun fitRoute(camera: CameraPositionState, points: List<LatLng>, padding: Int = 80) {
    val bounds = LatLngBounds.builder().apply { points.forEach { include(it) } }.build()
    camera.animate(CameraUpdateFactory.newLatLngBounds(bounds, padding))
}

/** Permite à tela pedir uma foto do mapa enquadrando a rota (para o vídeo). Sem Google Maps, fica nula. */
class MapCapture {
    internal var shooter: (suspend () -> com.fitcrat.app.video.MapShot?)? = null
    suspend fun capture(): com.fitcrat.app.video.MapShot? = runCatching { shooter?.invoke() }.getOrNull()
}