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

private val RouteColor = Color(0xFF1BDA67)

/**
 * Trajeto da atividade. Usa o Google Maps quando há chave configurada (android/local.properties);
 * sem chave, cai no desenho simples (RouteCanvas).
 *
 * @param follow true = acompanha a posição atual (gravando); false = enquadra a rota inteira (revisão).
 */
@Composable
fun RouteView(route: List<RoutePoint>, follow: Boolean, modifier: Modifier = Modifier) {
    if (!BuildConfig.MAPS_ENABLED) {
        RouteCanvas(route, modifier)
        return
    }
    RouteMap(route, follow, modifier)
}

@Composable
private fun RouteMap(route: List<RoutePoint>, follow: Boolean, modifier: Modifier) {
    val camera = rememberCameraPositionState()
    var loaded by remember { mutableStateOf(false) }
    val points = remember(route.size) { route.map { LatLng(it.lat, it.lng) } }

    LaunchedEffect(loaded, points.size, follow) {
        if (!loaded || points.isEmpty()) return@LaunchedEffect
        runCatching {
            if (follow || points.size < 2) {
                camera.animate(CameraUpdateFactory.newLatLngZoom(points.last(), 17f))
            } else {
                fitRoute(camera, points)
            }
        }
    }

    GoogleMap(
        modifier = modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(16.dp)),
        cameraPositionState = camera,
        properties = MapProperties(isMyLocationEnabled = false),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
            scrollGesturesEnabled = !follow,
            zoomGesturesEnabled = !follow,
        ),
        onMapLoaded = { loaded = true },
    ) {
        if (points.size >= 2) Polyline(points = points, color = RouteColor, width = 14f)
        points.firstOrNull()?.let { Circle(center = it, radius = 6.0, fillColor = Color.White, strokeColor = RouteColor) }
        points.lastOrNull()?.let { Circle(center = it, radius = 7.0, fillColor = RouteColor, strokeColor = Color.White) }
    }
}

private suspend fun fitRoute(camera: CameraPositionState, points: List<LatLng>) {
    val bounds = LatLngBounds.builder().apply { points.forEach { include(it) } }.build()
    camera.animate(CameraUpdateFactory.newLatLngBounds(bounds, 80))
}
