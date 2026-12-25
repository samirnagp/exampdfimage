package website.easypdf.app.data

import android.graphics.Bitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExamId(val displayName: String, val fullName: String, val summaryRange: String) {
    IBPS("IBPS", "Institute of Banking Personnel Selection", "Photo & Sign · 10–50 KB"),
    UPSC("UPSC", "Union Public Service Commission", "Photo & Sign · 20–200 KB"),
    SSC("SSC", "Staff Selection Commission", "Photo & Sign · 10–50 KB"),
}

enum class AssetKind(val label: String, val fileTag: String) {
    PHOTO("Photograph", "Photo"),
    SIGNATURE("Signature", "Sign"),
}

enum class FitMode(val label: String) {
    COVER("Cover"),
    CONTAIN("Contain"),
    STRETCH("Stretch"),
}

enum class AppTab {
    HOME,
    UPLOAD,
    DOWNLOADS,
}

enum class PreviewMode(val label: String) {
    CROP("Crop"),
    OUTPUT("Output"),
    ORIGINAL("Original"),
}

data class CropBox(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)
    val isFullFrame: Boolean
        get() = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f
}

data class SizePreset(
    val label: String,
    val width: Int,
    val height: Int,
)

data class AssetSpec(
    val kind: AssetKind,
    val width: Int,
    val height: Int,
    val minKB: Int,
    val maxKB: Int,
    val aspectNote: String,
    val guidelines: List<String>,
    val altSizes: List<SizePreset>,
)

data class ExamConfig(
    val id: ExamId,
    val disclaimerNote: String,
    val photo: AssetSpec,
    val signature: AssetSpec,
)

data class EditSettings(
    val width: Int,
    val height: Int,
    val minKB: Int,
    val maxKB: Int,
    val fitMode: FitMode,
    val cropBox: CropBox = CropBox(),
    val lockCropAspect: Boolean = true,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val rotation: Int = 0,
    val brightness: Int = 100,
    val contrast: Int = 100,
    val autoCleanBackground: Boolean = false,
    val whitenPaper: Boolean = false,
    val threshold: Int = 185,
    val cleanupStrength: Int = 70, // 0..100 for photo background leveling / signature shadow removal
    val addDateStamp: Boolean = false,
    val stampName: String = "",
    val stampDate: String = todayDateString(),
)

data class ProcessedAsset(
    val bytes: ByteArray,
    val previewBitmap: Bitmap,
    val width: Int,
    val height: Int,
    val sizeKB: Float,
    val paddedToMin: Boolean,
    val withinLimit: Boolean,
    val limitStatus: LimitStatus,
    val filename: String,
)

enum class LimitStatus {
    OK,
    UNDER,
    OVER,
}

data class SavedDownload(
    val id: String,
    val examId: ExamId,
    val kind: AssetKind,
    val filename: String,
    val filePath: String,
    val width: Int,
    val height: Int,
    val sizeKB: Float,
    val createdAt: Long,
)

fun todayDateString(): String {
    return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
}

object ExamPresets {
    val IBPS = ExamConfig(
        id = ExamId.IBPS,
        disclaimerNote = "Standard IBPS PO / Clerk / RRB dimensions. Verify exact limits in your current notification.",
        photo = AssetSpec(
            kind = AssetKind.PHOTO,
            width = 200,
            height = 230,
            minKB = 20,
            maxKB = 50,
            aspectNote = "4.5 cm × 3.5 cm portrait",
            guidelines = listOf(
                "Recent color passport photo on a plain light background",
                "Face centered, looking straight without dark glasses or cap",
                "JPEG format strictly between 20 KB and 50 KB",
            ),
            altSizes = listOf(
                SizePreset("200 × 230 px", 200, 230),
                SizePreset("350 × 400 px", 350, 400),
            ),
        ),
        signature = AssetSpec(
            kind = AssetKind.SIGNATURE,
            width = 140,
            height = 60,
            minKB = 10,
            maxKB = 20,
            aspectNote = "Wide landscape strip",
            guidelines = listOf(
                "Sign on plain white paper using a black ink pen",
                "Signature in all CAPITAL letters is usually rejected",
                "JPEG format strictly between 10 KB and 20 KB",
            ),
            altSizes = listOf(
                SizePreset("140 × 60 px", 140, 60),
                SizePreset("280 × 120 px", 280, 120),
            ),
        ),
    )

    val UPSC = ExamConfig(
        id = ExamId.UPSC,
        disclaimerNote = "Standard UPSC OTR photo & signature presets. Check your exam notification for any new rules.",
        photo = AssetSpec(
            kind = AssetKind.PHOTO,
            width = 350,
            height = 350,
            minKB = 20,
            maxKB = 200,
            aspectNote = "1:1 square (350–1000 px)",
            guidelines = listOf(
                "Plain white background with 3/4 of the frame showing your face",
                "Optional name & date stamp available below if required",
                "JPEG format between 20 KB and 200 KB",
            ),
            altSizes = listOf(
                SizePreset("350 × 350 px", 350, 350),
                SizePreset("550 × 550 px", 550, 550),
                SizePreset("350 × 450 px", 350, 450),
            ),
        ),
        signature = AssetSpec(
            kind = AssetKind.SIGNATURE,
            width = 350,
            height = 350,
            minKB = 20,
            maxKB = 200,
            aspectNote = "1:1 square or wide crop",
            guidelines = listOf(
                "Clear dark ink signature on unlined white paper",
                "Keep margins even so strokes are not clipped",
                "JPEG format between 20 KB and 200 KB",
            ),
            altSizes = listOf(
                SizePreset("350 × 350 px", 350, 350),
                SizePreset("500 × 200 px", 500, 200),
                SizePreset("700 × 300 px", 700, 300),
            ),
        ),
    )

    val SSC = ExamConfig(
        id = ExamId.SSC,
        disclaimerNote = "Standard SSC CGL / CHSL / MTS / GD presets. Double-check current portal instructions before uploading.",
        photo = AssetSpec(
            kind = AssetKind.PHOTO,
            width = 200,
            height = 240,
            minKB = 20,
            maxKB = 50,
            aspectNote = "3.5 cm × 4.5 cm portrait",
            guidelines = listOf(
                "Straight-facing portrait with plain light background",
                "Both ears clearly visible; no spectacles or cap",
                "JPEG format between 20 KB and 50 KB",
            ),
            altSizes = listOf(
                SizePreset("200 × 240 px", 200, 240),
                SizePreset("276 × 354 px", 276, 354),
            ),
        ),
        signature = AssetSpec(
            kind = AssetKind.SIGNATURE,
            width = 140,
            height = 60,
            minKB = 10,
            maxKB = 20,
            aspectNote = "4.0 cm × 2.0 cm strip",
            guidelines = listOf(
                "Horizontal signature in blue or black ink on white paper",
                "Avoid shadows and blurry camera angles",
                "JPEG format strictly between 10 KB and 20 KB",
            ),
            altSizes = listOf(
                SizePreset("140 × 60 px", 140, 60),
                SizePreset("240 × 120 px", 240, 120),
            ),
        ),
    )

    val all: List<ExamConfig> = listOf(IBPS, UPSC, SSC)

    fun forId(id: ExamId): ExamConfig = when (id) {
        ExamId.IBPS -> IBPS
        ExamId.UPSC -> UPSC
        ExamId.SSC -> SSC
    }

    fun defaultSettings(examId: ExamId, kind: AssetKind): EditSettings {
        val spec = forId(examId).let { if (kind == AssetKind.PHOTO) it.photo else it.signature }
        return EditSettings(
            width = spec.width,
            height = spec.height,
            minKB = spec.minKB,
            maxKB = spec.maxKB,
            fitMode = if (kind == AssetKind.SIGNATURE) FitMode.CONTAIN else FitMode.COVER,
            cropBox = CropBox(),
            lockCropAspect = kind == AssetKind.PHOTO,
            contrast = if (kind == AssetKind.SIGNATURE) 122 else 100,
            autoCleanBackground = kind == AssetKind.SIGNATURE,
            whitenPaper = kind == AssetKind.SIGNATURE,
            cleanupStrength = if (kind == AssetKind.SIGNATURE) 75 else 60,
        )
    }
}
