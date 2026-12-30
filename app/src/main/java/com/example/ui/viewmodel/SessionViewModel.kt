package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocationGateState
import com.example.data.LocationService
import com.example.data.NearbyPreferences
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRepository
import com.example.data.UserRole
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val uid: String,
    private val userRepository: UserRepository,
    private val locationService: LocationService
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = userRepository.observeProfile(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val ffe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (ffe == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(error, "Unable to load your profile.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _locationState = MutableStateFlow<LocationGateState>(LocationGateState.Checking)
    val locationState: StateFlow<LocationGateState> = _locationState.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    fun checkAndFetchLocation() {
        viewModelScope.launch {
            if (!locationService.hasLocationPermission()) {
                _locationState.value = LocationGateState.PermissionRequired
                return@launch
            }
            if (!locationService.isLocationServicesEnabled()) {
                _locationState.value = LocationGateState.ServicesDisabled
                return@launch
            }
            _locationState.value = LocationGateState.Checking
            val result = locationService.fetchCurrentLocation()
            _locationState.value = result.fold(
                onSuccess = { LocationGateState.Ready(it) },
                onFailure = { err ->
                    when (err) {
                        is SecurityException -> LocationGateState.PermissionRequired
                        is IllegalStateException -> {
                            if (!locationService.isLocationServicesEnabled()) {
                                LocationGateState.ServicesDisabled
                            } else {
                                LocationGateState.Error(err.message ?: "Unable to fetch location.")
                            }
                        }
                        else -> LocationGateState.Error(err.message ?: "Unable to fetch location.")
                    }
                }
            )
        }
    }

    fun onLocationPermissionResult() {
        checkAndFetchLocation()
    }

    fun saveInitialProfile(
        email: String,
        fullName: String,
        phone: String,
        role: UserRole,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val res = userRepository.createProfile(email, fullName, phone, role)
            _isSavingProfile.value = false
            onComplete(res)
        }
    }

    fun updateProfile(
        fullName: String,
        phone: String,
        role: UserRole,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val res = userRepository.updateProfile(fullName, phone, role)
            _isSavingProfile.value = false
            onComplete(res)
        }
    }

    fun deleteAccount(
        nearbyPreferences: NearbyPreferences,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isDeletingAccount.value = true
            val res = userRepository.deleteAccountAndData()
            if (res.isSuccess) {
                runCatching { nearbyPreferences.clearAll() }
            }
            _isDeletingAccount.value = false
            onComplete(res)
        }
    }
}
