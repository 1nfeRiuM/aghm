package infer.aghm.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<ReleaseAsset> = emptyList(),
)

@Serializable
data class ReleaseAsset(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(
        val version: String,
        val releaseNotes: String,
        val apkUrl: String?,
        val htmlUrl: String,
        val apkSizeBytes: Long,
    ) : UpdateUiState
    data class Downloading(val progress: Float, val version: String) : UpdateUiState
    data class ReadyToInstall(val filePath: String, val version: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}
