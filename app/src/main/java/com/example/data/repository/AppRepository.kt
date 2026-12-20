package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BillingEntitlement
import com.example.data.model.ChatMessage
import com.example.data.model.CommunityPost
import com.example.data.model.PurchaseRecord
import com.example.data.model.SavedReport
import com.example.data.model.UserProfile
import com.example.data.model.WorkspaceFile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val FIREBASE_FUNCTIONS_BASE_URL =
    "https://us-central1-gen-lang-client-0960055177.cloudfunctions.net"

class AppRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isVerifiedAdminEmail(user: FirebaseUser?): Boolean {
        return user != null &&
            user.email.equals("gajanankhirao@gmail.com", ignoreCase = true) &&
            user.isEmailVerified
    }

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val rawName = firebaseUser.displayName?.trim().orEmpty()
                    .ifBlank { firebaseUser.email?.substringBefore('@')?.ifBlank { "Researcher" } ?: "Researcher" }
                    .take(120)
                val parts = rawName.split(" ", limit = 2)
                val firstName = parts.getOrElse(0) { rawName }.ifBlank { "Researcher" }.take(60)
                val lastName = parts.getOrElse(1) { "" }.take(60)
                val email = firebaseUser.email?.trim().orEmpty().ifBlank { "$uid@google.user" }.take(160)

                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "fullName" to rawName,
                    "firstName" to firstName,
                    "lastName" to lastName,
                    "address" to "",
                    "city" to "",
                    "state" to "",
                    "country" to "",
                    "phone" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        val path = "users/$uid"
        return db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeIsAdmin(uid: String): Flow<Boolean> {
        val path = "admins/$uid"
        return db.collection("admins").document(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.exists() || isVerifiedAdminEmail(auth.currentUser)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError, OperationType.GET, path)
                }
                emit(isVerifiedAdminEmail(auth.currentUser))
            }
    }

    suspend fun updateProfile(
        uid: String,
        firstName: String,
        lastName: String,
        address: String,
        city: String,
        state: String,
        country: String,
        phone: String
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val cleanFirst = firstName.trim().take(60)
            require(cleanFirst.isNotEmpty()) { "First name is required." }
            val cleanLast = lastName.trim().take(60)
            val combinedName = "$cleanFirst $cleanLast".trim().take(120)

            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to combinedName,
                    "firstName" to cleanFirst,
                    "lastName" to cleanLast,
                    "address" to address.trim().take(200),
                    "city" to city.trim().take(80),
                    "state" to state.trim().take(80),
                    "country" to country.trim().take(80),
                    "phone" to phone.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeWorkspaceFiles(uid: String, role: String): Flow<List<WorkspaceFile>> {
        val path = "users/$uid/workspace_files"
        return db.collection("users").document(uid).collection("workspace_files")
            .whereEqualTo("role", role)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WorkspaceFile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun addWorkspaceFile(
        uid: String,
        role: String,
        fileName: String,
        sourceLabel: String,
        content: String
    ): Result<WorkspaceFile> {
        var docPath = "users/$uid/workspace_files"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            require(role == "MASTER" || role == "CANDIDATE") { "Invalid file slot role." }
            val cleanName = fileName.trim().ifBlank { "document.txt" }.take(200)
            val cleanSource = sourceLabel.trim().ifBlank { "Device" }.take(40)
            val cleanContent = content.take(120_000)
            require(cleanContent.isNotBlank()) { "Document content must not be empty." }

            val docRef = db.collection("users").document(uid)
                .collection("workspace_files").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to currentUid,
                "role" to role,
                "fileName" to cleanName,
                "sourceLabel" to cleanSource,
                "content" to cleanContent,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            Result.success(
                WorkspaceFile(
                    id = docRef.id,
                    userId = currentUid,
                    role = role,
                    fileName = cleanName,
                    sourceLabel = cleanSource,
                    content = cleanContent,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceFile(uid: String, fileId: String): Result<Unit> {
        val docPath = "users/$uid/workspace_files/$fileId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            require(fileId.isNotBlank()) { "File ID cannot be blank." }
            db.collection("users").document(uid)
                .collection("workspace_files").document(fileId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeReports(uid: String): Flow<List<SavedReport>> {
        val path = "users/$uid/reports"
        return db.collection("users").document(uid).collection("reports")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    SavedReport::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun saveReport(uid: String, report: SavedReport): Result<Unit> {
        var docPath = "users/$uid/reports"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid).collection("reports").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to currentUid,
                "title" to report.title.trim().ifBlank { "Similarity Report" }.take(200),
                "moduleName" to report.moduleName.trim().ifBlank { "Similarity" }.take(120),
                "masterName" to report.masterName.trim().ifBlank { "master" }.take(200),
                "candidateName" to report.candidateName.trim().ifBlank { "candidate" }.take(200),
                "similarityPercent" to report.similarityPercent.coerceIn(0L, 100L),
                "matchCount" to report.matchCount.coerceIn(0L, 10_000L),
                "summaryText" to report.summaryText.take(8000),
                "reportHtml" to report.reportHtml.take(150_000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReport(uid: String, reportId: String): Result<Unit> {
        val docPath = "users/$uid/reports/$reportId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            require(reportId.isNotBlank()) { "Report ID cannot be blank." }
            db.collection("users").document(uid)
                .collection("reports").document(reportId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCommunityPosts(uid: String): Flow<List<CommunityPost>> {
        val path = "community_posts"
        return db.collection(path)
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CommunityPost::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun addCommunityPost(
        authorName: String,
        message: String,
        title: String = "",
        announcement: Boolean = false
    ): Result<Unit> {
        var docPath = "community_posts"
        return try {
            val currentUid = requireUserId()
            val cleanMessage = message.trim().take(4000)
            require(cleanMessage.isNotEmpty()) { "Message cannot be empty." }
            val cleanTitle = title.trim().take(160)
            val cleanAuthor = authorName.trim().ifBlank { "Researcher" }.take(120)

            val docRef = db.collection("community_posts").document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to currentUid,
                "authorName" to cleanAuthor,
                "visibility" to "community",
                "title" to cleanTitle,
                "message" to cleanMessage,
                "announcement" to announcement,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeChatMessages(uid: String): Flow<List<ChatMessage>> {
        val path = "chat_messages"
        return db.collection(path)
            .whereEqualTo("channel", "general")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun sendChatMessage(
        authorName: String,
        message: String,
        attachmentName: String? = null,
        attachmentPreview: String? = null
    ): Result<Unit> {
        var docPath = "chat_messages"
        return try {
            val currentUid = requireUserId()
            val cleanMessage = message.trim().take(4000)
            require(cleanMessage.isNotEmpty()) { "Message cannot be empty." }
            val cleanAuthor = authorName.trim().ifBlank { "Researcher" }.take(120)
            val cleanAttName = attachmentName?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val cleanAttPreview = attachmentPreview?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)

            val docRef = db.collection("chat_messages").document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to currentUid,
                "authorName" to cleanAuthor,
                "channel" to "general",
                "message" to cleanMessage,
                "attachmentName" to cleanAttName,
                "attachmentPreview" to cleanAttPreview,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteTextFile(
        url: String,
        username: String,
        password: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = url.trim()
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
            }
            val requestBuilder = Request.Builder().url(cleanUrl)
            if (username.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(username, password))
            }
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Server returned HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Remote file returned empty content."))
                }
                val name = cleanUrl.substringAfterLast('/').ifBlank { "remote_document.txt" }
                Result.success(name to body.take(80_000))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observePurchaseHistory(uid: String): Flow<List<PurchaseRecord>> {
        val path = "users/$uid/purchases"
        return db.collection("users").document(uid).collection("purchases")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PurchaseRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    data class VerifiedRewardResult(
        val creditsGranted: Int,
        val remainingCredits: Int,
        val verificationMode: String
    )

    private suspend fun postAuthenticatedBackendResponse(
        endpoint: String,
        payload: JSONObject
    ): Pair<Int, JSONObject?> = withContext(Dispatchers.IO) {
        try {
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
                ?: return@withContext (401 to null)
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("$FIREBASE_FUNCTIONS_BASE_URL/$endpoint")
                .header("Authorization", "Bearer $idToken")
                .post(body)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { if (raw.isNotBlank()) JSONObject(raw) else null }.getOrNull()
                resp.code to json
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0 to null
        }
    }

    private suspend fun postAuthenticatedBackend(endpoint: String, payload: JSONObject): Boolean {
        val (code, _) = postAuthenticatedBackendResponse(endpoint, payload)
        return code in 200..299
    }

    suspend fun verifyRewardedAdCredit(
        uid: String,
        rewardNonce: String,
        rewardAmount: Int,
        rewardType: String,
        adUnitId: String
    ): Result<VerifiedRewardResult> {
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val payload = JSONObject().apply {
                put("rewardNonce", rewardNonce.take(120))
                put("rewardAmount", rewardAmount.coerceIn(1, 10))
                put("rewardType", rewardType.take(60))
                put("adUnitId", adUnitId.take(120))
            }

            // Allow up to 3 attempts in case AdMob's SSV webhook arrives just after the ad closes.
            var lastCode = 0
            var lastJson: JSONObject? = null
            for (attempt in 0 until 3) {
                val (code, json) = postAuthenticatedBackendResponse("verifyRewardedAdCredit", payload)
                lastCode = code
                lastJson = json
                if (code in 200..299 && json?.optBoolean("ok", false) == true) {
                    return Result.success(
                        VerifiedRewardResult(
                            creditsGranted = json.optInt("creditsGranted", rewardAmount),
                            remainingCredits = json.optInt("remainingCredits", 0),
                            verificationMode = json.optString("verificationMode", "ADMOB_SSV")
                        )
                    )
                }
                val pendingSsv = code == 202 || (json?.optBoolean("pendingSsv", false) == true)
                if (!pendingSsv || attempt == 2) break
                kotlinx.coroutines.delay(1_200L)
            }

            val serverMessage = lastJson?.optString("error")?.takeIf { it.isNotBlank() }
            val failureMessage = when {
                serverMessage != null -> serverMessage
                lastCode == 404 -> "Deploy Firebase Functions (admobSsvCallback & verifyRewardedAdCredit) to complete server-side reward verification."
                lastCode == 401 -> "Please sign in with Google again to verify your reward."
                else -> "Server verification unavailable right now (HTTP $lastCode). No unverified credits were granted."
            }
            Result.failure(IllegalStateException(failureMessage))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordPurchase(
        uid: String,
        productId: String,
        title: String,
        purchaseType: String,
        formattedPrice: String,
        creditsGranted: Long,
        purchaseTokenHash: String,
        status: String = "VERIFIED",
        purchaseToken: String = ""
    ): Result<Unit> {
        var docPath = "users/$uid/purchases"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val backendPayload = JSONObject().apply {
                put("productId", productId.take(120))
                put("title", title.ifBlank { productId }.take(160))
                put("purchaseType", purchaseType.take(20))
                put("formattedPrice", formattedPrice.take(60))
                put("creditsGranted", creditsGranted.coerceIn(0L, 10_000L))
                put("purchaseTokenHash", purchaseTokenHash.take(160))
                put("purchaseToken", purchaseToken)
            }
            if (postAuthenticatedBackend("verifyPlayPurchase", backendPayload)) {
                return Result.success(Unit)
            }
            val safeDocId = purchaseTokenHash.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)
                .ifBlank { "pur_${System.currentTimeMillis()}" }
            val docRef = db.collection("users").document(uid).collection("purchases").document(safeDocId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }
            val payload = mapOf(
                "userId" to currentUid,
                "productId" to productId.take(120),
                "title" to title.ifBlank { productId }.take(160),
                "purchaseType" to purchaseType.take(20),
                "formattedPrice" to formattedPrice.take(60),
                "creditsGranted" to creditsGranted.coerceIn(0L, 10_000L),
                "purchaseTokenHash" to purchaseTokenHash.ifBlank { safeDocId }.take(160),
                "status" to status.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeBillingEntitlement(uid: String): Flow<BillingEntitlement?> {
        val path = "users/$uid/entitlements/billing_state"
        return db.collection("users").document(uid).collection("entitlements").document("billing_state")
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    BillingEntitlement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                emit(null)
            }
    }

    suspend fun syncBillingEntitlement(
        uid: String,
        remainingCredits: Long,
        activePlanId: String,
        proActive: Boolean
    ): Result<Unit> {
        val docPath = "users/$uid/entitlements/billing_state"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val payload = mapOf(
                "userId" to currentUid,
                "remainingCredits" to remainingCredits.coerceIn(0L, 100_000L),
                "activePlanId" to activePlanId.ifBlank { "FREE" }.take(120),
                "proActive" to proActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("entitlements").document("billing_state")
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnAccount(uid: String): Result<Unit> {
        val userDocPath = "users/$uid"
        return try {
            val currentUser = auth.currentUser
                ?: throw IllegalStateException("No signed-in user found.")
            check(currentUser.uid == uid) { "Signed-in user mismatch." }

            if (postAuthenticatedBackend("deleteUserAccount", JSONObject())) {
                return Result.success(Unit)
            }

            val userDocRef = db.collection("users").document(uid)
            val subcollections = listOf("workspace_files", "reports", "purchases", "entitlements", "reward_events")
            for (sub in subcollections) {
                val docs = userDocRef.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            userDocRef.delete().await()
            currentUser.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDocPath)
            Result.failure(e)
        }
    }
}
