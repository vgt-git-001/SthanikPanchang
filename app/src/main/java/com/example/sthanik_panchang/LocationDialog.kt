package com.example.sthanik_panchang

import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.sthanik_panchang.model.LocationData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenLocationDialog(
    viewModel: PanchangViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val prefs = uiState.preferences
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var isSearchingInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            focusRequester.requestFocus()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            topBar = {
                if (isSearching) {
                    LocationSearchBar(
                        focusRequester = focusRequester,
                        onSearch = { query ->
                            if (query.isNotBlank()) {
                                isSearchingInProgress = true
                                searchError = null
                                scope.launch {
                                    val loc = searchLocation(context, query)
                                    if (loc != null) {
                                        viewModel.saveLocation(loc)
                                        isSearching = false
                                        isSearchingInProgress = false
                                    } else {
                                        searchError = "Location not found"
                                        isSearchingInProgress = false
                                    }
                                }
                            }
                        },
                        onClose = { isSearching = false; searchError = null }
                    )
                } else {
                    TopAppBar(
                        title = { Text("Manage Locations") },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                if (!isSearching) {
                    ExtendedFloatingActionButton(
                        onClick = { isSearching = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Add Location") }
                    )
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
                Column {
                    if (isSearchingInProgress) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (searchError != null) {
                        Text(
                            text = searchError!!,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    LocationListContent(
                        currentLocation = uiState.location,
                        savedLocations = prefs.savedLocations,
                        homeLocationId = prefs.homeLocationId,
                        selectedLocationId = prefs.selectedLocationId ?: "current",
                        onLocationSelected = { viewModel.selectLocation(it) },
                        onSetHome = { viewModel.setHomeLocation(it) },
                        onRefreshGps = { viewModel.fetchLocationAndCalculate() },
                        onDeleteLocation = { viewModel.deleteLocation(it) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSearchBar(
    focusRequester: FocusRequester,
    onSearch: (String) -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    TopAppBar(
        title = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search city...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .focusRequester(focusRequester),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }
    )
}

@Composable
fun LocationListContent(
    modifier: Modifier = Modifier,
    currentLocation: LocationData?,
    savedLocations: List<LocationData>,
    homeLocationId: String,
    selectedLocationId: String,
    onLocationSelected: (String) -> Unit,
    onSetHome: (String) -> Unit,
    onRefreshGps: () -> Unit,
    onDeleteLocation: (String) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Current Location Item
        item {
            LocationItem(
                locationName = "Current Location",
                locationDetails = "Using GPS",
                icon = Icons.Default.MyLocation,
                isSelected = selectedLocationId == "current",
                isHome = homeLocationId == "current",
                onClick = { onLocationSelected("current") },
                onSetHome = { onSetHome("current") },
                trailingContent = {
                    IconButton(onClick = onRefreshGps) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh GPS")
                    }
                }
            )
        }

        if (savedLocations.isNotEmpty()) {
            item {
                Text(
                    "Saved Locations",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
            }

            items(savedLocations) { location ->
                LocationItem(
                    locationName = location.name ?: "Unnamed Location",
                    locationDetails = null, // Removed lat/long as requested
                    icon = Icons.Default.Bookmark,
                    isSelected = selectedLocationId == location.name,
                    isHome = homeLocationId == (location.name ?: ""),
                    onClick = { onLocationSelected(location.name!!) },
                    onSetHome = { onSetHome(location.name!!) },
                    onDelete = { onDeleteLocation(location.name!!) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationItem(
    locationName: String,
    locationDetails: String? = null,
    icon: ImageVector,
    isSelected: Boolean,
    isHome: Boolean,
    onClick: () -> Unit,
    onSetHome: () -> Unit,
    onDelete: (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val cardColors = if (isSelected) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    } else {
        CardDefaults.outlinedCardColors()
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = cardColors,
        border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        ListItem(
            headlineContent = { Text(locationName) },
            supportingContent = locationDetails?.let { { Text(it) } },
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconToggleButton(
                        checked = isHome,
                        onCheckedChange = { if (it) onSetHome() }
                    ) {
                        if (isHome) {
                            Icon(Icons.Filled.Home, contentDescription = "Set as Home", tint = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(Icons.Outlined.Home, contentDescription = "Set as Home")
                        }
                    }
                    if (trailingContent != null) {
                        trailingContent()
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

suspend fun searchLocation(context: Context, query: String): LocationData? = withContext(Dispatchers.IO) {
    try {
        val geocoder = Geocoder(context)
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(query, 1)
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(query, 1)
        }
        
        addresses?.firstOrNull()?.let { addr ->
            LocationData(
                latitude = addr.latitude,
                longitude = addr.longitude,
                name = addr.locality ?: addr.subAdminArea ?: addr.featureName ?: query,
                timezoneId = if (addr.countryCode == "IN") "Asia/Kolkata" else "UTC"
            )
        }
    } catch (e: Exception) {
        null
    }
}
