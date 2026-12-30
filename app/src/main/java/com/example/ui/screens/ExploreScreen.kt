package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExploreFeedData
import com.example.data.Formatters
import com.example.data.NearbyAlert
import com.example.data.PreferenceFilter
import com.example.data.Property
import com.example.data.PropertyFilter
import com.example.data.UiState
import com.example.data.UserLocation
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.NearbyAlertsSheet
import com.example.ui.components.NearbyRadiusSheet
import com.example.ui.components.PropertyCard
import com.example.ui.components.baseraChipColors

@Composable
fun ExploreScreen(
    location: UserLocation,
    filter: PropertyFilter,
    feedState: UiState<ExploreFeedData>,
    nearbyAlerts: List<NearbyAlert>,
    unreadAlertCount: Int,
    alertsEnabled: Boolean,
    countHomesWithinRadius: (Int) -> Int,
    onUpdateFilter: ((PropertyFilter) -> PropertyFilter) -> Unit,
    onSetRadiusKm: (Int) -> Unit,
    onToggleAlerts: (Boolean) -> Unit,
    onAlertClick: (Property) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onResetFilters: () -> Unit,
    onRefreshLocation: () -> Unit,
    onPropertyClick: (Property) -> Unit,
    onSwitchToOwnerAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showRadiusSheet by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Editorial Top Location, Alerts & Search Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Discover nearby",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${location.locality}, ${location.city}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showAlertsSheet = true },
                        modifier = Modifier.testTag("explore_alerts_bell_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadAlertCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(if (unreadAlertCount > 9) "9+" else "$unreadAlertCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Nearby home alerts",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshLocation,
                        modifier = Modifier.testTag("refresh_location_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh current location",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    placeholder = { Text("Search area, city, or title") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filter.query.isNotEmpty()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("explore_search_input")
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (filter.activeFilterCount > 0) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        if (filter.activeFilterCount > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("open_filters_button")
                        .clickable { showFilterSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                if (filter.activeFilterCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text("${filter.activeFilterCount}")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Open filters",
                                tint = if (filter.activeFilterCount > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Radius Pill + Quick Tenant Preference Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = { showRadiusSheet = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Within ${filter.radiusKm} km") },
                    colors = baseraChipColors(),
                    modifier = Modifier.testTag("explore_radius_chip")
                )
                PreferenceFilter.entries.forEach { pref ->
                    FilterChip(
                        selected = filter.preference == pref,
                        onClick = { onUpdateFilter { it.copy(preference = pref) } },
                        label = { Text(pref.label) },
                        colors = baseraChipColors(),
                        modifier = Modifier.testTag("quick_pref_${pref.name.lowercase()}")
                    )
                }
                if (filter.minRent > PropertyFilter.DEFAULT_MIN_RENT || filter.maxRent < PropertyFilter.DEFAULT_MAX_RENT) {
                    FilterChip(
                        selected = true,
                        onClick = { showFilterSheet = true },
                        label = {
                            Text(
                                "${Formatters.formatInrCompact(filter.minRent.toLong())}–${Formatters.formatInrCompact(filter.maxRent.toLong())}"
                            )
                        },
                        colors = baseraChipColors()
                    )
                }
                if (filter.selectedBhk.isNotEmpty()) {
                    FilterChip(
                        selected = true,
                        onClick = { showFilterSheet = true },
                        label = {
                            Text(filter.selectedBhk.sorted().joinToString(", ") { Formatters.bhkChipLabel(it) })
                        },
                        colors = baseraChipColors()
                    )
                }
                if (filter.activeFilterCount > 0) {
                    TextButton(onClick = onResetFilters) {
                        Text("Clear")
                    }
                }
            }
        }

        // Strict-Radius Feed Body
        when (feedState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Column(modifier = Modifier.padding(16.dp)) {
                    ErrorBanner(message = feedState.message)
                }
            }
            is UiState.Success -> {
                val feed = feedState.data
                if (feed.items.isEmpty()) {
                    val hasOtherFilters = filter.preference != PreferenceFilter.ALL ||
                        filter.propertyType != null ||
                        filter.minRent > PropertyFilter.DEFAULT_MIN_RENT ||
                        filter.maxRent < PropertyFilter.DEFAULT_MAX_RENT ||
                        filter.selectedBhk.isNotEmpty() ||
                        filter.query.isNotBlank()
                    val suggestedKm = feed.suggestedRadiusKm
                    val nearestKm = feed.nearestOutsideKm

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EmptyStateView(
                            title = "No homes within ${filter.radiusKm} km",
                            subtitle = when {
                                nearestKm != null && suggestedKm != null ->
                                    "Nearest matching home is ${Formatters.formatDistance(nearestKm)}. Expand your radius to see it."
                                hasOtherFilters ->
                                    "Try adjusting your preference, rent range, BHK filter, or expanding your radius."
                                else ->
                                    "No rentals are posted inside ${filter.radiusKm} km yet. Expand your radius or list a home."
                            }
                        )
                        if (suggestedKm != null && suggestedKm > filter.radiusKm) {
                            Button(
                                onClick = { onSetRadiusKm(suggestedKm) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("expand_radius_suggested_button")
                            ) {
                                Text("Expand to $suggestedKm km")
                            }
                        } else if (filter.radiusKm < PropertyFilter.MAX_RADIUS_KM) {
                            val nextKm = (filter.radiusKm + 5).coerceAtMost(PropertyFilter.MAX_RADIUS_KM)
                            Button(
                                onClick = { onSetRadiusKm(nextKm) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("expand_radius_button")
                            ) {
                                Text("Expand radius to $nextKm km")
                            }
                        }
                        if (hasOtherFilters) {
                            OutlinedButton(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Reset filters")
                            }
                        } else if (nearestKm == null) {
                            OutlinedButton(
                                onClick = onSwitchToOwnerAdd,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("List a home in this area")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${feed.items.size} ${if (feed.items.size == 1) "home" else "homes"} within ${filter.radiusKm} km",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Adjust radius",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { showRadiusSheet = true }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                        items(feed.items, key = { it.property.id }) { entry ->
                            PropertyCard(
                                property = entry.property,
                                distanceKm = entry.distanceKm,
                                onClick = { onPropertyClick(entry.property) }
                            )
                        }
                        if (feed.suggestedRadiusKm != null && feed.suggestedRadiusKm > filter.radiusKm) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "More homes from ${Formatters.formatDistance(feed.nearestOutsideKm ?: 0.0)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Start
                                        )
                                        TextButton(onClick = { onSetRadiusKm(feed.suggestedRadiusKm) }) {
                                            Text("Expand to ${feed.suggestedRadiusKm} km")
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            currentFilter = filter,
            onApply = { newFilter -> onUpdateFilter { newFilter } },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showRadiusSheet) {
        NearbyRadiusSheet(
            currentRadiusKm = filter.radiusKm,
            matchingCountForRadius = countHomesWithinRadius,
            alertsEnabled = alertsEnabled,
            onApplyRadius = onSetRadiusKm,
            onToggleAlerts = onToggleAlerts,
            onDismiss = { showRadiusSheet = false }
        )
    }

    if (showAlertsSheet) {
        NearbyAlertsSheet(
            radiusKm = filter.radiusKm,
            alerts = nearbyAlerts,
            onAlertClick = onAlertClick,
            onMarkAllRead = onMarkAllAlertsRead,
            onOpenRadiusPicker = { showRadiusSheet = true },
            onDismiss = { showAlertsSheet = false }
        )
    }
}
