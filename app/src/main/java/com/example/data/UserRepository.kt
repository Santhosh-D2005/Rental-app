package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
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

class UserRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val ffe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (ffe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(ffe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProfile(
        email: String,
        fullName: String,
        phone: String,
        role: UserRole
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val trimmedName = fullName.trim()
            val cleanPhone = Formatters.sanitizePhoneDigits(phone)
            require(trimmedName.length in 2..80) { "Please enter your full name (2-80 characters)." }
            require(Formatters.isValidIndianPhone(cleanPhone)) { "Enter a valid 10-digit Indian mobile number." }
            val resolvedEmail = email.trim().ifBlank { auth.currentUser?.email ?: "user@basera.app" }

            val payload = mapOf(
                "uid" to uid,
                "email" to resolvedEmail,
                "fullName" to trimmedName,
                "phone" to cleanPhone,
                "role" to role.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        phone: String,
        role: UserRole
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val trimmedName = fullName.trim()
            val cleanPhone = Formatters.sanitizePhoneDigits(phone)
            require(trimmedName.length in 2..80) { "Please enter your full name (2-80 characters)." }
            require(Formatters.isValidIndianPhone(cleanPhone)) { "Enter a valid 10-digit Indian mobile number." }

            val updates = mapOf(
                "fullName" to trimmedName,
                "phone" to cleanPhone,
                "role" to role.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes the signed-in user's owned property listings/photos,
     * user profile document, and Firebase Auth account.
     * Checks session recency first so Firestore records aren't wiped if re-authentication is required.
     */
    suspend fun deleteAccountAndData(): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in first."))
        val uid = currentUser.uid
        var path = "users/$uid"
        return try {
            val lastSignIn = currentUser.metadata?.lastSignInTimestamp ?: 0L
            val ageMs = System.currentTimeMillis() - lastSignIn
            if (lastSignIn > 0L && ageMs > 4 * 60 * 1000L) {
                return Result.failure(
                    IllegalStateException("Please sign out and sign back in, then delete your account.")
                )
            }

            // Delete owner's properties and deterministic photo sub-documents
            path = "properties"
            val owned = db.collection("properties")
                .whereEqualTo("ownerId", uid)
                .get()
                .await()
            for (doc in owned.documents) {
                val photoCount = (doc.getLong("photoCount") ?: 0L).toInt().coerceIn(0, 4)
                for (i in 0 until photoCount) {
                    runCatching {
                        doc.reference.collection("photos").document("photo_$i").delete().await()
                    }
                }
                doc.reference.delete().await()
            }

            // Delete private user profile
            path = "users/$uid"
            db.collection("users").document(uid).delete().await()

            // Delete Firebase Auth account
            currentUser.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("Please sign out and sign back in, then delete your account.")
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
