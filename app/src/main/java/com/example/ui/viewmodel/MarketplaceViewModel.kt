package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Booking
import com.example.data.BookingRepository
import com.example.data.BookingStatus
import com.example.data.ChatMessage
import com.example.data.ChatRepository
import com.example.data.ChatThread
import com.example.data.ExploreFeedData
import com.example.data.Formatters
import com.example.data.NearbyAlert
import com.example.data.NearbyPreferences
import com.example.data.NearbyPrefsSnapshot
import com.example.data.Property
import com.example.data.PropertyDraft
import com.example.data.PropertyFilter
import com.example.data.PropertyRepository
import com.example.data.SortOption
import com.example.data.UiState
import com.example.data.UserLocation
import com.example.data.UserProfile
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.ceil

data class PropertyWithDistance(
    val property: Property,
    val distanceKm: Double
)

@OptIn(ExperimentalCoroutinesApi::class)
class MarketplaceViewModel(
    private val uid: String,
    private val propertyRepository: PropertyRepository,
    private val bookingRepository: BookingRepository,
    private val chatRepository: ChatRepository,
    private val nearbyPreferences: NearbyPreferences
) : ViewModel() {

    private val _filter = MutableStateFlow(PropertyFilter())
    val filter: StateFlow<PropertyFilter> = _filter.asStateFlow()

    private val _userLocation = MutableStateFlow<UserLocation?>(null)
    private val _activeChatId = MutableStateFlow<String?>(null)

    val nearbyPrefs: StateFlow<NearbyPrefsSnapshot> = nearbyPreferences.snapshotFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, NearbyPrefsSnapshot())

    init {
        viewModelScope.launch {
            var initializedRadius = false
            nearbyPreferences.snapshotFlow.collect { prefs ->
                if (!initializedRadius) {
                    initializedRadius = true
                    _filter.value = _filter.value.copy(radiusKm = prefs.radiusKm)
                }
            }
        }
    }

    val availablePropertiesState: StateFlow<UiState<List<Property>>> =
        propertyRepository.observeAvailableProperties()
            .map<List<Property>, UiState<List<Property>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapToError(error, "Could not load nearby homes.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ownerPropertiesState: StateFlow<UiState<List<Property>>> =
        propertyRepository.observeOwnerProperties(uid)
            .map<List<Property>, UiState<List<Property>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapToError(error, "Could not load your listings.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val exploreFeedState: StateFlow<UiState<ExploreFeedData>> =
        combine(availablePropertiesState, _filter, _userLocation) { propState, activeFilter, loc ->
            when (propState) {
                UiState.Loading -> UiState.Loading
                is UiState.Error -> propState
                is UiState.Success -> {
                    val q = activeFilter.query.trim().lowercase()
                    val allWithDist = propState.data.map { p ->
                        val dist = if (loc != null) {
                            Formatters.distanceKm(loc.latitude, loc.longitude, p.latitude, p.longitude)
                        } else {
                            Double.MAX_VALUE
                        }
                        PropertyWithDistance(p, dist)
                    }

                    val matchesNonRadius = allWithDist.filter { entry ->
                        val p = entry.property
                        p.matchesPreferenceFilter(activeFilter.preference) &&
                            (activeFilter.propertyType == null || p.parsedType == activeFilter.propertyType) &&
                            p.rentInr >= activeFilter.minRent &&
                            (activeFilter.maxRent >= PropertyFilter.DEFAULT_MAX_RENT || p.rentInr <= activeFilter.maxRent) &&
                            (activeFilter.selectedBhk.isEmpty() || bhkBucket(p.bhk) in activeFilter.selectedBhk) &&
                            (q.isEmpty() ||
                                p.title.lowercase().contains(q) ||
                                p.locality.lowercase().contains(q) ||
                                p.city.lowercase().contains(q) ||
                                p.address.lowercase().contains(q))
                    }

                    val radiusLimit = activeFilter.radiusKm.toDouble()
                    val insideRadius = matchesNonRadius.filter { it.distanceKm <= radiusLimit }
                    val totalInRadiusCount = allWithDist.count { it.distanceKm <= radiusLimit }

                    val nearestOutside = matchesNonRadius
                        .filter { it.distanceKm > radiusLimit && it.distanceKm < 1000.0 }
                        .minOfOrNull { it.distanceKm }

                    val suggestedRadius = nearestOutside?.let { km ->
                        val needed = ceil(km).toInt()
                        listOf(10, 15, 20, 25).firstOrNull { it >= needed } ?: 25
                    }

                    val sorted = when (activeFilter.sortOption) {
                        SortOption.NEAREST -> insideRadius.sortedWith(
                            compareBy<PropertyWithDistance> { it.distanceKm }
                                .thenByDescending { it.property.createdAt?.seconds ?: 0L }
                        )
                        SortOption.RENT_LOW -> insideRadius.sortedBy { it.property.rentInr }
                        SortOption.RENT_HIGH -> insideRadius.sortedByDescending { it.property.rentInr }
                        SortOption.NEWEST -> insideRadius.sortedByDescending { it.property.createdAt?.seconds ?: 0L }
                    }

                    UiState.Success(
                        ExploreFeedData(
                            items = sorted,
                            nearestOutsideKm = nearestOutside,
                            suggestedRadiusKm = suggestedRadius,
                            totalInRadiusCount = totalInRadiusCount
                        )
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val nearbyAlerts: StateFlow<List<NearbyAlert>> =
        combine(availablePropertiesState, _userLocation, _filter, nearbyPrefs) { propState, loc, activeFilter, prefs ->
            if (propState !is UiState.Success || loc == null) {
                emptyList()
            } else {
                val limit = activeFilter.radiusKm.toDouble()
                propState.data
                    .asSequence()
                    .filter { it.ownerId != uid }
                    .map { p -> p to Formatters.distanceKm(loc.latitude, loc.longitude, p.latitude, p.longitude) }
                    .filter { (_, d) -> d <= limit }
                    .sortedBy { (_, d) -> d }
                    .map { (p, d) ->
                        NearbyAlert(
                            property = p,
                            distanceKm = d,
                            isRead = p.id in prefs.readAlertIds
                        )
                    }
                    .toList()
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unreadAlertCount: StateFlow<Int> = nearbyAlerts
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val tenantBookingsState: StateFlow<UiState<List<Booking>>> =
        bookingRepository.observeTenantBookings(uid)
            .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapToError(error, "Could not load your visit bookings.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ownerBookingsState: StateFlow<UiState<List<Booking>>> =
        bookingRepository.observeOwnerBookings(uid)
            .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapToError(error, "Could not load visit requests.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        chatRepository.observeChats(uid)
            .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapToError(error, "Could not load your messages.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(chatId, uid)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error -> emit(unwrapToError(error, "Could not load chat history.")) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedPropertyPhotos = MutableStateFlow<List<String>>(emptyList())
    val selectedPropertyPhotos: StateFlow<List<String>> = _selectedPropertyPhotos.asStateFlow()

    private val _isLoadingPhotos = MutableStateFlow(false)
    val isLoadingPhotos: StateFlow<Boolean> = _isLoadingPhotos.asStateFlow()

    fun updateUserLocation(location: UserLocation?) {
        _userLocation.value = location
    }

    fun updateFilter(transform: (PropertyFilter) -> PropertyFilter) {
        val next = transform(_filter.value)
        val oldRadius = _filter.value.radiusKm
        _filter.value = next
        if (next.radiusKm != oldRadius) {
            viewModelScope.launch { nearbyPreferences.setRadiusKm(next.radiusKm) }
        }
    }

    fun setRadiusKm(km: Int) {
        val clamped = km.coerceIn(PropertyFilter.MIN_RADIUS_KM, PropertyFilter.MAX_RADIUS_KM)
        _filter.value = _filter.value.copy(radiusKm = clamped)
        viewModelScope.launch { nearbyPreferences.setRadiusKm(clamped) }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { nearbyPreferences.setAlertsEnabled(enabled) }
    }

    fun markAlertRead(propertyId: String) {
        viewModelScope.launch { nearbyPreferences.markRead(setOf(propertyId)) }
    }

    fun markAllAlertsRead() {
        val ids = nearbyAlerts.value.map { it.property.id }.toSet()
        viewModelScope.launch { nearbyPreferences.markRead(ids) }
    }

    fun recordNotifiedProperties(ids: Set<String>) {
        viewModelScope.launch { nearbyPreferences.markNotified(ids) }
    }

    fun countHomesWithinRadius(radiusKm: Int): Int {
        val loc = _userLocation.value ?: return 0
        val props = (availablePropertiesState.value as? UiState.Success)?.data ?: return 0
        val limit = radiusKm.toDouble()
        return props.count { Formatters.distanceKm(loc.latitude, loc.longitude, it.latitude, it.longitude) <= limit }
    }

    fun resetFilters() {
        _filter.value = PropertyFilter(query = _filter.value.query, radiusKm = _filter.value.radiusKm)
    }

    fun resetAllIncludingRadius() {
        _filter.value = PropertyFilter(query = _filter.value.query)
        viewModelScope.launch { nearbyPreferences.setRadiusKm(PropertyFilter.DEFAULT_RADIUS_KM) }
    }

    fun loadPhotosForProperty(property: Property) {
        _selectedPropertyPhotos.value = listOfNotNull(property.coverPhotoBase64?.takeIf { it.isNotBlank() })
        if (property.photoCount <= 0L) return
        viewModelScope.launch {
            _isLoadingPhotos.value = true
            propertyRepository.fetchPropertyPhotos(property.id, property.photoCount.toInt())
                .onSuccess { list ->
                    if (list.isNotEmpty()) {
                        _selectedPropertyPhotos.value = list
                    }
                }
            _isLoadingPhotos.value = false
        }
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    suspend fun createProperty(owner: UserProfile, draft: PropertyDraft): Result<String> =
        propertyRepository.createProperty(owner, draft)

    suspend fun updateProperty(
        propertyId: String,
        owner: UserProfile,
        draft: PropertyDraft,
        previousPhotoCount: Int,
        replacePhotos: Boolean
    ): Result<Unit> =
        propertyRepository.updateProperty(propertyId, owner, draft, previousPhotoCount, replacePhotos)

    suspend fun toggleAvailability(propertyId: String, available: Boolean): Result<Unit> =
        propertyRepository.toggleAvailability(propertyId, available)

    suspend fun deleteProperty(propertyId: String, photoCount: Int): Result<Unit> =
        propertyRepository.deleteProperty(propertyId, photoCount)

    suspend fun bookVisit(
        property: Property,
        tenant: UserProfile,
        visitDateIso: String,
        timeSlot: String,
        note: String
    ): Result<String> =
        bookingRepository.createBooking(property, tenant, visitDateIso, timeSlot, note)

    suspend fun updateBookingStatus(bookingId: String, status: BookingStatus): Result<Unit> =
        bookingRepository.updateBookingStatus(bookingId, status)

    suspend fun openOrCreateChat(
        propertyId: String,
        propertyTitle: String,
        propertyLocality: String,
        tenantId: String,
        tenantName: String,
        ownerId: String,
        ownerName: String
    ): Result<ChatThread> =
        chatRepository.getOrCreateChat(
            propertyId, propertyTitle, propertyLocality,
            tenantId, tenantName, ownerId, ownerName
        )

    suspend fun sendMessage(thread: ChatThread, senderName: String, text: String): Result<Unit> =
        chatRepository.sendMessage(thread, senderName, text)

    private fun bhkBucket(bhk: Long): Int = when {
        bhk <= 0L -> 0
        bhk >= 4L -> 4
        else -> bhk.toInt()
    }

    private fun unwrapToError(error: Throwable, fallback: String): UiState.Error {
        val ffe = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (ffe == null && error is CancellationException) throw error
        return UiState.Error(friendlyFirestoreMessage(error, fallback))
    }
}
