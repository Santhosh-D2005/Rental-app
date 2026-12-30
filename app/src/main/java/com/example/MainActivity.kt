package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.AdMobManager
import com.example.data.AppThemeMode
import com.example.data.BookingRepository
import com.example.data.ChatRepository
import com.example.data.ChatThread
import com.example.data.LocationGateState
import com.example.data.LocationService
import com.example.data.NearbyNotificationHelper
import com.example.data.NearbyPreferences
import com.example.data.Property
import com.example.data.PropertyRepository
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.UserLocation
import com.example.data.UserProfile
import com.example.data.UserRepository
import com.example.data.UserRole
import com.example.data.findActivity
import com.example.data.performSignOut
import com.example.ui.components.ErrorBanner
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AddEditListingScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LocationGateScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OwnerListingsScreen
import com.example.ui.screens.PropertyDetailScreen
import com.example.ui.theme.BaseraTheme
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val deepLinkPropertyId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AdMobManager.initialize(this)
        NearbyNotificationHelper.ensureChannel(this)
        deepLinkPropertyId.value = intent?.getStringExtra(NearbyNotificationHelper.EXTRA_PROPERTY_ID)

        setContent {
            val themePreferences = remember { ThemePreferences(applicationContext) }
            val themeMode by themePreferences.themeModeFlow.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.SYSTEM
            )
            val darkTheme = when (themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            val scope = rememberCoroutineScope()
            BaseraTheme(darkTheme = darkTheme) {
                val pendingId by deepLinkPropertyId.collectAsStateWithLifecycle()
                BaseraRootApp(
                    deepLinkPropertyId = pendingId,
                    onConsumeDeepLink = { deepLinkPropertyId.value = null },
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        scope.launch { themePreferences.setThemeMode(mode) }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NearbyNotificationHelper.EXTRA_PROPERTY_ID)?.let {
            deepLinkPropertyId.value = it
        }
    }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Explore", Icons.Rounded.Search, Icons.Outlined.Search),
    LISTINGS("Listings", Icons.Rounded.HomeWork, Icons.Outlined.HomeWork),
    BOOKINGS("Bookings", Icons.Rounded.EventAvailable, Icons.Outlined.EventAvailable),
    MESSAGES("Messages", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    ACCOUNT("Account", Icons.Rounded.Person, Icons.Outlined.PersonOutline)
}

@Composable
private fun BaseraRootApp(
    deepLinkPropertyId: String?,
    onConsumeDeepLink: () -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedSession(
                uid = user.uid,
                email = user.email ?: "",
                displayName = user.displayName ?: "",
                deepLinkPropertyId = deepLinkPropertyId,
                onConsumeDeepLink = onConsumeDeepLink,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            )
        }
    }
}

@Composable
private fun AuthenticatedSession(
    uid: String,
    email: String,
    displayName: String,
    deepLinkPropertyId: String?,
    onConsumeDeepLink: () -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val db = remember(context) {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }
    val locationService = remember(context) { LocationService(context.applicationContext) }
    val userRepository = remember(db) { UserRepository(db) }
    val propertyRepository = remember(db) { PropertyRepository(db) }
    val bookingRepository = remember(db) { BookingRepository(db) }
    val chatRepository = remember(db) { ChatRepository(db) }
    val nearbyPreferences = remember(context, uid) { NearbyPreferences(context.applicationContext, uid) }

    val sessionVm: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer { SessionViewModel(uid, userRepository, locationService) }
        }
    )

    val profileState by sessionVm.profileState.collectAsStateWithLifecycle()
    val locationState by sessionVm.locationState.collectAsStateWithLifecycle()
    val isSavingProfile by sessionVm.isSavingProfile.collectAsStateWithLifecycle()
    val isDeletingAccount by sessionVm.isDeletingAccount.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                sessionVm.checkAndFetchLocation()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == LocationManager.PROVIDERS_CHANGED_ACTION) {
                    sessionVm.checkAndFetchLocation()
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION))

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        sessionVm.checkAndFetchLocation()
    }

    val onSignOut = {
        performSignOut(credentialManager, scope)
    }

    when (val pState = profileState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                ErrorBanner(message = pState.message)
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                OnboardingScreen(
                    defaultName = displayName,
                    email = email,
                    isSaving = isSavingProfile,
                    onSave = { name, phone, role, onError ->
                        sessionVm.saveInitialProfile(email, name, phone, role) { res ->
                            res.onFailure { onError(it.message ?: "Could not save profile.") }
                        }
                    },
                    onSignOut = onSignOut
                )
            } else {
                when (val locState = locationState) {
                    is LocationGateState.Ready -> {
                        val marketVm: MarketplaceViewModel = viewModel(
                            key = "market_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    MarketplaceViewModel(
                                        uid = uid,
                                        propertyRepository = propertyRepository,
                                        bookingRepository = bookingRepository,
                                        chatRepository = chatRepository,
                                        nearbyPreferences = nearbyPreferences
                                    )
                                }
                            }
                        )
                        LaunchedEffect(locState.location) {
                            marketVm.updateUserLocation(locState.location)
                        }
                        MainWorkspace(
                            profile = profile,
                            location = locState.location,
                            marketVm = marketVm,
                            isSavingProfile = isSavingProfile,
                            isDeletingAccount = isDeletingAccount,
                            deepLinkPropertyId = deepLinkPropertyId,
                            onConsumeDeepLink = onConsumeDeepLink,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onUpdateProfile = { name, phone, role, onError ->
                                sessionVm.updateProfile(name, phone, role) { res ->
                                    res.onFailure { onError(it.message ?: "Could not update profile.") }
                                }
                            },
                            onRefreshLocation = { sessionVm.checkAndFetchLocation() },
                            onSignOut = onSignOut,
                            onDeleteAccount = { onError ->
                                sessionVm.deleteAccount(nearbyPreferences) { res ->
                                    res.onSuccess { onSignOut() }
                                        .onFailure { onError(it.message ?: "Could not delete account.") }
                                }
                            }
                        )
                    }
                    else -> {
                        LocationGateScreen(
                            locationState = locState,
                            onRequestCheck = { sessionVm.checkAndFetchLocation() },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainWorkspace(
    profile: UserProfile,
    location: UserLocation,
    marketVm: MarketplaceViewModel,
    isSavingProfile: Boolean,
    isDeletingAccount: Boolean,
    deepLinkPropertyId: String?,
    onConsumeDeepLink: () -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onUpdateProfile: (String, String, UserRole, (String) -> Unit) -> Unit,
    onRefreshLocation: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: ((String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val role = profile.parsedRole
    val tabs = remember(role) {
        if (role == UserRole.OWNER) {
            listOf(MainTab.LISTINGS, MainTab.BOOKINGS, MainTab.MESSAGES, MainTab.ACCOUNT)
        } else {
            listOf(MainTab.HOME, MainTab.BOOKINGS, MainTab.MESSAGES, MainTab.ACCOUNT)
        }
    }
    var activeTab by remember(role) { mutableStateOf(tabs.first()) }
    var selectedProperty by remember { mutableStateOf<Property?>(null) }
    var editingProperty by remember { mutableStateOf<Property?>(null) }
    var showAddEditScreen by remember { mutableStateOf(false) }
    var activeChat by remember { mutableStateOf<ChatThread?>(null) }

    val filter by marketVm.filter.collectAsStateWithLifecycle()
    val exploreFeed by marketVm.exploreFeedState.collectAsStateWithLifecycle()
    val availableProps by marketVm.availablePropertiesState.collectAsStateWithLifecycle()
    val ownerProps by marketVm.ownerPropertiesState.collectAsStateWithLifecycle()
    val nearbyPrefs by marketVm.nearbyPrefs.collectAsStateWithLifecycle()
    val nearbyAlerts by marketVm.nearbyAlerts.collectAsStateWithLifecycle()
    val unreadAlertCount by marketVm.unreadAlertCount.collectAsStateWithLifecycle()
    val tenantBookings by marketVm.tenantBookingsState.collectAsStateWithLifecycle()
    val ownerBookings by marketVm.ownerBookingsState.collectAsStateWithLifecycle()
    val chatsState by marketVm.chatsState.collectAsStateWithLifecycle()
    val activeMessages by marketVm.activeMessagesState.collectAsStateWithLifecycle()
    val selectedPhotos by marketVm.selectedPropertyPhotos.collectAsStateWithLifecycle()
    val isLoadingPhotos by marketVm.isLoadingPhotos.collectAsStateWithLifecycle()

    LaunchedEffect(activeChat?.id) {
        marketVm.selectChat(activeChat?.id)
    }

    // Handle deep-link tap from Android system nearby notification
    LaunchedEffect(deepLinkPropertyId, availableProps) {
        if (!deepLinkPropertyId.isNullOrBlank() && availableProps is UiState.Success) {
            val match = (availableProps as UiState.Success).data.firstOrNull { it.id == deepLinkPropertyId }
            if (match != null) {
                marketVm.markAlertRead(match.id)
                selectedProperty = match
                onConsumeDeepLink()
            }
        }
    }

    // Live nearby home system alert dispatcher (synced to chosen radius, deduplicated)
    LaunchedEffect(nearbyAlerts, nearbyPrefs.alertsEnabled, role) {
        if (role != UserRole.TENANT || !nearbyPrefs.alertsEnabled) return@LaunchedEffect
        val fresh = nearbyAlerts.filter { it.property.id !in nearbyPrefs.notifiedPropertyIds }
        if (fresh.isNotEmpty()) {
            val sentIds = mutableSetOf<String>()
            fresh.take(3).forEach { alert ->
                NearbyNotificationHelper.notifyNearbyProperty(context, alert.property, alert.distanceKm)
                sentIds.add(alert.property.id)
            }
            if (fresh.size > 3) {
                fresh.drop(3).forEach { sentIds.add(it.property.id) }
            }
            marketVm.recordNotifiedProperties(sentIds)
        }
    }

    val showMsg: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    if (showAddEditScreen) {
        AddEditListingScreen(
            editingProperty = editingProperty,
            currentLocation = location,
            onBack = {
                showAddEditScreen = false
                editingProperty = null
            },
            onSave = { draft, replacePhotos ->
                val existing = editingProperty
                val result = if (existing == null) {
                    marketVm.createProperty(profile, draft).map { }
                } else {
                    marketVm.updateProperty(
                        propertyId = existing.id,
                        owner = profile,
                        draft = draft,
                        previousPhotoCount = existing.photoCount.toInt(),
                        replacePhotos = replacePhotos
                    )
                }
                result.onSuccess {
                    showMsg(if (existing == null) "Listing published!" else "Listing updated!")
                }
                result
            }
        )
        return
    }

    activeChat?.let { thread ->
        ChatThreadScreen(
            thread = thread,
            currentUid = profile.uid,
            messagesState = activeMessages,
            onBack = { activeChat = null },
            onSend = { text -> marketVm.sendMessage(thread, profile.fullName, text) }
        )
        return
    }

    selectedProperty?.let { prop ->
        PropertyDetailScreen(
            property = prop,
            photos = selectedPhotos,
            isLoadingPhotos = isLoadingPhotos,
            userLocation = location,
            currentUser = profile,
            onBack = { selectedProperty = null },
            onLoadPhotos = { marketVm.loadPhotosForProperty(prop) },
            onBookVisit = { dateIso, slot, note ->
                val result = marketVm.bookVisit(prop, profile, dateIso, slot, note)
                if (result.isSuccess) {
                    context.findActivity()?.let { AdMobManager.showInterstitialIfReady(it) }
                }
                result
            },
            onMessageOwner = {
                val res = marketVm.openOrCreateChat(
                    propertyId = prop.id,
                    propertyTitle = prop.title,
                    propertyLocality = prop.locality,
                    tenantId = profile.uid,
                    tenantName = profile.fullName,
                    ownerId = prop.ownerId,
                    ownerName = prop.ownerName
                )
                res.onSuccess { thread ->
                    selectedProperty = null
                    activeChat = thread
                }.map { }
            },
            onShowMessage = showMsg
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        tabs.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        MainTab.HOME -> ExploreScreen(
                            location = location,
                            filter = filter,
                            feedState = exploreFeed,
                            nearbyAlerts = nearbyAlerts,
                            unreadAlertCount = unreadAlertCount,
                            alertsEnabled = nearbyPrefs.alertsEnabled,
                            countHomesWithinRadius = marketVm::countHomesWithinRadius,
                            onUpdateFilter = marketVm::updateFilter,
                            onSetRadiusKm = marketVm::setRadiusKm,
                            onToggleAlerts = marketVm::setAlertsEnabled,
                            onAlertClick = { prop ->
                                marketVm.markAlertRead(prop.id)
                                selectedProperty = prop
                            },
                            onMarkAllAlertsRead = marketVm::markAllAlertsRead,
                            onResetFilters = marketVm::resetFilters,
                            onRefreshLocation = onRefreshLocation,
                            onPropertyClick = { selectedProperty = it },
                            onSwitchToOwnerAdd = {
                                onUpdateProfile(profile.fullName, profile.phone, UserRole.OWNER) { err ->
                                    showMsg(err)
                                }
                            }
                        )
                        MainTab.LISTINGS -> OwnerListingsScreen(
                            propertiesState = ownerProps,
                            onAddClick = {
                                editingProperty = null
                                showAddEditScreen = true
                            },
                            onEditClick = { prop ->
                                editingProperty = prop
                                showAddEditScreen = true
                            },
                            onToggleAvailability = { prop, avail ->
                                scope.launch {
                                    marketVm.toggleAvailability(prop.id, avail)
                                        .onSuccess {
                                            showMsg(if (avail) "Listing is now live." else "Listing paused.")
                                        }
                                        .onFailure {
                                            showMsg(it.message ?: "Failed to update visibility.")
                                        }
                                }
                            },
                            onDeleteProperty = { prop ->
                                scope.launch {
                                    marketVm.deleteProperty(prop.id, prop.photoCount.toInt())
                                        .onSuccess { showMsg("Listing deleted.") }
                                        .onFailure { showMsg(it.message ?: "Failed to delete listing.") }
                                }
                            },
                            onOpenDetail = { selectedProperty = it }
                        )
                        MainTab.BOOKINGS -> BookingsScreen(
                            role = role,
                            bookingsState = if (role == UserRole.OWNER) ownerBookings else tenantBookings,
                            listedCount = (ownerProps as? UiState.Success)?.data?.size ?: 0,
                            onUpdateStatus = { booking, newStatus ->
                                scope.launch {
                                    marketVm.updateBookingStatus(booking.id, newStatus)
                                        .onSuccess { showMsg("Visit marked as ${newStatus.label}.") }
                                        .onFailure { showMsg(it.message ?: "Could not update status.") }
                                }
                            },
                            onOpenChat = { booking ->
                                scope.launch {
                                    marketVm.openOrCreateChat(
                                        propertyId = booking.propertyId,
                                        propertyTitle = booking.propertyTitle,
                                        propertyLocality = booking.propertyLocality,
                                        tenantId = booking.tenantId,
                                        tenantName = booking.tenantName,
                                        ownerId = booking.ownerId,
                                        ownerName = booking.ownerName
                                    ).onSuccess { thread ->
                                        activeChat = thread
                                    }.onFailure {
                                        showMsg(it.message ?: "Could not open conversation.")
                                    }
                                }
                            },
                            onExploreClick = { activeTab = MainTab.HOME }
                        )
                        MainTab.MESSAGES -> ChatListScreen(
                            currentUid = profile.uid,
                            chatsState = chatsState,
                            onChatClick = { activeChat = it }
                        )
                        MainTab.ACCOUNT -> AccountScreen(
                            profile = profile,
                            location = location,
                            radiusKm = filter.radiusKm,
                            alertsEnabled = nearbyPrefs.alertsEnabled,
                            themeMode = themeMode,
                            countHomesWithinRadius = marketVm::countHomesWithinRadius,
                            isSaving = isSavingProfile,
                            isDeletingAccount = isDeletingAccount,
                            onSetRadiusKm = marketVm::setRadiusKm,
                            onToggleAlerts = marketVm::setAlertsEnabled,
                            onThemeModeChange = onThemeModeChange,
                            onUpdateProfile = onUpdateProfile,
                            onRefreshLocation = onRefreshLocation,
                            onSignOut = onSignOut,
                            onDeleteAccount = onDeleteAccount
                        )
                    }
                }
            }
        }
    }
}
