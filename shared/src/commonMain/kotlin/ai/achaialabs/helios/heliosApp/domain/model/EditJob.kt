package ai.achaialabs.helios.heliosApp.domain.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Where an AI video edit is. Unknown server values map to [Processing]. */
@Serializable
enum class EditJobStatus {
    Uploading, Queued, Processing, Cancelling, Completed, Failed, Cancelled, Expired;

    val isRunning: Boolean get() = this == Uploading || this == Queued || this == Processing || this == Cancelling
    val isFinished: Boolean get() = !isRunning

    companion object {
        fun fromApi(value: String): EditJobStatus = when (value.lowercase()) {
            "queued" -> Queued
            "processing" -> Processing
            "cancelling" -> Cancelling
            "completed" -> Completed
            "failed" -> Failed
            "cancelled" -> Cancelled
            "expired" -> Expired
            else -> Processing
        }
    }
}

data class EditVideo(
    /** Stream with the Bearer header. */
    val url: String,
    /** No header needed, valid about an hour. */
    val downloadUrl: String?,
    val downloadUrlExpiresAt: Instant?,
    val durationSeconds: Double?,
    val width: Int?,
    val height: Int?,
    val fileSize: Long?
)

data class EditJob(
    val id: String,
    val promptId: String?,
    val title: String,
    val status: EditJobStatus,
    val progressLabel: String? = null,
    val step: Int = 0,
    val totalSteps: Int = 0,
    val stage: String? = null,
    val queuePosition: Int? = null,
    val error: String? = null,
    val canRetry: Boolean = false,
    val video: EditVideo? = null,
    val createdAt: Instant? = null,
    val expiresAt: Instant? = null,
    /** Poll again after this many seconds; null = finished. */
    val pollAfterSeconds: Int? = null,
    /** Upload progress 0..1 while [status] is Uploading. */
    val uploadProgress: Float? = null
)

data class EditUsage(
    val activeJobs: Int,
    val maxActiveJobs: Int,
    val remainingToday: Int,
    val maxJobsPerDay: Int,
    val dailyLimitResetsAt: Instant?,
    val maxUploadMb: Int,
    val maxVideoSeconds: Int,
    val retentionDays: Int
) {
    val canStartNow: Boolean get() = remainingToday > 0 && activeJobs < maxActiveJobs
}

data class EditStyle(
    val promptId: String,
    val title: String,
    val maxUploadMb: Int,
    val maxVideoSeconds: Int
)

/** A video the user picked, described without loading it into memory. */
data class PickedVideo(
    /** Platform reference (content:// Uri on Android). Never logged. */
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long?,
    val durationSeconds: Double?
)

/**
 * The reel's own style, sent with the upload so reels without an admin-linked style
 * can still be edited "like that". The server ignores it when a style is linked.
 */
data class EditStyleHint(
    val title: String,
    val notes: String?,
    val referenceUrl: String?
) {
    companion object {
        /** Keeps the upload URL (and WorkManager's 10 KB input) small. */
        const val MAX_NOTES = 1800
    }
}
