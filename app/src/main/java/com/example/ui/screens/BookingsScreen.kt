package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.ui.components.SponsoredBannerAd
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
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (role == UserRole.OWNER) "Requests" else "Visits",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (bookingsState is UiState.Success) {
                val all = bookingsState.data
                val pendingCount = all.count { it.parsedStatus == BookingStatus.PENDING }
                val confirmedCount = all.count { it.parsedStatus == BookingStatus.CONFIRMED }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    StatInline("Pending", "$pendingCount", AmberGold)
                    StatInline("Confirmed", "$confirmedCount", BotanicalSage)
                    if (role == UserRole.OWNER) {
                        StatInline("Listed", "$listedCount", MaterialTheme.colorScheme.onBackground)
                    } else {
                        StatInline("Total", "${all.size}", MaterialTheme.colorScheme.onBackground)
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (bookingsState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp
                    )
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
                        title = if (role == UserRole.OWNER) "No requests" else "No visits",
                        subtitle = if (role == UserRole.OWNER) "Incoming visit requests appear here." else "Book a visit from any listing.",
                        actionLabel = if (role == UserRole.TENANT) "Explore" else null,
                        onAction = if (role == UserRole.TENANT) onExploreClick else null
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(filtered, key = { _, b -> b.id }) { index, booking ->
                            BookingRow(
                                booking = booking,
                                role = role,
                                onUpdateStatus = { newStatus -> onUpdateStatus(booking, newStatus) },
                                onOpenChat = { onOpenChat(booking) }
                            )
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                        item(key = "bookings_sponsored_banner") {
                            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                                SponsoredBannerAd(testTag = "bookings_sponsored_banner")
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatInline(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BookingRow(
    booking: Booking,
    role: UserRole,
    onUpdateStatus: (BookingStatus) -> Unit,
    onOpenChat: () -> Unit
) {
    val status = booking.parsedStatus
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("booking_card_${booking.id}"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Base64PropertyImage(
                base64 = booking.propertyCoverBase64,
                contentDescription = booking.propertyTitle,
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = booking.propertyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BookingStatusBadge(status = status)
                }
                Text(
                    text = "${Formatters.formatDisplayDate(booking.visitDateIso)} · ${booking.timeSlot}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (role == UserRole.OWNER) {
                        "${booking.tenantName} · +91 ${booking.tenantPhone}"
                    } else {
                        "${booking.propertyLocality} · ${booking.ownerName}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!booking.note.isNullOrBlank()) {
                    Text(
                        text = booking.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenChat,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                            shape = RoundedCornerShape(10.dp),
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
                            shape = RoundedCornerShape(10.dp),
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Complete")
                        }
                    }
                    else -> Unit
                }
            } else {
                if (status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(BookingStatus.CANCELLED) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cancel_booking_${booking.id}")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
