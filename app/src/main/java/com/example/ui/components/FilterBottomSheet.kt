package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.PreferenceFilter
import com.example.data.PropertyFilter
import com.example.data.PropertyType
import com.example.data.SortOption
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    currentFilter: PropertyFilter,
    onApply: (PropertyFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }
    var rentRange by remember(currentFilter) {
        mutableStateOf(
            currentFilter.minRent.toFloat()..currentFilter.maxRent.toFloat()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter Homes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        draft = PropertyFilter(query = currentFilter.query)
                        rentRange = PropertyFilter.DEFAULT_MIN_RENT.toFloat()..PropertyFilter.DEFAULT_MAX_RENT.toFloat()
                    },
                    modifier = Modifier.testTag("filter_reset_button")
                ) {
                    Text("Reset all")
                }
            }

            // Search Radius (1-25 km)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Search radius",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Within ${draft.radiusKm} km",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                androidx.compose.material3.Slider(
                    value = draft.radiusKm.toFloat(),
                    onValueChange = { value ->
                        draft = draft.copy(
                            radiusKm = value.roundToInt()
                                .coerceIn(PropertyFilter.MIN_RADIUS_KM, PropertyFilter.MAX_RADIUS_KM)
                        )
                    },
                    valueRange = PropertyFilter.MIN_RADIUS_KM.toFloat()..PropertyFilter.MAX_RADIUS_KM.toFloat(),
                    steps = PropertyFilter.MAX_RADIUS_KM - PropertyFilter.MIN_RADIUS_KM - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("filter_radius_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Tenant Preference
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tenant preference",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreferenceFilter.entries.forEach { pref ->
                        FilterChip(
                            selected = draft.preference == pref,
                            onClick = { draft = draft.copy(preference = pref) },
                            label = { Text(pref.label) },
                            colors = baseraChipColors(),
                            modifier = Modifier.testTag("filter_pref_${pref.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Price Range (INR)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Monthly rent (INR)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    val maxLabel = if (rentRange.endInclusive.roundToInt() >= PropertyFilter.DEFAULT_MAX_RENT) {
                        "${Formatters.formatInrCompact(rentRange.endInclusive.roundToInt().toLong())}+"
                    } else {
                        Formatters.formatInrCompact(rentRange.endInclusive.roundToInt().toLong())
                    }
                    Text(
                        text = "${Formatters.formatInrCompact(rentRange.start.roundToInt().toLong())} – $maxLabel",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                RangeSlider(
                    value = rentRange,
                    onValueChange = { newRange ->
                        val minVal = ((newRange.start / 1000f).roundToInt() * 1000)
                            .coerceIn(PropertyFilter.DEFAULT_MIN_RENT, PropertyFilter.DEFAULT_MAX_RENT - 2000)
                        val maxVal = ((newRange.endInclusive / 1000f).roundToInt() * 1000)
                            .coerceIn(minVal + 2000, PropertyFilter.DEFAULT_MAX_RENT)
                        rentRange = minVal.toFloat()..maxVal.toFloat()
                    },
                    valueRange = PropertyFilter.DEFAULT_MIN_RENT.toFloat()..PropertyFilter.DEFAULT_MAX_RENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("filter_rent_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Number of Bedrooms (BHK)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bedrooms (BHK)",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 1, 2, 3, 4).forEach { bhk ->
                        val selected = bhk in draft.selectedBhk
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) draft.selectedBhk - bhk else draft.selectedBhk + bhk
                                draft = draft.copy(selectedBhk = next)
                            },
                            label = { Text(Formatters.bhkChipLabel(bhk)) },
                            colors = baseraChipColors(),
                            modifier = Modifier.testTag("filter_bhk_$bhk")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Property Type
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Property type",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = draft.propertyType == null,
                        onClick = { draft = draft.copy(propertyType = null) },
                        label = { Text("All types") },
                        colors = baseraChipColors()
                    )
                    PropertyType.entries.forEach { type ->
                        FilterChip(
                            selected = draft.propertyType == type,
                            onClick = { draft = draft.copy(propertyType = type) },
                            label = { Text(type.label) },
                            colors = baseraChipColors(),
                            modifier = Modifier.testTag("filter_type_${type.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Sort order
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sort by",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SortOption.entries.forEach { sort ->
                        FilterChip(
                            selected = draft.sortOption == sort,
                            onClick = { draft = draft.copy(sortOption = sort) },
                            label = { Text(sort.label) },
                            colors = baseraChipColors()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onApply(
                        draft.copy(
                            minRent = rentRange.start.roundToInt(),
                            maxRent = rentRange.endInclusive.roundToInt()
                        )
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("filter_apply_button")
            ) {
                Text(
                    text = "Show matching homes",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun baseraChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
)
