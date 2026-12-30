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

class ChatRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun buildChatId(propertyId: String, tenantId: String, ownerId: String): String =
        "${propertyId}_${tenantId}_${ownerId}"

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt?.seconds ?: it.createdAt?.seconds ?: 0L }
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

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> = flow {
        if (chatId.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sentAt?.seconds ?: Long.MAX_VALUE }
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

    suspend fun getOrCreateChat(
        propertyId: String,
        propertyTitle: String,
        propertyLocality: String,
        tenantId: String,
        tenantName: String,
        ownerId: String,
        ownerName: String
    ): Result<ChatThread> {
        val chatId = buildChatId(propertyId, tenantId, ownerId)
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            require(tenantId != ownerId) { "You cannot start a chat with yourself." }
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: error("Failed to parse conversation.")
                return Result.success(existing)
            }
            val participants = listOf(tenantId, ownerId)
            val payload = mapOf(
                "propertyId" to propertyId,
                "propertyTitle" to propertyTitle.take(120),
                "propertyLocality" to propertyLocality.take(120),
                "participantIds" to participants,
                "tenantId" to tenantId,
                "tenantName" to tenantName.trim().take(80),
                "ownerId" to ownerId,
                "ownerName" to ownerName.trim().take(80),
                "lastMessage" to "",
                "lastSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                ChatThread(
                    id = chatId,
                    propertyId = propertyId,
                    propertyTitle = propertyTitle.take(120),
                    propertyLocality = propertyLocality.take(120),
                    participantIds = participants,
                    tenantId = tenantId,
                    tenantName = tenantName.trim().take(80),
                    ownerId = ownerId,
                    ownerName = ownerName.trim().take(80),
                    lastMessage = "",
                    lastSenderId = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        thread: ChatThread,
        senderName: String,
        text: String
    ): Result<Unit> {
        val chatId = thread.id
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val clean = text.trim()
            require(clean.isNotEmpty()) { "Message cannot be empty." }
            require(clean.length <= 1000) { "Message is too long (max 1000 characters)." }

            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            val chatRef = db.collection("chats").document(chatId)
            val participants = thread.participantIds.ifEmpty { listOf(thread.tenantId, thread.ownerId) }

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "chatId" to chatId,
                    "participantIds" to participants,
                    "senderId" to uid,
                    "senderName" to senderName.trim().take(80),
                    "text" to clean,
                    "sentAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to clean.take(500),
                    "lastSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
