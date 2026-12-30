package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CompressedPhotoResult
import com.example.data.Formatters
import com.example.data.ImageCompressionHelper
import com.example.data.Property
import com.example.data.PropertyDraft
import com.example.data.PropertyType
import com.example.data.TenantPreference
import com.example.data.UserLocation
import com.example.ui.components.Base64PropertyImage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.baseraChipColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditListingScreen(
    editingProperty: Property?,
    currentLocation: UserLocation?,
    onBack: () -> Unit,
    onSave: suspend (draft: PropertyDraft, replacePhotos: Boolean) -> Result<Unit>
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(editingProperty?.title ?: "") }
    var description by remember { mutableStateOf(editingProperty?.description ?: "") }
    var propertyType by remember { mutableStateOf(editingProperty?.parsedType ?: PropertyType.APARTMENT) }
    var bhk by remember { mutableIntStateOf(editingProperty?.bhk?.toInt() ?: 2) }
    var sizeSqFt by remember { mutableStateOf(editingProperty?.sizeSqFt?.toString() ?: "") }
    var rentInr by remember { mutableStateOf(editingProperty?.rentInr?.toString() ?: "") }
    var depositInr by remember { mutableStateOf(editingProperty?.depositInr?.toString() ?: "") }
    var preference by remember { mutableStateOf(editingProperty?.parsedPreference ?: TenantPreference.BOTH) }
    var locality by remember { mutableStateOf(editingProperty?.locality ?: currentLocation?.locality ?: "") }
    var city by remember { mutableStateOf(editingProperty?.city ?: currentLocation?.city ?: "") }
    var address by remember { mutableStateOf(editingProperty?.address ?: currentLocation?.fullAddress ?: "") }
    var lat by remember { mutableStateOf(editingProperty?.latitude ?: currentLocation?.latitude ?: 0.0) }
    var lon by remember { mutableStateOf(editingProperty?.longitude ?: currentLocation?.longitude ?: 0.0) }
    var available by remember { mutableStateOf(editingProperty?.available ?: true) }

    var selectedPhotos by remember { mutableStateOf<List<CompressedPhotoResult>>(emptyList()) }
    var replacePhotos by remember { mutableStateOf(editingProperty == null) }
    var isCompressing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isCompressing = true
            errorMessage = null
            val compressed = mutableListOf<CompressedPhotoResult>()
            uris.take(4).forEach { uri ->
                ImageCompressionHelper.compressUri(context, uri)
                    .onSuccess { compressed.add(it) }
            }
            if (compressed.isNotEmpty()) {
                selectedPhotos = compressed
                replacePhotos = true
            } else {
                errorMessage = "Could not process selected photo(s). Please try another image."
            }
            isCompressing = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopAppBar(
            title = {
                Text(
                    text = if (editingProperty == null) "List a Home" else "Edit Listing",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Photo Picker Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Photos (up to 4)", style = MaterialTheme.typography.titleMedium)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(1f)
                                .testTag("pick_photos_button")
                                .clickable(enabled = !isCompressing) {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isCompressing) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = "Select photos",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (selectedPhotos.isEmpty()) "Add photos" else "Replace",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (selectedPhotos.isNotEmpty()) {
                        itemsIndexed(selectedPhotos) { index, item ->
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .aspectRatio(1f)
                            ) {
                                Base64PropertyImage(
                                    base64 = item.coverBase64,
                                    contentDescription = "Selected photo ${index + 1}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                IconButton(
                                    onClick = {
                                        selectedPhotos = selectedPhotos.toMutableList().also { it.removeAt(index) }
                                    },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(color = Color.Black.copy(alpha = 0.65f), shape = CircleShape) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove photo",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (editingProperty?.coverPhotoBase64 != null) {
                        item {
                            Base64PropertyImage(
                                base64 = editingProperty.coverPhotoBase64,
                                contentDescription = "Existing cover photo",
                                modifier = Modifier
                                    .width(104.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }
                }
                Text(
                    text = "Photos are securely compressed before uploading.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120); errorMessage = null },
                label = { Text("Listing title") },
                placeholder = { Text("e.g., Bright 2 BHK near Metro Station") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_title_input")
            )

            // Property Type
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Property type", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertyType.entries.forEach { type ->
                        FilterChip(
                            selected = propertyType == type,
                            onClick = {
                                propertyType = type
                                if (type == PropertyType.ROOM) bhk = 0
                            },
                            label = { Text(type.label) },
                            colors = baseraChipColors()
                        )
                    }
                }
            }

            // Tenant Preference (Bachelors / Family / Both)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Available for", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TenantPreference.entries.forEach { pref ->
                        FilterChip(
                            selected = preference == pref,
                            onClick = { preference = pref },
                            label = { Text(pref.label) },
                            colors = baseraChipColors(),
                            modifier = Modifier.testTag("listing_pref_${pref.name.lowercase()}")
                        )
                    }
                }
            }

            // BHK Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bedrooms", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 1, 2, 3, 4).forEach { count ->
                        FilterChip(
                            selected = bhk == count,
                            onClick = { bhk = count },
                            label = { Text(Formatters.bhkChipLabel(count)) },
                            colors = baseraChipColors()
                        )
                    }
                }
            }

            // Size & Rent
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = sizeSqFt,
                    onValueChange = { sizeSqFt = it.filter { c -> c.isDigit() }.take(5); errorMessage = null },
                    label = { Text("Size (sq ft)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("listing_size_input")
                )
                OutlinedTextField(
                    value = rentInr,
                    onValueChange = { rentInr = it.filter { c -> c.isDigit() }.take(7); errorMessage = null },
                    label = { Text("Rent / month") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("listing_rent_input")
                )
            }

            OutlinedTextField(
                value = depositInr,
                onValueChange = { depositInr = it.filter { c -> c.isDigit() }.take(8); errorMessage = null },
                label = { Text("Security deposit") },
                prefix = { Text("₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Location Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Location", style = MaterialTheme.typography.titleMedium)
                if (currentLocation != null) {
                    OutlinedButton(
                        onClick = {
                            lat = currentLocation.latitude
                            lon = currentLocation.longitude
                            locality = currentLocation.locality
                            city = currentLocation.city
                            address = currentLocation.fullAddress
                        },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Use GPS", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = locality,
                    onValueChange = { locality = it.take(120); errorMessage = null },
                    label = { Text("Locality / Area") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it.take(80); errorMessage = null },
                    label = { Text("City") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it.take(300); errorMessage = null },
                label = { Text("Full address") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(2000); errorMessage = null },
                label = { Text("Description & amenities") },
                placeholder = { Text("Mention furnishing, parking, water supply, nearby metro, rules...") },
                minLines = 3,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_description_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Available for rent now", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Turn off if already rented or temporarily unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = available, onCheckedChange = { available = it })
            }

            errorMessage?.let { ErrorBanner(message = it) }

            Button(
                onClick = {
                    val size = sizeSqFt.toIntOrNull() ?: 0
                    val rent = rentInr.toIntOrNull() ?: 0
                    val deposit = depositInr.toIntOrNull() ?: 0
                    when {
                        title.trim().length < 3 -> errorMessage = "Title must be at least 3 characters."
                        size < 50 -> errorMessage = "Enter a valid carpet area (at least 50 sq ft)."
                        rent < 500 -> errorMessage = "Enter a valid monthly rent (at least ₹500)."
                        locality.trim().length < 2 -> errorMessage = "Enter the locality or neighborhood."
                        city.trim().length < 2 -> errorMessage = "Enter the city name."
                        address.trim().length < 5 -> errorMessage = "Enter a complete street address."
                        description.trim().length < 10 -> errorMessage = "Write at least 10 characters in the description."
                        else -> {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val draft = PropertyDraft(
                                    title = title,
                                    description = description,
                                    propertyType = propertyType,
                                    bhk = bhk,
                                    sizeSqFt = size,
                                    rentInr = rent,
                                    depositInr = deposit,
                                    tenantPreference = preference,
                                    locality = locality,
                                    city = city,
                                    address = address,
                                    latitude = lat,
                                    longitude = lon,
                                    available = available,
                                    photos = selectedPhotos
                                )
                                val result = onSave(draft, replacePhotos)
                                result.onSuccess { onBack() }
                                    .onFailure { errorMessage = it.message ?: "Failed to save listing." }
                                isSaving = false
                            }
                        }
                    }
                },
                enabled = !isSaving && !isCompressing,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_listing_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(if (editingProperty == null) "Publish listing" else "Save changes")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
