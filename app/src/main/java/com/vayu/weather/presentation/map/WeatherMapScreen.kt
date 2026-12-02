package com.vayu.weather.presentation.map

import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vayu.weather.R
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vayu.weather.domain.location.LocationTracker
import com.vayu.weather.presentation.weather.getWeatherIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.RasterLayer
import org.maplibre.compose.map.CameraConstraints
import org.maplibre.compose.map.LocalViewport
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.sources.rememberRasterTileSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Position

private const val TAG = "WeatherMap"
private const val MAP_MIN_ZOOM = 3f
private const val MAP_MAX_ZOOM = 18f
private const val DEFAULT_ZOOM = 10f
private const val FAB_ZOOM = 12f

private fun clampZoom(zoom: Double): Double =
    zoom.coerceIn(MAP_MIN_ZOOM.toDouble(), MAP_MAX_ZOOM.toDouble())

private fun mapConvertTemp(temp: Double): Int = temp.roundToInt()

private fun mapWeatherDescription(code: Int, isDay: Boolean): String = when (code) {
    0 -> if (isDay) "Clear Sky" else "Clear Night"
    1 -> "Mainly Clear"
    2 -> "Partly Cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55 -> "Drizzle"
    61, 63, 65 -> "Rain"
    71, 73, 75 -> "Snow"
    80, 81, 82 -> "Rain Showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Cloudy"
}

@Composable
fun WeatherMapScreen(
    locationTracker: LocationTracker,
    mapViewModel: MapViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var userLocation by remember { mutableStateOf<Location?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showLayerPanel by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    // Hoisted so the favorites strip can step aside when the radar
    // time-slider expands (a private in-slider state used to overlap it).
    var sliderExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val radarState by mapViewModel.radarState.collectAsState()
    val cloudState by mapViewModel.cloudState.collectAsState()
    val selectedBaseMap by mapViewModel.selectedBaseMap.collectAsState()
    val isAutoPlaying by mapViewModel.isAutoPlaying.collectAsState()
    val tappedWeather by mapViewModel.tappedWeather.collectAsState()
    val centerWeather by mapViewModel.centerWeather.collectAsState()
    val favoritePins by mapViewModel.favoritePins.collectAsState()
    val tempPoints by mapViewModel.tempPoints.collectAsState()
    val windPoints by mapViewModel.windPoints.collectAsState()
    val gridState by mapViewModel.gridState.collectAsState()
    val mapAlerts by mapViewModel.mapAlerts.collectAsState()
    val mapTilt by mapViewModel.mapTilt.collectAsState()
    val searchNavigateTo by mapViewModel.searchNavigateTo.collectAsState()

    LaunchedEffect(Unit) {
        userLocation = locationTracker.getCurrentLocation()
        isLoading = false
        mapViewModel.refreshFavoritePins()
    }

    val radarTileUrl = remember(radarState) {
        radarState.currentPath?.let { "${radarState.tileHost}$it/256/{z}/{x}/{y}/${radarState.colorScheme.id}/1_1.png" }
    }
    val cloudTileUrl = remember(cloudState) {
        cloudState.currentPath?.let { "${cloudState.tileHost}$it/256/{z}/{x}/{y}/2/1_1.png" }
    }
    val mapStyle = remember(selectedBaseMap) {
        if (selectedBaseMap == BaseMapStyle.SATELLITE) {
            BaseStyle.Json(
                """{
                    "version": 8,
                    "sources": {
                        "satellite": {
                            "type": "raster",
                            "tiles": ["https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"],
                            "tileSize": 256,
                            "maxzoom": 18
                        }
                    },
                    "layers": [{
                        "id": "satellite",
                        "type": "raster",
                        "source": "satellite"
                    }]
                }"""
            )
        } else {
            BaseStyle.Uri(selectedBaseMap.styleUrl)
        }
    }

    val mapState = rememberMapState(
        baseStyle = mapStyle,
        initialCameraPosition = CameraPosition(
            center = Position(latitude = 20.0, longitude = 0.0),
            zoom = clampZoom(DEFAULT_ZOOM.toDouble())
        )
    ) {
        // Radar overlay — key on URL forces source update during autoplay
        // maxZoom bumped to 10 so radar tiles render at typical user zoom (10-14)
        if (radarTileUrl != null && radarState.overlayType == OverlayType.RADAR) {
            key(radarTileUrl) {
                val src = rememberRasterTileSource(
                    tiles = listOf(radarTileUrl),
                    tileSize = 256
                ) {
                    minZoom = 0
                    maxZoom = 10
                }
                RasterLayer(
                    id = "radar",
                    source = src,
                    visible = true,
                    minZoom = 0f,
                    maxZoom = 10f,
                    opacity = const(radarState.opacity)
                )
            }
        }
        // Cloud overlay
        if (cloudTileUrl != null && radarState.overlayType == OverlayType.CLOUDS) {
            key(cloudTileUrl) {
                val src = rememberRasterTileSource(
                    tiles = listOf(cloudTileUrl),
                    tileSize = 256
                ) {
                    minZoom = 0
                    maxZoom = 10
                }
                RasterLayer(
                    id = "clouds",
                    source = src,
                    visible = true,
                    minZoom = 0f,
                    maxZoom = 10f,
                    opacity = const(cloudState.opacity)
                )
            }
        }
        // Temperature overlay: one circle per grid sample, blurred so the
        // coarse grid reads as a field. GeoJSON layers let MapLibre place
        // the points, avoiding the lat/lon → screen projection problem.
        if (radarState.overlayType == OverlayType.TEMPERATURE && tempPoints.isNotEmpty()) {
            val temperatureOverlay = remember(tempPoints) { temperatureOverlayData(tempPoints) }
            val source = rememberGeoJsonSource(temperatureOverlay)
            CircleLayer(
                id = "temperature-overlay",
                source = source,
                opacity = const(0.45f),
                color = temperatureColorExpression(),
                radius = const(100.dp),
                blur = const(0.8f)
            )
        }
        // Wind overlay: one arrow per grid sample, coloured by speed.
        if (radarState.overlayType == OverlayType.WIND && windPoints.isNotEmpty()) {
            val visibleBounds = LocalViewport.current?.visibleBounds?.toBoundingBox()
            val bounds = visibleBounds?.let { gridBounds(it) }
            val windOverlay = remember(windPoints, bounds) {
                windOverlayData(
                    windPoints,
                    windArrowLengthDegrees(
                        spanLat = bounds?.spanLat ?: 0.5,
                        spanLon = bounds?.spanLon ?: 0.5
                    )
                )
            }
            val source = rememberGeoJsonSource(windOverlay)
            LineLayer(
                id = "wind-overlay",
                source = source,
                opacity = const(0.9f),
                color = windColorExpression(),
                width = const(2.dp),
                cap = const(LineCap.Round),
                join = const(LineJoin.Round)
            )
        }
    }

    LaunchedEffect(userLocation) {
        userLocation?.let { loc ->
            mapState.setCameraPosition(
                CameraPosition(
                    center = Position(latitude = loc.latitude, longitude = loc.longitude),
                    zoom = clampZoom(DEFAULT_ZOOM.toDouble()),
                    pitch = mapTilt.degrees.toDouble()
                )
            )
            mapViewModel.onBoundsChanged(loc.latitude, loc.longitude)
        }
    }

    // Navigate camera when search finds a city
    LaunchedEffect(searchNavigateTo) {
        searchNavigateTo?.let { (lat, lon) ->
            mapState.setCameraPosition(
                CameraPosition(
                    center = Position(latitude = lat, longitude = lon),
                    zoom = clampZoom(10.0),
                    bearing = mapState.cameraPosition.bearing,
                    pitch = mapTilt.degrees.toDouble()
                )
            )
            mapViewModel.onBoundsChanged(lat, lon)
            mapViewModel.consumeSearchNavigate()
            showSearch = false
            searchQuery = ""
        }
    }

    // Apply tilt changes when user taps Tilt FAB item
    LaunchedEffect(mapTilt) {
        val current = mapState.cameraPosition
        mapState.setCameraPosition(
            CameraPosition(
                center = current.center,
                zoom = current.zoom,
                bearing = current.bearing,
                pitch = mapTilt.degrees.toDouble()
            )
        )
    }

    val viewport = mapState.viewport
    val overlayBounds = remember(viewport) {
        viewport?.let { gridBounds(it.visibleBounds.toBoundingBox()) }
    }

    // Keep the "conditions at map center" mini-card and the alert chips in
    // sync when the user pans/zooms. Previously onBoundsChanged fired only on
    // programmatic camera moves, so the card showed stale weather while
    // presenting itself as the map-center conditions.
    LaunchedEffect(mapState.cameraPosition.center, mapState.cameraPosition.zoom) {
        val center = mapState.cameraPosition.center
        // Skip the untouched first position (20°N, 0°) — it would fire a
        // pointless request over the Atlantic before the camera moves.
        if (center.latitude == 20.0 && center.longitude == 0.0) return@LaunchedEffect
        kotlinx.coroutines.delay(700) // debounce while the user drags
        mapViewModel.onBoundsChanged(center.latitude, center.longitude)
    }

    // Sample the temperature/wind grid from the visible viewport whenever the
    // overlay is active or the camera settles after a pan/zoom. Using the map's
    // own bounding box keeps all five samples on screen at every zoom level.
    LaunchedEffect(radarState.overlayType, overlayBounds) {
        val bounds = overlayBounds
        if (bounds != null &&
            (radarState.overlayType == OverlayType.TEMPERATURE || radarState.overlayType == OverlayType.WIND)
        ) {
            kotlinx.coroutines.delay(700)
            mapViewModel.loadGridData(bounds.centerLat, bounds.centerLon, bounds.spanLat, bounds.spanLon)
        }
    }

    // Animated tilt
    val animatedTilt by animateFloatAsState(
        targetValue = mapTilt.degrees,
        animationSpec = tween(400, easing = LinearEasing),
        label = "tilt"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // === MAP ===
        MaplibreMap(
            modifier = Modifier.fillMaxSize(),
            state = mapState,
            cameraConstraints = CameraConstraints {
                minZoom = MAP_MIN_ZOOM.toDouble()
                maxZoom = MAP_MAX_ZOOM.toDouble()
            },
            interactions = MapInteractions {
                callbacks {
                    click {
                        onEvent { event ->
                            event.position?.let { pos ->
                                mapViewModel.onMapTap(pos.latitude, pos.longitude)
                            }
                            ClickResult.Consume
                        }
                    }
                }
            }
        )

        if (isLoading) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

        // === TEMPERATURE/WIND LOADING / ERROR ===
        // An empty grid must not look like an empty map: the selected layer
        // reports whether it is still loading or failed, with a retry action.
        if (radarState.overlayType == OverlayType.TEMPERATURE || radarState.overlayType == OverlayType.WIND) {
            val isTemperature = radarState.overlayType == OverlayType.TEMPERATURE
            val hasData = if (isTemperature) tempPoints.isNotEmpty() else windPoints.isNotEmpty()
            if (!hasData) {
                val overlayName = if (isTemperature) "temperature" else "wind"
                val gridError = gridState.error
                when {
                    gridState.isLoading -> MapGridStatusCard(
                        message = "Loading $overlayName layer…",
                        modifier = Modifier.align(Alignment.Center)
                    )
                    gridError != null -> MapGridStatusCard(
                        message = gridError,
                        onRetry = mapViewModel::retryGridData,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }

        // === WEATHER ALERT ZONES ===
        // The MapLibre Compose version in use cannot project lat/lon to screen
        // coordinates, so these are informational chips, not geographic pins.
        // They are stacked in a column (previously every chip drew on top of
        // the others at TopStart, overlapping the compass controls). The column
        // starts BELOW the control rail: the rail (compass + 3 FABs) ends at
        // 52dp + 40dp + 3*48dp + 3*4dp ≈ 248dp; starting at 268dp keeps the
        // chips clear of the reset-compass button.
        if (mapAlerts.isNotEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(top = 268.dp, start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                mapAlerts.take(2).forEach { alert ->
                    AlertZoneMarker(
                        alert = alert
                    )
                }
                if (mapAlerts.size > 2) {
                    Text(
                        text = "+${mapAlerts.size - 2} more",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // === COMPASS + ZOOM CONTROLS (top-left) ===
        Column(
            modifier = Modifier.align(Alignment.TopStart).padding(top = 52.dp, start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompassIndicator()
            // Zoom In
            SmallFloatingActionButton(
                onClick = {
                    val current = mapState.cameraPosition
                    mapState.setCameraPosition(
                        CameraPosition(
                            center = current.center,
                            zoom = clampZoom(current.zoom + 1.0),
                            bearing = current.bearing,
                            pitch = current.pitch
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                elevation = FloatingActionButtonDefaults.elevation(2.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
            // Zoom Out
            SmallFloatingActionButton(
                onClick = {
                    val current = mapState.cameraPosition
                    mapState.setCameraPosition(
                        CameraPosition(
                            center = current.center,
                            zoom = clampZoom(current.zoom - 1.0),
                            bearing = current.bearing,
                            pitch = current.pitch
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                elevation = FloatingActionButtonDefaults.elevation(2.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
            // Compass Reset
            SmallFloatingActionButton(
                onClick = {
                    val current = mapState.cameraPosition
                    mapState.setCameraPosition(
                        CameraPosition(
                            center = current.center,
                            zoom = current.zoom,
                            bearing = 0.0,
                            pitch = 0.0
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                elevation = FloatingActionButtonDefaults.elevation(2.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = "Reset compass", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }

        // === LIVE WEATHER MINI-CARD (top center) ===
        centerWeather?.let { info ->
            if (!info.isLoading && info.error == null) {
                Card(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp, start = 60.dp, end = 60.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                    elevation = CardDefaults.cardElevation(3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = getWeatherIcon(info.weatherCode, info.isDay),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "${info.temperature.roundToInt()}°",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            mapWeatherDescription(info.weatherCode, info.isDay),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // === SEARCH BAR ===
        // start = 60.dp keeps the field clear of the compass/zoom rail at the
        // top-left; a full-width field drew over those controls.
        AnimatedVisibility(visible = showSearch, enter = slideInVertically { -it }, exit = slideOutVertically { -it }, modifier = Modifier.align(Alignment.TopCenter).padding(top = if (centerWeather != null && centerWeather?.error == null) 90.dp else 48.dp, start = 60.dp, end = 16.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search city...", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    IconButton(onClick = {
                        if (searchQuery.isNotBlank()) {
                            mapViewModel.searchCity(searchQuery)
                        }
                    }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
                    }
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = {
                        if (searchQuery.isNotBlank()) {
                            mapViewModel.searchCity(searchQuery)
                        }
                    }
                ),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // === LAYER PANEL (compact floating card) ===
        if (showLayerPanel) {
            LayerSelectorPanel(
                selectedBaseMap = selectedBaseMap,
                overlayType = radarState.overlayType,
                radarColorScheme = radarState.colorScheme,
                radarOpacity = radarState.opacity,
                cloudOpacity = cloudState.opacity,
                onBaseMapSelected = { mapViewModel.selectBaseMapStyle(it) },
                onOverlayTypeSelected = { type ->
                    mapViewModel.setOverlayType(type)
                    // Temperature/wind are data overlays: surface the matching
                    // legend as soon as one is chosen.
                    if (type == OverlayType.TEMPERATURE || type == OverlayType.WIND) {
                        showLegend = true
                    }
                },
                onRadarColorSchemeSelected = { mapViewModel.setRadarColorScheme(it) },
                onRadarOpacityChange = { mapViewModel.setRadarOpacity(it) },
                onCloudOpacityChange = { mapViewModel.setCloudOpacity(it) },
                onDismiss = { showLayerPanel = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 16.dp, start = 60.dp)
            )
        }

        // === FAVORITE CITIES STRIP (bottom, above radar slider) ===
        if (favoritePins.isNotEmpty()) {
            val radarActive = radarState.overlayType != OverlayType.NONE && mapViewModel.getActiveFrameCount() > 0
            val favBottomPadding = when {
                radarActive && sliderExpanded -> 132.dp
                radarActive -> 80.dp
                else -> 12.dp
            }
            FavoriteCitiesStrip(
                pins = favoritePins,
                onCityTap = { pin ->
                    val current = mapState.cameraPosition
                    mapState.setCameraPosition(
                        CameraPosition(
                            center = Position(latitude = pin.city.latitude, longitude = pin.city.longitude),
                            zoom = clampZoom(FAB_ZOOM.toDouble()),
                            bearing = current.bearing,
                            pitch = current.pitch
                        )
                    )
                    mapViewModel.onBoundsChanged(pin.city.latitude, pin.city.longitude)
                },
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = favBottomPadding, start = 12.dp, end = 12.dp)
            )
        }

        // === RIGHT SIDE FABs ===
        // === EXPANDABLE FAB MENU (single FAB that expands) ===
        var fabExpanded by remember { mutableStateOf(false) }
        val fabBottomPadding = if (radarState.overlayType != OverlayType.NONE && mapViewModel.getActiveFrameCount() > 0) 80.dp else 16.dp

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Expanded menu items
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    MapFabItem(Icons.Rounded.MyLocation, "My Location") {
                        val loc = userLocation
                        if (loc != null) {
                            mapState.setCameraPosition(
                                CameraPosition(
                                    center = Position(latitude = loc.latitude, longitude = loc.longitude),
                                    zoom = clampZoom(FAB_ZOOM.toDouble()),
                                    bearing = mapState.cameraPosition.bearing,
                                    pitch = mapTilt.degrees.toDouble()
                                )
                            )
                            mapViewModel.onBoundsChanged(loc.latitude, loc.longitude)
                        } else {
                            // Re-request location
                            scope.launch {
                                try {
                                    val freshLoc = locationTracker.getCurrentLocation()
                                    freshLoc?.let { loc2 ->
                                        userLocation = loc2
                                        mapState.setCameraPosition(
                                            CameraPosition(
                                                center = Position(latitude = loc2.latitude, longitude = loc2.longitude),
                                                zoom = clampZoom(FAB_ZOOM.toDouble()),
                                                bearing = mapState.cameraPosition.bearing,
                                                pitch = mapTilt.degrees.toDouble()
                                            )
                                        )
                                        mapViewModel.onBoundsChanged(loc2.latitude, loc2.longitude)
                                    }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Failed to get location", e)
                                }
                            }
                        }
                        fabExpanded = false
                    }
                    MapFabItem(Icons.Rounded.Search, "Search") { showSearch = !showSearch; fabExpanded = false }
                    MapFabItem(Icons.Rounded.Layers, "Layers") { showLayerPanel = !showLayerPanel; fabExpanded = false }
                    MapFabItem(Icons.Rounded.Explore, "Tilt: ${mapTilt.label}") { mapViewModel.cycleTilt(); fabExpanded = false }
                    MapFabItem(Icons.Rounded.CloudQueue, "Legend") { showLegend = !showLegend; fabExpanded = false }
                    MapFabItem(Icons.Rounded.Share, "Share") { scope.launch { shareMapScreenshot(context, mapState, centerWeather) }; fabExpanded = false }
                }
            }

            // Main FAB
            FloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                containerColor = if (fabExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .size(52.dp)
                    .semantics {
                        contentDescription = if (fabExpanded) "Close menu" else "Map options"
                    }
            ) {
                Icon(
                    imageVector = if (fabExpanded) Icons.Rounded.Close else Icons.Rounded.Menu,
                    contentDescription = null,
                    tint = if (fabExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // === LEGEND ===
        if (showLegend) {
            val radarActive = radarState.overlayType != OverlayType.NONE && mapViewModel.getActiveFrameCount() > 0
            // Park the legend above the favorites strip when both are visible,
            // otherwise it draws over the trailing chips and steals their taps.
            val legendBottomPadding = when {
                radarActive && favoritePins.isNotEmpty() -> 150.dp
                radarActive -> 90.dp
                else -> 80.dp
            }
            RadarLegend(overlayType = radarState.overlayType, modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = legendBottomPadding))
        }

        // === TAP WEATHER CARD ===
        tappedWeather?.let { info ->
            MapWeatherCard(info = info, onDismiss = { mapViewModel.dismissTappedWeather() }, modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp, start = 16.dp, end = 16.dp))
        }

        // === TIME SLIDER (compact) ===
        if (radarState.overlayType != OverlayType.NONE && mapViewModel.getActiveFrameCount() > 0) {
            RadarTimeSlider(
                overlayType = radarState.overlayType,
                currentLabel = mapViewModel.getActiveFrameLabel(),
                frameIndex = mapViewModel.getActiveFrameIndex(),
                frameCount = mapViewModel.getActiveFrameCount(),
                onFrameSelected = { mapViewModel.selectFrame(it) },
                onPreviousFrame = { mapViewModel.selectPreviousFrame() },
                onNextFrame = { mapViewModel.selectNextFrame() },
                onToggleAutoPlay = { mapViewModel.toggleAutoPlay() },
                isAutoPlaying = isAutoPlaying,
                expanded = sliderExpanded,
                onToggleExpanded = { sliderExpanded = !sliderExpanded },
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 12.dp, start = 12.dp, end = 76.dp)
            )
        }
    }
}

// === Grid Overlay Status ===
@Composable
private fun MapGridStatusCard(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ),
        elevation = CardDefaults.cardElevation(3.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onRetry == null) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (onRetry != null) {
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

// === Alert Zone Marker ===
@Composable
private fun AlertZoneMarker(
    alert: MapWeatherAlert,
    modifier: Modifier = Modifier
) {
    val severityColor = when (alert.severity) {
        "high" -> Color(0xFFF44336)
        "medium" -> Color(0xFFFF9800)
        else -> Color(0xFFFFC107)
    }

    Box(modifier = modifier.padding(8.dp)) {
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = severityColor.copy(alpha = 0.9f)),
            elevation = CardDefaults.cardElevation(3.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        alert.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 10.sp
                    )
                    Text(
                        alert.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// === Compass Indicator ===
@Composable
private fun CompassIndicator(modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = CircleShape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)), elevation = CardDefaults.cardElevation(2.dp)) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(28.dp)) {
                drawLine(Color.Red, center, center.copy(y = center.y - size.height / 2), strokeWidth = 2.5f)
                drawLine(Color.Gray.copy(alpha = 0.5f), center, center.copy(y = center.y + size.height / 2), strokeWidth = 1.5f)
                drawCircle(Color.Red, 2f, center)
            }
            Text("N", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.Red, modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp), fontSize = 8.sp)
        }
    }
}

// === Map Weather Card (tap result) ===
@Composable
private fun MapWeatherCard(info: MapWeatherInfo, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)), elevation = CardDefaults.cardElevation(4.dp)) {
        if (info.isLoading) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Fetching weather...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        } else if (info.error != null) {
            Row(modifier = Modifier.padding(16.dp).clickable(onClick = onDismiss), verticalAlignment = Alignment.CenterVertically) {
                Text(info.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tap to dismiss", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
            }
        } else {
            Row(modifier = Modifier.padding(16.dp).clickable(onClick = onDismiss), verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = getWeatherIcon(info.weatherCode, info.isDay), contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("${info.temperature.roundToInt()}°", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(mapWeatherDescription(info.weatherCode, info.isDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    info.windSpeed?.let { Text("${it.roundToInt()} km/h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)) }
                    info.humidity?.let { Text("${it.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)) }
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.Visibility, contentDescription = "Dismiss", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
            }
        }
    }
}

// === Favorite Pin Overlay ===
@Composable
private fun FavoritePinOverlay(pin: MapFavoritePin, modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)), elevation = CardDefaults.cardElevation(1.dp)) {
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    pin.weatherCode?.let { code ->
                        Icon(imageVector = getWeatherIcon(code, pin.isDay), contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    pin.temperature?.let { temp ->
                        Text("${temp.roundToInt()}°", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 10.sp)
                    }
                }
            }
            val pinColor = MaterialTheme.colorScheme.primaryContainer
            Canvas(modifier = Modifier.size(8.dp, 6.dp)) {
                drawPath(Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2, size.height)
                    close()
                }, color = pinColor)
            }
        }
    }
}

// === Favorite Cities Strip ===
@Composable
private fun FavoriteCitiesStrip(
    pins: List<MapFavoritePin>,
    onCityTap: (MapFavoritePin) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(pins.size) { index ->
            val pin = pins[index]
            Card(
                onClick = { onCityTap(pin) },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                elevation = CardDefaults.cardElevation(3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pin.weatherCode?.let { code ->
                        Icon(
                            imageVector = getWeatherIcon(code, pin.isDay),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Column {
                        Text(
                            pin.city.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        pin.temperature?.let { temp ->
                            Text(
                                "${temp.roundToInt()}°",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

// === Legend ===
@Composable
private fun RadarLegend(overlayType: OverlayType, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(com.vayu.weather.ui.theme.SkyCastTokens.RadiusLg),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ),
        elevation = CardDefaults.cardElevation(com.vayu.weather.ui.theme.SkyCastTokens.ElevationMedium)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = when (overlayType) {
                    OverlayType.RADAR -> "Precipitation"
                    OverlayType.CLOUDS -> "Cloud Cover"
                    OverlayType.TEMPERATURE -> "Temperature"
                    OverlayType.WIND -> "Wind Speed"
                    else -> ""
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            when (overlayType) {
                OverlayType.RADAR -> {
                    Canvas(modifier = Modifier.width(140.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                        val colors = listOf(Color(0x00000000), Color(0xFF66CCFF), Color(0xFF009900), Color(0xFFFFCC00), Color(0xFFFF6600), Color(0xFFFF0000), Color(0xFFCC0066))
                        val step = size.width / (colors.size - 1)
                        for (i in 0 until colors.size - 1) drawRect(colors[i], Offset(i * step, 0f), androidx.compose.ui.geometry.Size(step + 1f, size.height))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("0", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("mm/h", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                }
                OverlayType.CLOUDS -> {
                    Canvas(modifier = Modifier.width(140.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color(0x00000000), Color(0x88FFFFFF), Color(0xDDFFFFFF))))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("Overcast", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                }
                OverlayType.TEMPERATURE -> {
                    Canvas(modifier = Modifier.width(140.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                        val colors = listOf(TemperatureColdestColor) + TemperatureColorStops.map { it.second }
                        val step = size.width / (colors.size - 1)
                        for (i in 0 until colors.size - 1) drawRect(colors[i], Offset(i * step, 0f), androidx.compose.ui.geometry.Size(step + 1f, size.height))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("-10°C", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("35°C+", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                }
                OverlayType.WIND -> {
                    Canvas(modifier = Modifier.width(140.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                        val colors = listOf(WindCalmColor) + WindColorStops.map { it.second }
                        val step = size.width / (colors.size - 1)
                        for (i in 0 until colors.size - 1) drawRect(colors[i], Offset(i * step, 0f), androidx.compose.ui.geometry.Size(step + 1f, size.height))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Calm", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("Gale", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                }
                else -> {}
            }
        }
    }
}

// === Layer Selector ===
@Composable
private fun LayerSelectorPanel(selectedBaseMap: BaseMapStyle, overlayType: OverlayType, radarColorScheme: RadarColorScheme, radarOpacity: Float, cloudOpacity: Float, onBaseMapSelected: (BaseMapStyle) -> Unit, onOverlayTypeSelected: (OverlayType) -> Unit, onRadarColorSchemeSelected: (RadarColorScheme) -> Unit, onRadarOpacityChange: (Float) -> Unit, onCloudOpacityChange: (Float) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // Re-skinned with SkyCast design system: SkyCastCard surface, 16dp radius,
    // 8dp gap between rows, weight-aware selected state, accessible icons.
    Card(
        modifier = modifier.heightIn(max = 520.dp),
        shape = com.vayu.weather.ui.theme.SkyCastTokens.RadiusLg.let { androidx.compose.foundation.shape.RoundedCornerShape(it) },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        ),
        elevation = CardDefaults.cardElevation(com.vayu.weather.ui.theme.SkyCastTokens.ElevationHigh)
    ) {
        Column(
            modifier = Modifier
                .width(280.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.map_layers),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }

            // OVERLAY TYPE
            SectionLabel("Weather overlay")
            listOf(OverlayType.NONE, OverlayType.RADAR, OverlayType.CLOUDS, OverlayType.TEMPERATURE, OverlayType.WIND).forEach { type ->
                LayerRow(
                    icon = when (type) {
                        OverlayType.NONE -> Icons.Rounded.VisibilityOff
                        OverlayType.RADAR -> Icons.Rounded.Visibility
                        OverlayType.CLOUDS -> Icons.Rounded.CloudQueue
                        OverlayType.TEMPERATURE -> Icons.Rounded.Thermostat
                        OverlayType.WIND -> Icons.Rounded.Waves
                    },
                    label = type.displayName,
                    isSelected = overlayType == type,
                    onClick = { onOverlayTypeSelected(type) }
                )
            }

            // OPACITY (radar/cloud only — temperature and wind use fixed styling)
            if (overlayType == OverlayType.RADAR || overlayType == OverlayType.CLOUDS) {
                SectionDivider()
                SectionLabel("Opacity")
                Slider(
                    value = if (overlayType == OverlayType.RADAR) radarOpacity else cloudOpacity,
                    onValueChange = { if (overlayType == OverlayType.RADAR) onRadarOpacityChange(it) else onCloudOpacityChange(it) },
                    valueRange = 0.1f..1f,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
                Text(
                    text = "${((if (overlayType == OverlayType.RADAR) radarOpacity else cloudOpacity) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.align(Alignment.End)
                )
            }

            // COLOR SCHEME (radar only)
            if (overlayType == OverlayType.RADAR) {
                SectionDivider()
                SectionLabel("Color scheme")
                RadarColorScheme.entries.forEach { scheme ->
                    LayerRow(
                        icon = Icons.Rounded.Layers,
                        label = scheme.displayName,
                        isSelected = radarColorScheme == scheme,
                        onClick = { onRadarColorSchemeSelected(scheme) },
                        compact = true
                    )
                }
            }

            // BASE MAP
            SectionDivider()
            SectionLabel(stringResource(R.string.map_base_map))
            BaseMapStyle.entries.forEach { style ->
                LayerRow(
                    icon = when (style) {
                        BaseMapStyle.STREET -> Icons.Rounded.Map
                        BaseMapStyle.VOYAGER -> Icons.Rounded.Terrain
                        BaseMapStyle.DARK -> Icons.Rounded.DarkMode
                        BaseMapStyle.SATELLITE -> Icons.Rounded.SatelliteAlt
                    },
                    label = style.displayName,
                    isSelected = selectedBaseMap == style,
                    onClick = {
                        onBaseMapSelected(style)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun SectionDivider() {
    Spacer(modifier = Modifier.height(4.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun LayerRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    val rowShape = androidx.compose.foundation.shape.RoundedCornerShape(com.vayu.weather.ui.theme.SkyCastTokens.RadiusMd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(onClick = onClick)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else Color.Transparent
            )
            .padding(vertical = if (compact) 6.dp else 10.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(if (compact) 16.dp else 20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// === Expandable FAB Menu Item ===
@Composable
private fun MapFabItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 10.dp)
        )
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

// === Time Slider with Frame Thumbnails ===
@Composable
private fun RadarTimeSlider(
    overlayType: OverlayType,
    currentLabel: String,
    frameIndex: Int,
    frameCount: Int,
    onFrameSelected: (Int) -> Unit,
    onPreviousFrame: () -> Unit,
    onNextFrame: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    isAutoPlaying: Boolean,
    expanded: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)), elevation = CardDefaults.cardElevation(6.dp)) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            // Single row: play controls + timestamp + expand toggle
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousFrame, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous frame", modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(onClick = onToggleAutoPlay, modifier = Modifier.size(32.dp)) {
                    Icon(imageVector = if (isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                         contentDescription = if (isAutoPlaying) "Pause autoplay" else "Play autoplay",
                         modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onNextFrame, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next frame", modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(currentLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                     color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text("${(frameIndex + 1).coerceAtLeast(0)}/$frameCount",
                     style = MaterialTheme.typography.labelSmall,
                     color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                IconButton(onClick = onToggleExpanded, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            // Expandable slider
            AnimatedVisibility(visible = expanded) {
                Column {
                    Slider(
                        value = frameIndex.toFloat().coerceIn(0f, (frameCount - 1).coerceAtLeast(1).toFloat()),
                        onValueChange = { onFrameSelected(it.toInt()) },
                        valueRange = 0f..(frameCount - 1).coerceAtLeast(1).toFloat(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

// === Share Map Screenshot ===
private suspend fun shareMapScreenshot(
    context: Context,
    mapState: MapState,
    centerWeather: MapWeatherInfo?
) {
    withContext(Dispatchers.IO) {
        try {
            // Capture the activity window as bitmap
            val activity = context as? android.app.Activity
            val window = activity?.window
            val rootView = window?.decorView?.rootView
            if (rootView == null) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Unable to capture map", android.widget.Toast.LENGTH_SHORT).show()
                }
                return@withContext
            }

            // Wait a frame for rendering to complete
            kotlinx.coroutines.delay(100)
                // Create bitmap from root view
                var bitmap: android.graphics.Bitmap? = null
                try {
                    bitmap = android.graphics.Bitmap.createBitmap(
                        rootView.width.coerceAtLeast(1),
                        rootView.height.coerceAtLeast(1),
                        android.graphics.Bitmap.Config.ARGB_8888
                    )
                    val canvas = android.graphics.Canvas(bitmap)
                    withContext(Dispatchers.Main) { rootView.draw(canvas) }

                // Add weather watermark overlay at bottom
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.argb(180, 0, 0, 0)
                }
                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.WHITE
                    textSize = 36f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val subPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.argb(200, 255, 255, 255)
                    textSize = 24f
                }

                // Draw semi-transparent bar at bottom
                val barHeight = 120f
                canvas.drawRect(0f, (bitmap.height - barHeight), bitmap.width.toFloat(), bitmap.height.toFloat(), paint)

                // Draw weather info
                val temp = centerWeather?.temperature?.let { "${it.toInt()}°" } ?: ""
                val condition = centerWeather?.let { mapWeatherDescription(it.weatherCode, it.isDay) } ?: ""
                val pos = mapState.cameraPosition.center

                if (temp.isNotEmpty()) {
                    canvas.drawText("$temp  $condition", 24f, bitmap.height - 70f, textPaint)
                }
                canvas.drawText("📍 ${"%.1f".format(pos.latitude)}°, ${"%.1f".format(pos.longitude)}°", 24f, bitmap.height - 38f, subPaint)

                // Draw branding (guard the x so narrow captures keep the label on-canvas)
                val brandingX = (bitmap.width - 280f).coerceAtLeast(24f)
                canvas.drawText("SkyCast Weather", brandingX, bitmap.height - 38f, subPaint)

                // Save and share
                val file = java.io.File(context.cacheDir, "map_share.png")
                java.io.FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 90, out) }

                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareText = buildString {
                    append("🌤️ Weather at ${"%.1f".format(pos.latitude)}°, ${"%.1f".format(pos.longitude)}°")
                    if (temp.isNotEmpty()) append("\n🌡️ $temp — $condition")
                    if (centerWeather?.windSpeed != null) append("\n💨 Wind: ${centerWeather.windSpeed.toInt()} km/h")
                    if (centerWeather?.humidity != null) append("\n💧 Humidity: ${centerWeather.humidity.toInt()}%")
                    append("\n\n📍 Shared from SkyCast Weather")
                }
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(android.content.Intent.createChooser(intent, "Share Weather Map"))
                }
            } finally {
                bitmap?.recycle()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share map", e)
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(context, "Share failed: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
}
