package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.SponsoredBannerAd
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
        // Minimal Location, Search & Filter Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onRefreshLocation() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = location.locality,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = location.city,
                            style = MaterialTheme.typography.labelSmall,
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
                                contentDescription = "Alerts",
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
                            contentDescription = "Refresh location",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Filled tonal search bar + circular filter trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    TextField(
                        value = filter.query,
                        onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                        placeholder = {
                            Text(
                                "Search area or home",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (filter.query.isNotEmpty()) {
                                IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (filter.activeFilterCount > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("open_filters_button")
                        .clickable { showFilterSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                if (filter.activeFilterCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.onPrimary,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text("${filter.activeFilterCount}")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Filters",
                                tint = if (filter.activeFilterCount > 0) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Minimal Filter Strip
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
                    label = { Text("${filter.radiusKm} km") },
                    colors = baseraChipColors(),
                    border = null,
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
                        Text("Reset")
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Feed Body
        when (feedState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp
                    )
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
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EmptyStateView(
                            title = "No homes within ${filter.radiusKm} km",
                            subtitle = when {
                                nearestKm != null -> "Nearest match is ${Formatters.formatDistance(nearestKm)} away."
                                hasOtherFilters -> "Try adjusting filters or radius."
                                else -> "No listings nearby yet."
                            }
                        )
                        if (suggestedKm != null && suggestedKm > filter.radiusKm) {
                            Button(
                                onClick = { onSetRadiusKm(suggestedKm) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("expand_radius_suggested_button")
                            ) {
                                Text("Expand to $suggestedKm km")
                            }
                        } else if (filter.radiusKm < PropertyFilter.MAX_RADIUS_KM) {
                            val nextKm = (filter.radiusKm + 5).coerceAtMost(PropertyFilter.MAX_RADIUS_KM)
                            Button(
                                onClick = { onSetRadiusKm(nextKm) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("expand_radius_button")
                            ) {
                                Text("Expand to $nextKm km")
                            }
                        }
                        if (hasOtherFilters) {
                            OutlinedButton(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Reset filters")
                            }
                        } else if (nearestKm == null) {
                            OutlinedButton(
                                onClick = onSwitchToOwnerAdd,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("List a home")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${feed.items.size} ${if (feed.items.size == 1) "home" else "homes"} · ${filter.radiusKm} km",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Radius",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { showRadiusSheet = true }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                        itemsIndexed(feed.items, key = { _, entry -> entry.property.id }) { index, entry ->
                            PropertyCard(
                                property = entry.property,
                                distanceKm = entry.distanceKm,
                                onClick = { onPropertyClick(entry.property) }
                            )
                            if (index == 1 || (feed.items.size == 1 && index == 0)) {
                                SponsoredBannerAd(
                                    topSpacing = 20.dp,
                                    testTag = "explore_sponsored_banner"
                                )
                            }
                        }
                        if (feed.suggestedRadiusKm != null && feed.suggestedRadiusKm > filter.radiusKm) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "More from ${Formatters.formatDistance(feed.nearestOutsideKm ?: 0.0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = { onSetRadiusKm(feed.suggestedRadiusKm) }) {
                                        Text("Expand to ${feed.suggestedRadiusKm} km")
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(12.dp)) }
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
