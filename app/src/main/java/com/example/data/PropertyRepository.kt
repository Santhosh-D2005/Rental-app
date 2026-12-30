package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class PropertyDraft(
    val title: String,
    val description: String,
    val propertyType: PropertyType,
    val bhk: Int,
    val sizeSqFt: Int,
    val rentInr: Int,
    val depositInr: Int,
    val tenantPreference: TenantPreference,
    val locality: String,
    val city: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val available: Boolean,
    val photos: List<CompressedPhotoResult>
)

class PropertyRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeAvailableProperties(): Flow<List<Property>> = flow {
        val uid = requireUserId()
        val path = "properties"
        emitAll(
            db.collection(path)
                .whereEqualTo("available", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeOwnerProperties(ownerId: String): Flow<List<Property>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "properties"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val ffe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (ffe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(ffe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchPropertyPhotos(propertyId: String, photoCount: Int): Result<List<String>> {
        val path = "properties/$propertyId/photos"
        return try {
            requireUserId()
            val count = photoCount.coerceIn(0, 4)
            if (count == 0) return Result.success(emptyList())
            val photos = coroutineScope {
                (0 until count).map { idx ->
                    async {
                        val doc = db.collection("properties")
                            .document(propertyId)
                            .collection("photos")
                            .document("photo_$idx")
                            .get()
                            .await()
                        if (doc.exists()) {
                            idx to (doc.getString("base64Jpeg") ?: "")
                        } else {
                            null
                        }
                    }
                }.awaitAll()
            }
                .filterNotNull()
                .filter { it.second.isNotBlank() }
                .sortedBy { it.first }
                .map { it.second }
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createProperty(
        ownerProfile: UserProfile,
        draft: PropertyDraft
    ): Result<String> {
        var path = "properties"
        return try {
            val uid = requireUserId()
            validateDraft(draft)

            val docRef = db.collection("properties").document()
            path = docRef.path
            val cover = draft.photos.firstOrNull()?.coverBase64?.takeIf { it.isNotBlank() }

            val payload = mutableMapOf<String, Any?>(
                "ownerId" to uid,
                "ownerName" to ownerProfile.fullName.trim(),
                "ownerPhone" to Formatters.sanitizePhoneDigits(ownerProfile.phone),
                "title" to draft.title.trim(),
                "description" to draft.description.trim(),
                "propertyType" to draft.propertyType.name,
                "bhk" to draft.bhk.toLong(),
                "sizeSqFt" to draft.sizeSqFt.toLong(),
                "rentInr" to draft.rentInr.toLong(),
                "depositInr" to draft.depositInr.toLong(),
                "tenantPreference" to draft.tenantPreference.name,
                "locality" to draft.locality.trim(),
                "city" to draft.city.trim(),
                "address" to draft.address.trim(),
                "latitude" to draft.latitude,
                "longitude" to draft.longitude,
                "coverPhotoBase64" to cover,
                "photoCount" to draft.photos.size.coerceAtMost(4).toLong(),
                "available" to draft.available,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            draft.photos.take(4).forEachIndexed { index, photo ->
                val photoDoc = docRef.collection("photos").document("photo_$index")
                photoDoc.set(
                    mapOf(
                        "propertyId" to docRef.id,
                        "ownerId" to uid,
                        "sortIndex" to index.toLong(),
                        "base64Jpeg" to photo.fullBase64,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProperty(
        propertyId: String,
        ownerProfile: UserProfile,
        draft: PropertyDraft,
        previousPhotoCount: Int,
        replacePhotos: Boolean
    ): Result<Unit> {
        val path = "properties/$propertyId"
        return try {
            val uid = requireUserId()
            validateDraft(draft)
            val docRef = db.collection("properties").document(propertyId)

            val updates = mutableMapOf<String, Any?>(
                "ownerName" to ownerProfile.fullName.trim(),
                "ownerPhone" to Formatters.sanitizePhoneDigits(ownerProfile.phone),
                "title" to draft.title.trim(),
                "description" to draft.description.trim(),
                "propertyType" to draft.propertyType.name,
                "bhk" to draft.bhk.toLong(),
                "sizeSqFt" to draft.sizeSqFt.toLong(),
                "rentInr" to draft.rentInr.toLong(),
                "depositInr" to draft.depositInr.toLong(),
                "tenantPreference" to draft.tenantPreference.name,
                "locality" to draft.locality.trim(),
                "city" to draft.city.trim(),
                "address" to draft.address.trim(),
                "latitude" to draft.latitude,
                "longitude" to draft.longitude,
                "available" to draft.available,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (replacePhotos) {
                val limited = draft.photos.take(4)
                updates["photoCount"] = limited.size.toLong()
                val cover = limited.firstOrNull()?.coverBase64
                if (!cover.isNullOrBlank()) {
                    updates["coverPhotoBase64"] = cover
                } else {
                    updates["coverPhotoBase64"] = FieldValue.delete()
                }
                docRef.update(updates).await()

                limited.forEachIndexed { index, photo ->
                    val photoDoc = docRef.collection("photos").document("photo_$index")
                    photoDoc.set(
                        mapOf(
                            "propertyId" to propertyId,
                            "ownerId" to uid,
                            "sortIndex" to index.toLong(),
                            "base64Jpeg" to photo.fullBase64,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                for (i in limited.size until previousPhotoCount.coerceAtMost(4)) {
                    runCatching {
                        docRef.collection("photos").document("photo_$i").delete().await()
                    }
                }
            } else {
                docRef.update(updates.filterValues { it != null }).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAvailability(propertyId: String, available: Boolean): Result<Unit> {
        val path = "properties/$propertyId"
        return try {
            requireUserId()
            db.collection("properties").document(propertyId)
                .update(
                    mapOf(
                        "available" to available,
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

    suspend fun deleteProperty(propertyId: String, photoCount: Int): Result<Unit> {
        val path = "properties/$propertyId"
        return try {
            requireUserId()
            val docRef = db.collection("properties").document(propertyId)
            for (i in 0 until photoCount.coerceIn(0, 4)) {
                runCatching {
                    docRef.collection("photos").document("photo_$i").delete().await()
                }
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun validateDraft(draft: PropertyDraft) {
        require(draft.title.trim().length in 3..120) { "Title must be 3-120 characters." }
        require(draft.description.trim().length in 10..2000) { "Description must be at least 10 characters." }
        require(draft.bhk in 0..10) { "Enter valid BHK count (0 for Room/1 RK)." }
        require(draft.sizeSqFt in 50..50000) { "Size must be between 50 and 50,000 sq ft." }
        require(draft.rentInr in 500..2000000) { "Rent must be between ₹500 and ₹20,00,000." }
        require(draft.depositInr in 0..10000000) { "Deposit must be between ₹0 and ₹1,00,00,000." }
        require(draft.locality.trim().length in 2..120) { "Please enter the locality." }
        require(draft.city.trim().length in 2..80) { "Please enter the city." }
        require(draft.address.trim().length in 5..300) { "Please enter a complete address." }
        require(draft.latitude in -90.0..90.0 && draft.longitude in -180.0..180.0) {
            "Invalid location coordinates."
        }
    }
}
