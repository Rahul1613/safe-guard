package com.safeguard.app.ui.nearby

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.safeguard.app.R
import com.safeguard.app.domain.model.NearbyPlace
import com.safeguard.app.domain.model.PlaceCategory
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyHelpScreen(
    viewModel: NearbyHelpViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nearby_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadNearbyHelp(forceRefresh = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaceCategory.values().forEach { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { viewModel.onCategorySelected(category) },
                        label = {
                            Text(
                                when (category) {
                                    PlaceCategory.ALL -> stringResource(R.string.category_all)
                                    PlaceCategory.POLICE -> stringResource(R.string.category_police)
                                    PlaceCategory.HOSPITAL -> stringResource(R.string.category_hospitals)
                                    PlaceCategory.PHARMACY -> stringResource(R.string.category_pharmacies)
                                }
                            )
                        }
                    )
                }
            }

            if (uiState.isLoading && uiState.places.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RedPrimary)
                }
            } else if (uiState.errorMessage != null && uiState.places.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = uiState.errorMessage ?: "Error",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.loadNearbyHelp(forceRefresh = true) }) {
                            Text(stringResource(R.string.retry_button))
                        }
                    }
                }
            } else {
                // OpenStreetMap MapView (35% height)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    OsmMapView(
                        userLat = uiState.userLocation?.latitude ?: 19.0760,
                        userLon = uiState.userLocation?.longitude ?: 72.8777,
                        places = uiState.places
                    )
                }

                // List of Nearby Places
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.places, key = { it.id }) { place ->
                        NearbyPlaceItem(
                            place = place,
                            onCall = { phone -> dialPhoneNumber(context, phone) },
                            onNavigate = { lat, lon -> openMapDirections(context, lat, lon) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OsmMapView(
    userLat: Double,
    userLon: Double,
    places: List<NearbyPlace>
) {
    val context = LocalContext.current
    val mapView = remember {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.5)
            val center = OsmGeoPoint(userLat, userLon)
            controller.setCenter(center)
        }
    }

    DisposableEffect(mapView) {
        onDispose {
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize(),
        update = { map ->
            map.overlays.clear()

            // User marker
            val userMarker = Marker(map).apply {
                position = OsmGeoPoint(userLat, userLon)
                title = "My Location"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(userMarker)

            // Places markers
            places.forEach { place ->
                val marker = Marker(map).apply {
                    position = OsmGeoPoint(place.latitude, place.longitude)
                    title = place.name
                    snippet = "${place.getFormattedDistance()} • ${place.address ?: ""}"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                map.overlays.add(marker)
            }

            map.invalidate()
        }
    )
}

@Composable
private fun NearbyPlaceItem(
    place: NearbyPlace,
    onCall: (String) -> Unit,
    onNavigate: (Double, Double) -> Unit
) {
    val (icon, iconBg, iconColor) = when (place.type) {
        PlaceCategory.POLICE -> Triple(Icons.Default.Security, Color(0xFFE3F2FD), Color(0xFF1976D2))
        PlaceCategory.HOSPITAL -> Triple(Icons.Default.LocalHospital, Color(0xFFFFEBEE), RedPrimary)
        PlaceCategory.PHARMACY -> Triple(Icons.Default.LocalPharmacy, Color(0xFFE8F5E9), SafeGreen)
        PlaceCategory.ALL -> Triple(Icons.Default.LocationOn, Color(0xFFF5F5F5), Color.DarkGray)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${place.getFormattedDistance()}${if (place.address != null) " • ${place.address}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (!place.phone.isNullOrBlank()) {
                IconButton(onClick = { onCall(place.phone) }) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Call",
                        tint = SafeGreen
                    )
                }
            }

            IconButton(onClick = { onNavigate(place.latitude, place.longitude) }) {
                Icon(
                    imageVector = Icons.Default.Directions,
                    contentDescription = "Navigate",
                    tint = Color(0xFF1976D2)
                )
            }
        }
    }
}

private fun dialPhoneNumber(context: Context, number: String) {
    val clean = number.replace(" ", "").replace("-", "")
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openMapDirections(context: Context, lat: Double, lon: Double) {
    val uri = Uri.parse("https://maps.google.com/?q=$lat,$lon")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
