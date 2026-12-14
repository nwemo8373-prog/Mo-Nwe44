package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "ar",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(80).ifBlank { "Creator" },
        "preferredLanguage" to if (preferredLanguage == "en") "en" else "ar",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CreatorProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String? = null,
    val totalVideos: Long = 0L,
    val totalViews: Long = 0L,
    val totalDownloads: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toWriteMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(80).ifBlank { "Creator" },
        "bio" to bio?.take(300),
        "totalVideos" to totalVideos.coerceAtLeast(0L),
        "totalViews" to totalViews.coerceAtLeast(0L),
        "totalDownloads" to totalDownloads.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class VideoProjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val style: String = VideoStyle.PENCIL_ANIME.name,
    val status: String = ProjectStatus.DRAFT.name,
    val privacy: String = PrivacyLevel.PRIVATE.name,
    val aspectRatio: String = AspectRatioOption.RATIO_16_9.name,
    val quality: String = VideoQuality.HD_720P.name,
    val durationSec: Long = 60L,
    val scriptSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(160).ifBlank { "Untitled Video" },
        "description" to description.take(1000),
        "style" to (VideoStyle.entries.firstOrNull { it.name == style } ?: VideoStyle.PENCIL_ANIME).name,
        "status" to (ProjectStatus.entries.firstOrNull { it.name == status } ?: ProjectStatus.DRAFT).name,
        "privacy" to (PrivacyLevel.entries.firstOrNull { it.name == privacy } ?: PrivacyLevel.PRIVATE).name,
        "aspectRatio" to (AspectRatioOption.entries.firstOrNull { it.name == aspectRatio } ?: AspectRatioOption.RATIO_16_9).name,
        "quality" to (VideoQuality.entries.firstOrNull { it.name == quality } ?: VideoQuality.HD_720P).name,
        "durationSec" to durationSec.coerceIn(5L, 600L),
        "scriptSummary" to scriptSummary?.take(8000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class PublicVideoDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val creatorName: String = "",
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val style: String = VideoStyle.PENCIL_ANIME.name,
    val privacy: String = PrivacyLevel.PUBLIC.name,
    val aspectRatio: String = AspectRatioOption.RATIO_16_9.name,
    val quality: String = VideoQuality.HD_720P.name,
    val durationSec: Long = 60L,
    val repostedFromSlug: String? = null,
    val viewsCount: Long = 0L,
    val downloadsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "creatorName" to creatorName.take(80).ifBlank { "NEGM Creator" },
        "slug" to slug.replace(Regex("[^a-zA-Z0-9_\\-]"), "-").take(120),
        "title" to title.take(160).ifBlank { "NEGM Video" },
        "description" to description.take(1000),
        "category" to category.take(80).ifBlank { "AI Video" },
        "style" to (VideoStyle.entries.firstOrNull { it.name == style } ?: VideoStyle.PENCIL_ANIME).name,
        "privacy" to if (privacy == PrivacyLevel.UNLISTED.name) PrivacyLevel.UNLISTED.name else PrivacyLevel.PUBLIC.name,
        "aspectRatio" to (AspectRatioOption.entries.firstOrNull { it.name == aspectRatio } ?: AspectRatioOption.RATIO_16_9).name,
        "quality" to (VideoQuality.entries.firstOrNull { it.name == quality } ?: VideoQuality.HD_720P).name,
        "durationSec" to durationSec.coerceIn(5L, 600L),
        "repostedFromSlug" to repostedFromSlug?.replace(Regex("[^a-zA-Z0-9_\\-]"), "-")?.take(120),
        "viewsCount" to viewsCount.coerceAtLeast(0L),
        "downloadsCount" to downloadsCount.coerceAtLeast(0L),
        "sharesCount" to sharesCount.coerceAtLeast(0L),
        "likesCount" to likesCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class VideoCommentDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "authorName" to authorName.take(80).ifBlank { "NEGM Creator" },
        "text" to text.take(600).ifBlank { "Nice video!" },
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class SketchPresetDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val preset: String = SketchFilterPreset.GRAPHITE_PENCIL.name,
    val lineStrength: Double = 1.15,
    val contrast: Double = 1.2,
    val textureIntensity: Double = 0.45,
    val invertInk: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name.take(60).ifBlank { "Custom Sketch" },
        "preset" to (SketchFilterPreset.entries.firstOrNull { it.name == preset } ?: SketchFilterPreset.GRAPHITE_PENCIL).name,
        "lineStrength" to lineStrength.coerceIn(0.3, 2.2),
        "contrast" to contrast.coerceIn(0.5, 2.4),
        "textureIntensity" to textureIntensity.coerceIn(0.0, 1.0),
        "invertInk" to invertInk,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AdminLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val level: String = "INFO",
    val source: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
