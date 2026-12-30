package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.Formatters
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.Base64PropertyImage
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.baseraChipColors
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BotanicalSage

@Composable
fun BookingsScreen(
    role: UserRole,
    bookingsState: UiState<List<Booking>>,
    listedCount: Int,
    onUpdateStatus: (Booking, BookingStatus) -> Unit,
    onOpenChat: (Booking) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = if (role == UserRole.OWNER) "Visit Requests" else "My Visits",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (role == UserRole.OWNER) {
                        "Approve, decline, or complete tenant property visits."
                    } else {
                        "Track your upcoming home visits and chat with owners."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (bookingsState is UiState.Success) {
                val all = bookingsState.data
                val pendingCount = all.count { it.parsedStatus == BookingStatus.PENDING }
                val confirmedCount = all.count { it.parsedStatus == BookingStatus.CONFIRMED }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPill(
                        label = "Pending",
                        value = "$pendingCount",
                        accent = AmberGold,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPill(
                        label = "Confirmed",
                        value = "$confirmedCount",
                        accent = BotanicalSage,
                        modifier = Modifier.weight(1f)
                    )
                    if (role == UserRole.OWNER) {
                        MetricPill(
                            label = "Listed",
                            value = "$listedCount",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        MetricPill(
                            label = "Total",
                            value = "${all.size}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All") },
                    colors = baseraChipColors()
                )
                BookingStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.label) },
                        colors = baseraChipColors(),
                        modifier = Modifier.testTag("bookings_filter_${st.name.lowercase()}")
                    )
                }
            }
        }

        when (bookingsState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    ErrorBanner(message = bookingsState.message)
                }
            }
            is UiState.Success -> {
                val filtered = bookingsState.data.filter {
                    statusFilter == null || it.parsedStatus == statusFilter
                }
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        title = if (role == UserRole.OWNER) "No visit requests yet" else "No booked visits yet",
                        subtitle = if (role == UserRole.OWNER) {
                            "When tenants book visits to your listed homes, you can manage them here."
                        } else {
                            "Explore nearby rentals and schedule a visit to see it tracked here."
                        },
                        actionLabel = if (role == UserRole.TENANT) "Explore homes" else null,
                        onAction = if (role == UserRole.TENANT) onExploreClick else null
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filtered, key = { it.id }) { booking ->
                            BookingCard(
                                booking = booking,
                                role = role,
                                onUpdateStatus = { newStatus -> onUpdateStatus(booking, newStatus) },
                                onOpenChat = { onOpenChat(booking) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BookingCard(
    booking: Booking,
    role: UserRole,
    onUpdateStatus: (BookingStatus) -> Unit,
    onOpenChat: () -> Unit
) {
    val status = booking.parsedStatus
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("booking_card_${booking.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Base64PropertyImage(
                    base64 = booking.propertyCoverBase64,
                    contentDescription = booking.propertyTitle,
                    modifier = Modifier
                        .width(72.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BookingStatusBadge(status = status)
                    Text(
                        text = booking.propertyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${booking.propertyLocality} · ${Formatters.formatInr(booking.propertyRentInr)}/mo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = Formatters.formatDisplayDate(booking.visitDateIso),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = booking.timeSlot,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (role == UserRole.OWNER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${booking.tenantName} · +91 ${booking.tenantPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "Owner: ${booking.ownerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!booking.note.isNullOrBlank()) {
                        Text(
                            text = "\"${booking.note}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenChat,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chat")
                }

                if (role == UserRole.OWNER) {
                    when (status) {
                        BookingStatus.PENDING -> {
                            OutlinedButton(
                                onClick = { onUpdateStatus(BookingStatus.DECLINED) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("decline_booking_${booking.id}")
                            ) {
                                Text("Decline")
                            }
                            Button(
                                onClick = { onUpdateStatus(BookingStatus.CONFIRMED) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("approve_booking_${booking.id}")
                            ) {
                                Text("Approve")
                            }
                        }
                        BookingStatus.CONFIRMED -> {
                            Button(
                                onClick = { onUpdateStatus(BookingStatus.COMPLETED) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Mark completed")
                            }
                        }
                        else -> Unit
                    }
                } else {
                    if (status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(BookingStatus.CANCELLED) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cancel_booking_${booking.id}")
                        ) {
                            Text("Cancel visit")
                        }
                    }
                }
            }
        }
    }
}
