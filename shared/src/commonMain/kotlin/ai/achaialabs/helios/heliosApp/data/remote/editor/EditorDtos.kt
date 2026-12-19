package ai.achaialabs.helios.heliosApp.data.remote.editor

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class PromptAvailabilityDto(
    @SerialName("prompt_id") val promptId: String,
    val available: Boolean = false,
    val title: String? = null,
    @SerialName("max_upload_mb") val maxUploadMb: Int? = null,
    @SerialName("max_video_seconds") val maxVideoSeconds: Int? = null
)

@Serializable
data class PromptAvailabilityBatchDto(
    @SerialName("available_prompt_ids") val availablePromptIds: List<String> = emptyList()
)

@Serializable
data class UsageDto(
    @SerialName("active_jobs") val activeJobs: Int = 0,
    @SerialName("max_active_jobs") val maxActiveJobs: Int = 1,
    @SerialName("jobs_last_24h") val jobsLast24h: Int = 0,
    @SerialName("max_jobs_per_day") val maxJobsPerDay: Int = 0,
    @SerialName("remaining_today") val remainingToday: Int = 0,
    @SerialName("daily_limit_resets_at") val dailyLimitResetsAt: String? = null,
    @SerialName("max_upload_mb") val maxUploadMb: Int = 500,
    @SerialName("max_video_seconds") val maxVideoSeconds: Int = 180,
    @SerialName("retention_days") val retentionDays: Int = 7
)

@Serializable
data class ProgressDto(
    val step: Int = 0,
    @SerialName("total_steps") val totalSteps: Int = 0,
    val label: String? = null,
    val stage: String? = null
)

@Serializable
data class VideoDto(
    val version: Int = 1,
    val url: String,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("download_url_expires_at") val downloadUrlExpiresAt: String? = null,
    val duration: Double? = null,
    val width: Int? = null,
    val height: Int? = null,
    @SerialName("file_size") val fileSize: Long? = null
)

@Serializable
data class AppJobDto(
    val id: String,
    @SerialName("prompt_id") val promptId: String? = null,
    val title: String? = null,
    val status: String,
    val progress: ProgressDto? = null,
    @SerialName("queue_position") val queuePosition: Int? = null,
    val error: String? = null,
    @SerialName("can_retry") val canRetry: Boolean = false,
    val video: VideoDto? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("poll_after_seconds") val pollAfterSeconds: Int? = null
)

@Serializable
data class JobListDto(
    val items: List<AppJobDto> = emptyList(),
    val usage: UsageDto? = null
)

@Serializable
data class ErrorBody(
    val code: String = "error",
    val message: String = "Something went wrong",
    val details: JsonObject? = null
)

@Serializable
data class ErrorEnvelope(val error: ErrorBody)
