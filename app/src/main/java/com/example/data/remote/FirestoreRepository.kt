package com.example.data.remote

import android.content.Context
import com.example.core.FirebaseRuntime
import com.example.model.AdminLogDoc
import com.example.model.CreatorProfileDoc
import com.example.model.PrivacyLevel
import com.example.model.PublicVideoDoc
import com.example.model.UserAccountDoc
import com.example.model.VideoProjectDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val context: Context,
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?,
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseRuntime.getFirestoreOrNull(context.applicationContext),
        auth = FirebaseRuntime.getAuthOrNull(context.applicationContext),
    )

    val isAvailable: Boolean
        get() = db != null && auth != null

    private fun requireUserId(): String {
        val uid = auth?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In required for cloud sync.")
        }
        return uid
    }

    suspend fun ensureUserAndCreatorProfile(
        displayName: String,
        preferredLanguage: String,
    ): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firebase not configured"))
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = firestore.collection("users").document(uid)
            path = userRef.path
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                userRef.set(
                    UserAccountDoc(
                        userId = uid,
                        displayName = displayName,
                        preferredLanguage = preferredLanguage,
                    ).toCreateMap()
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "displayName" to displayName.take(80).ifBlank { "Creator" },
                        "preferredLanguage" to if (preferredLanguage == "en") "en" else "ar",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val creatorRef = firestore.collection("creators").document(uid)
            path = creatorRef.path
            val existingCreator = creatorRef.get().await()
            if (!existingCreator.exists()) {
                creatorRef.set(
                    CreatorProfileDoc(
                        userId = uid,
                        displayName = displayName,
                        bio = "NEGM AI STUDIO Creator",
                    ).toWriteMap()
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, context)
            Result.failure(e)
        }
    }

    fun observeUserProjects(userId: String): Flow<List<VideoProjectDoc>> {
        val firestore = db ?: return flowOf(emptyList())
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "users/$userId/projects"
        return flow {
            val uid = requireUserId()
            if (uid != userId) {
                emit(emptyList())
                return@flow
            }
            emitAll(
                firestore.collection("users").document(userId).collection("projects")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            VideoProjectDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val toLog = firestoreError ?: (error as? Exception)
                        if (toLog != null && auth?.currentUser?.uid == userId) {
                            handleFirestoreError(toLog, OperationType.LIST, path, context)
                        }
                        throw error
                    }
            )
        }
    }

    suspend fun saveProject(projectId: String, doc: VideoProjectDoc): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firebase not configured"))
        val cleanId = projectId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        var path = "users/unknown/projects/$cleanId"
        return try {
            val uid = requireUserId()
            val ref = firestore.collection("users").document(uid)
                .collection("projects").document(cleanId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(doc.copy(userId = uid).toCreateMap()).await()
            } else {
                val existingStatus = snap.getString("status") ?: "DRAFT"
                val updateMap = if (existingStatus == "COMPLETED") {
                    mapOf(
                        "title" to doc.title.take(160).ifBlank { "Untitled Video" },
                        "description" to doc.description.take(1000),
                        "privacy" to doc.privacy,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                } else {
                    mapOf(
                        "title" to doc.title.take(160).ifBlank { "Untitled Video" },
                        "description" to doc.description.take(1000),
                        "style" to doc.style,
                        "status" to doc.status,
                        "privacy" to doc.privacy,
                        "aspectRatio" to doc.aspectRatio,
                        "quality" to doc.quality,
                        "durationSec" to doc.durationSec.coerceIn(5L, 600L),
                        "scriptSummary" to doc.scriptSummary?.take(8000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }.mapValues { it.value!! }
                }
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, context)
            Result.failure(e)
        }
    }

    fun observePublicVideos(): Flow<List<PublicVideoDoc>> {
        val firestore = db ?: return flowOf(emptyList())
        if (auth?.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "public_videos"
        return firestore.collection(path)
            .whereEqualTo("privacy", PrivacyLevel.PUBLIC.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PublicVideoDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path, context)
                throw error
            }
    }

    suspend fun publishPublicVideo(doc: PublicVideoDoc): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firebase not configured"))
        val cleanSlug = doc.slug.replace(Regex("[^a-zA-Z0-9_\\-]"), "-").take(120)
        var path = "public_videos/$cleanSlug"
        return try {
            val uid = requireUserId()
            val ref = firestore.collection("public_videos").document(cleanSlug)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(doc.copy(ownerId = uid, slug = cleanSlug).toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to doc.title.take(160),
                        "description" to doc.description.take(1000),
                        "category" to doc.category.take(80),
                        "privacy" to if (doc.privacy == PrivacyLevel.UNLISTED.name) "UNLISTED" else "PUBLIC",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, context)
            Result.failure(e)
        }
    }

    suspend fun incrementVideoMetric(slug: String, field: String): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firebase not configured"))
        if (field !in setOf("viewsCount", "downloadsCount", "sharesCount")) {
            return Result.failure(IllegalArgumentException("Unsupported metric field"))
        }
        val path = "public_videos/$slug"
        return try {
            requireUserId()
            val ref = firestore.collection("public_videos").document(slug)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        field to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, context)
            Result.failure(e)
        }
    }

    fun observeCreators(): Flow<List<CreatorProfileDoc>> {
        val firestore = db ?: return flowOf(emptyList())
        if (auth?.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "creators"
        return firestore.collection(path)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CreatorProfileDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path, context)
                throw error
            }
    }

    fun observeAdminLogs(): Flow<List<AdminLogDoc>> {
        val firestore = db ?: return flowOf(emptyList())
        val user = auth?.currentUser ?: return flowOf(emptyList())
        if (!user.isEmailVerified || user.email != "nwemo8373@gmail.com") {
            return flowOf(emptyList())
        }
        val path = "admin_logs"
        return firestore.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminLogDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, path, context)
                throw error
            }
    }

    suspend fun logAdminEvent(level: String, source: String, message: String): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firebase not configured"))
        val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val logId = "log_${System.currentTimeMillis()}"
        val path = "admin_logs/$logId"
        return try {
            firestore.collection("admin_logs").document(logId).set(
                mapOf(
                    "userId" to uid,
                    "level" to (if (level in setOf("INFO", "WARN", "ERROR")) level else "INFO"),
                    "source" to source.take(80).ifBlank { "Studio" },
                    "message" to message.take(1000).ifBlank { "Event" },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, context)
            Result.failure(e)
        }
    }
}
