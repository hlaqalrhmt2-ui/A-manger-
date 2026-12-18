package com.example.data

enum class DownloadMediaType(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All"),
    VIDEO("فيديو", "Video"),
    AUDIO("صوت", "Audio"),
    IMAGE("صور", "Images"),
    ARCHIVE("مضغوط", "Archives"),
    DOCUMENT("مستندات", "Docs"),
    APK("تطبيقات APK", "APKs"),
    OTHER("أخرى", "Other")
}

enum class DownloadStatus(val labelAr: String, val labelEn: String) {
    QUEUED("في الانتظار", "Queued"),
    PROBING("فحص الخادم...", "Probing..."),
    DOWNLOADING("جاري التحميل", "Downloading"),
    PAUSED("متوقف مؤقتاً", "Paused"),
    MERGING("تجميع وحفظ...", "Saving..."),
    COMPLETED("مكتمل", "Completed"),
    FAILED("تعذر التحميل", "Failed")
}

data class DownloadSegmentState(
    val index: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L,
    val isDone: Boolean = false
) {
    val totalLength: Long
        get() = if (endByte >= startByte) (endByte - startByte + 1L) else 0L

    val currentOffset: Long
        get() = startByte + downloadedBytes
}

data class DownloadTask(
    val id: String,
    val url: String,
    val refererUrl: String = "",
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val mediaType: DownloadMediaType = DownloadMediaType.OTHER,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val requestedConnections: Int = 32,
    val activeConnections: Int = 0,
    val supportsRanges: Boolean = false,
    val localUriString: String? = null,
    val savedDisplayPath: String = "",
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val segments: List<DownloadSegmentState> = emptyList()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class DetectedWebMedia(
    val id: String,
    val url: String,
    val title: String,
    val mediaType: DownloadMediaType,
    val mimeType: String,
    val sourcePageUrl: String,
    val estimatedSizeBytes: Long = -1L,
    val detectedAtMs: Long = System.currentTimeMillis()
)
