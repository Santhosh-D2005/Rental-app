package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    TENANT("Tenant"),
    OWNER("Owner");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TENANT
    }
}

enum class PropertyType(val label: String) {
    ROOM("Room"),
    APARTMENT("Apartment"),
    HOUSE("House");

    companion object {
        fun fromRaw(raw: String): PropertyType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: APARTMENT
    }
}

enum class TenantPreference(val label: String, val shortLabel: String) {
    BACHELORS("Bachelors Only", "Bachelors"),
    FAMILY("Family Only", "Family"),
    BOTH("Bachelors & Family", "Both");

    companion object {
        fun fromRaw(raw: String): TenantPreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOTH
    }
}

enum class BookingStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    DECLINED("Declined"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    val isTerminal: Boolean
        get() = this == DECLINED || this == COMPLETED || this == CANCELLED

    companion object {
        fun fromRaw(raw: String): BookingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SortOption(val label: String) {
    NEAREST("Nearest first"),
    RENT_LOW("Rent: Low to High"),
    RENT_HIGH("Rent: High to Low"),
    NEWEST("Newest listed")
}

enum class PreferenceFilter(val label: String) {
    ALL("All"),
    BACHELORS("Bachelors"),
    FAMILY("Family")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phone: String = "",
    val role: String = UserRole.TENANT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Property(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val title: String = "",
    val description: String = "",
    val propertyType: String = PropertyType.APARTMENT.name,
    val bhk: Long = 1L,
    val sizeSqFt: Long = 500L,
    val rentInr: Long = 15000L,
    val depositInr: Long = 30000L,
    val tenantPreference: String = TenantPreference.BOTH.name,
    val locality: String = "",
    val city: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val coverPhotoBase64: String? = null,
    val photoCount: Long = 0L,
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: PropertyType get() = PropertyType.fromRaw(propertyType)
    val parsedPreference: TenantPreference get() = TenantPreference.fromRaw(tenantPreference)

    fun matchesPreferenceFilter(filter: PreferenceFilter): Boolean = when (filter) {
        PreferenceFilter.ALL -> true
        PreferenceFilter.BACHELORS -> parsedPreference == TenantPreference.BACHELORS || parsedPreference == TenantPreference.BOTH
        PreferenceFilter.FAMILY -> parsedPreference == TenantPreference.FAMILY || parsedPreference == TenantPreference.BOTH
    }
}

@Keep
@IgnoreExtraProperties
data class PropertyPhoto(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val ownerId: String = "",
    val sortIndex: Long = 0L,
    val base64Jpeg: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyLocality: String = "",
    val propertyRentInr: Long = 0L,
    val propertyCoverBase64: String? = null,
    val tenantId: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val visitDateIso: String = "",
    val timeSlot: String = "",
    val note: String? = null,
    val status: String = BookingStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: BookingStatus get() = BookingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyLocality: String = "",
    val participantIds: List<String> = emptyList(),
    val tenantId: String = "",
    val tenantName: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun otherPartyName(currentUid: String): String =
        if (currentUid == tenantId) ownerName else tenantName
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null
)

data class PropertyFilter(
    val query: String = "",
    val preference: PreferenceFilter = PreferenceFilter.ALL,
    val propertyType: PropertyType? = null,
    val minRent: Int = DEFAULT_MIN_RENT,
    val maxRent: Int = DEFAULT_MAX_RENT,
    val selectedBhk: Set<Int> = emptySet(),
    val radiusKm: Int = DEFAULT_RADIUS_KM,
    val sortOption: SortOption = SortOption.NEAREST
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (preference != PreferenceFilter.ALL) count++
            if (propertyType != null) count++
            if (minRent > DEFAULT_MIN_RENT || maxRent < DEFAULT_MAX_RENT) count++
            if (selectedBhk.isNotEmpty()) count++
            if (radiusKm != DEFAULT_RADIUS_KM) count++
            if (sortOption != SortOption.NEAREST) count++
            return count
        }

    companion object {
        const val DEFAULT_MIN_RENT = 3000
        const val DEFAULT_MAX_RENT = 150000
        const val DEFAULT_RADIUS_KM = 5
        const val MIN_RADIUS_KM = 1
        const val MAX_RADIUS_KM = 25
    }
}

data class NearbyAlert(
    val property: Property,
    val distanceKm: Double,
    val isRead: Boolean
)

data class ExploreFeedData(
    val items: List<com.example.ui.viewmodel.PropertyWithDistance>,
    val nearestOutsideKm: Double?,
    val suggestedRadiusKm: Int?,
    val totalInRadiusCount: Int
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val locality: String,
    val city: String,
    val fullAddress: String
)

sealed interface LocationGateState {
    data object Checking : LocationGateState
    data object PermissionRequired : LocationGateState
    data object ServicesDisabled : LocationGateState
    data class Ready(val location: UserLocation) : LocationGateState
    data class Error(val message: String) : LocationGateState
}
