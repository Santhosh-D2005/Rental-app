package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BookingRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeTenantBookings(uid: String): Flow<List<Booking>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("tenantId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val ffe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (ffe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(ffe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOwnerBookings(uid: String): Flow<List<Booking>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val ffe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (ffe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(ffe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createBooking(
        property: Property,
        tenantProfile: UserProfile,
        visitDateIso: String,
        timeSlot: String,
        note: String
    ): Result<String> {
        var path = "bookings"
        return try {
            val uid = requireUserId()
            require(property.id.isNotBlank()) { "Property reference missing." }
            require(property.ownerId != uid) { "You cannot book a visit to your own property." }
            require(visitDateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Please select a valid visit date." }
            require(timeSlot.trim().length in 3..40) { "Please select a preferred time slot." }
            val trimmedNote = note.trim().take(400)

            val docRef = db.collection("bookings").document()
            path = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "propertyId" to property.id,
                "propertyTitle" to property.title.take(120),
                "propertyLocality" to property.locality.take(120),
                "propertyRentInr" to property.rentInr,
                "propertyCoverBase64" to property.coverPhotoBase64?.takeIf { it.isNotBlank() },
                "tenantId" to uid,
                "tenantName" to tenantProfile.fullName.trim().take(80),
                "tenantPhone" to Formatters.sanitizePhoneDigits(tenantProfile.phone),
                "ownerId" to property.ownerId,
                "ownerName" to property.ownerName.trim().take(80),
                "visitDateIso" to visitDateIso,
                "timeSlot" to timeSlot.trim(),
                "note" to trimmedNote.takeIf { it.isNotEmpty() },
                "status" to BookingStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(
        bookingId: String,
        newStatus: BookingStatus
    ): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Invalid booking ID." }
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
