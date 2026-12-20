package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val email: String = "",
    val fullName: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val country: String = "",
    val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "MASTER",
    val fileName: String = "",
    val sourceLabel: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val moduleName: String = "",
    val masterName: String = "",
    val candidateName: String = "",
    val similarityPercent: Long = 0L,
    val matchCount: Long = 0L,
    val summaryText: String = "",
    val reportHtml: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val visibility: String = "community",
    val title: String = "",
    val message: String = "",
    val announcement: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val channel: String = "general",
    val message: String = "",
    val attachmentName: String? = null,
    val attachmentPreview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val title: String = "",
    val purchaseType: String = "INAPP",
    val formattedPrice: String = "",
    val creditsGranted: Long = 0L,
    val purchaseTokenHash: String = "",
    val status: String = "VERIFIED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillingEntitlement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val remainingCredits: Long = 10L,
    val activePlanId: String = "FREE",
    val proActive: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
