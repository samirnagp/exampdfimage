package website.easypdf.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import website.easypdf.app.data.AssetKind
import website.easypdf.app.data.CropBox
import website.easypdf.app.data.EditSettings
import website.easypdf.app.data.ExamId
import website.easypdf.app.data.ExamPresets
import website.easypdf.app.data.FitMode
import website.easypdf.app.data.LimitStatus
import website.easypdf.app.data.PreviewMode
import website.easypdf.app.data.ProcessedAsset
import website.easypdf.app.engine.ImageProcessor
import website.easypdf.app.engine.PdfBuilder
import website.easypdf.app.engine.PdfSheetItem
import website.easypdf.app.engine.StorageHelper
import website.easypdf.app.ui.components.VisualCropBox
import website.easypdf.app.ui.theme.EasyPdfColors
import java.io.File
import java.util.Locale

private fun createTempCameraUri(context: Context): Uri {
    val camDir = File(context.cacheDir, "camera")
    if (!camDir.exists()) camDir.mkdirs()
    val file = File(camDir, "scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun ExamUploadScreen(
    contentPadding: PaddingValues,
    selectedExam: ExamId,
    onChangeExam: (ExamId) -> Unit,
    onBackHome: () -> Unit,
    onHistoryUpdated: () -> Unit,
) {
    val c = EasyPdfColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val examConfig = ExamPresets.forId(selectedExam)

    var activeKind by remember { mutableStateOf(AssetKind.PHOTO) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var signBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var photoSettings by remember(selectedExam) {
        mutableStateOf(ExamPresets.defaultSettings(selectedExam, AssetKind.PHOTO))
    }
    var signSettings by remember(selectedExam) {
        mutableStateOf(ExamPresets.defaultSettings(selectedExam, AssetKind.SIGNATURE))
    }

    var photoProcessed by remember { mutableStateOf<ProcessedAsset?>(null) }
    var signProcessed by remember { mutableStateOf<ProcessedAsset?>(null) }
    var previewMode by remember { mutableStateOf(PreviewMode.CROP) }
    var showCustomLimits by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val currentBitmap = if (activeKind == AssetKind.PHOTO) photoBitmap else signBitmap
    val currentSettings = if (activeKind == AssetKind.PHOTO) photoSettings else signSettings
    val currentProcessed = if (activeKind == AssetKind.PHOTO) photoProcessed else signProcessed
    val currentSpec = if (activeKind == AssetKind.PHOTO) examConfig.photo else examConfig.signature

    val latestSettings by rememberUpdatedState(currentSettings)
    val latestActiveKind by rememberUpdatedState(activeKind)

    fun updateSettings(next: EditSettings) {
        if (latestActiveKind == AssetKind.PHOTO) photoSettings = next else signSettings = next
    }

    // Apply smart initial crop whenever a new image is scanned or picked
    fun applyLoadedBitmap(bmp: Bitmap, targetKind: AssetKind, fromCamera: Boolean) {
        scope.launch {
            val initialSettings = if (targetKind == AssetKind.PHOTO) photoSettings else signSettings
            val smartCrop = withContext(Dispatchers.Default) {
                if (targetKind == AssetKind.SIGNATURE) {
                    ImageProcessor.autoDetectSignatureCrop(bmp)
                } else {
                    ImageProcessor.centeredAspectCrop(
                        imageWidth = bmp.width,
                        imageHeight = bmp.height,
                        targetWidth = initialSettings.width,
                        targetHeight = initialSettings.height,
                    )
                }
            }
            if (targetKind == AssetKind.PHOTO) {
                photoBitmap = bmp
                photoSettings = initialSettings.copy(cropBox = smartCrop, rotation = 0, zoom = 1f, panX = 0f, panY = 0f)
            } else {
                signBitmap = bmp
                signSettings = initialSettings.copy(
                    cropBox = smartCrop,
                    rotation = 0,
                    zoom = 1f,
                    panX = 0f,
                    panY = 0f,
                    autoCleanBackground = true,
                    whitenPaper = true,
                )
            }
            previewMode = PreviewMode.CROP
            statusMessage = if (fromCamera) {
                if (targetKind == AssetKind.SIGNATURE) "Scanned! Signature box auto-detected." else "Scanned! Adjust crop box to frame your face."
            } else null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val targetKind = latestActiveKind
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageProcessor.decodeOrientedBitmap(context, uri)
                }
                if (decoded != null) {
                    applyLoadedBitmap(decoded, targetKind, fromCamera = false)
                } else {
                    statusMessage = "Could not load that image. Please try a JPG or PNG."
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            val targetKind = latestActiveKind
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageProcessor.decodeOrientedBitmap(context, uri)
                }
                if (decoded != null) {
                    applyLoadedBitmap(decoded, targetKind, fromCamera = true)
                } else {
                    statusMessage = "Camera scan failed to decode. Please try again."
                }
            }
        }
    }

    fun launchCameraScan() {
        runCatching {
            val uri = createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            statusMessage = "Could not open camera on this device."
        }
    }

    // Reprocess rotated preview for VisualCropBox
    val rotatedSource = remember(currentBitmap, currentSettings.rotation) {
        currentBitmap?.let { ImageProcessor.rotateBitmap(it, currentSettings.rotation) }
    }

    // Reprocess Photo on change
    LaunchedEffect(photoBitmap, photoSettings, selectedExam) {
        val bmp = photoBitmap ?: run {
            photoProcessed = null
            return@LaunchedEffect
        }
        delay(80)
        val result = withContext(Dispatchers.Default) {
            ImageProcessor.processBitmap(bmp, selectedExam, AssetKind.PHOTO, photoSettings)
        }
        photoProcessed = result
    }

    // Reprocess Signature on change
    LaunchedEffect(signBitmap, signSettings, selectedExam) {
        val bmp = signBitmap ?: run {
            signProcessed = null
            return@LaunchedEffect
        }
        delay(80)
        val result = withContext(Dispatchers.Default) {
            ImageProcessor.processBitmap(bmp, selectedExam, AssetKind.SIGNATURE, signSettings)
        }
        signProcessed = result
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Back link & title
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onBackHome() }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = c.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "All exams",
                    color = c.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "${selectedExam.displayName} photo & signature",
                color = c.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = examConfig.disclaimerNote,
                color = c.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }

        // Exam Switcher Segmented Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceContainer)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ExamId.entries.forEach { exam ->
                val isActive = exam == selectedExam
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) c.accentOrange else Color.Transparent)
                        .clickable { onChangeExam(exam) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = exam.displayName,
                        color = if (isActive) c.onAccentOrange else c.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Combined PDF Export Banner when both ready
        if (photoProcessed != null && signProcessed != null) {
            Surface(
                color = c.surfaceLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = c.success,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Both ${selectedExam.displayName} files ready",
                                color = c.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Photo ${fmtKb(photoProcessed!!.sizeKB)} · Sign ${fmtKb(signProcessed!!.sizeKB)}",
                                color = c.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val p = photoProcessed ?: return@Button
                            val s = signProcessed ?: return@Button
                            val pdf = PdfBuilder.buildPdfBytes(
                                title = "${selectedExam.displayName} — Photo & Signature Sheet",
                                subtitle = selectedExam.fullName,
                                items = listOf(
                                    PdfSheetItem("Photograph", "${p.width}×${p.height} px  |  ${fmtKb(p.sizeKB)}", p.previewBitmap),
                                    PdfSheetItem("Signature", "${s.width}×${s.height} px  |  ${fmtKb(s.sizeKB)}", s.previewBitmap),
                                ),
                            )
                            val ok = StorageHelper.exportToDownloads(
                                context,
                                pdf,
                                "${selectedExam.displayName}_Photo_and_Sign_Sheet.pdf",
                                "application/pdf",
                            )
                            StorageHelper.saveToHistory(context, selectedExam, AssetKind.PHOTO, p)
                            StorageHelper.saveToHistory(context, selectedExam, AssetKind.SIGNATURE, s)
                            onHistoryUpdated()
                            statusMessage = if (ok) "Combined PDF saved to Downloads/EasyPDF" else "Could not export PDF"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentOrange),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Combined PDF")
                    }
                }
            }
        }

        // Photo vs Signature Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceContainer)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                Pair(AssetKind.PHOTO, photoProcessed != null),
                Pair(AssetKind.SIGNATURE, signProcessed != null),
            ).forEach { (kind, ready) ->
                val isActive = kind == activeKind
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) c.surfaceLowest else Color.Transparent)
                        .clickable {
                            activeKind = kind
                            previewMode = if ((if (kind == AssetKind.PHOTO) photoBitmap else signBitmap) != null) {
                                PreviewMode.OUTPUT
                            } else {
                                PreviewMode.CROP
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = kind.label,
                        color = if (isActive) c.onSurface else c.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (ready) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Ready",
                            tint = c.success,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Main Editor Card
        Surface(
            color = c.surfaceLowest,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp)),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = currentSpec.kind.label,
                            color = c.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${currentSettings.width}×${currentSettings.height} px · ${currentSettings.minKB}–${currentSettings.maxKB} KB · JPG",
                            color = c.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRules = !showRules }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Rules", color = c.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Icon(
                            imageVector = if (showRules) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (showRules) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceLow)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        currentSpec.guidelines.forEach { rule ->
                            Text("• $rule", color = c.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }

                if (currentBitmap == null || rotatedSource == null) {
                    // Empty State: Camera Scan + Gallery Pick
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surfaceLow)
                            .border(1.5.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Add your ${currentSpec.kind.label.lowercase()}",
                            color = c.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Scan clearly with your camera or choose a saved photo · ${currentSpec.aspectNote}",
                            color = c.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )

                        Button(
                            onClick = { launchCameraScan() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (activeKind == AssetKind.SIGNATURE) "Scan signature with camera" else "Take photo with camera",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Choose from gallery", color = c.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    // Preview Mode Selector: Crop / Output / Original
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceLow)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        PreviewMode.entries.forEach { mode ->
                            val isActive = previewMode == mode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) c.surfaceLowest else Color.Transparent)
                                    .clickable { previewMode = mode },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (mode == PreviewMode.CROP) {
                                    Icon(
                                        Icons.Rounded.Crop,
                                        contentDescription = null,
                                        tint = if (isActive) c.onSurface else c.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isActive) c.onSurface else c.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Active Preview Surface
                    when (previewMode) {
                        PreviewMode.CROP -> {
                            VisualCropBox(
                                bitmap = rotatedSource,
                                cropBox = currentSettings.cropBox,
                                targetAspectRatio = currentSettings.width.toFloat() / currentSettings.height.toFloat().coerceAtLeast(1f),
                                lockAspect = currentSettings.lockCropAspect,
                                accentColor = c.accentOrange,
                                onCropChange = { nextCrop ->
                                    updateSettings(currentSettings.copy(cropBox = nextCrop))
                                },
                            )

                            // Crop Helper Toolbar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            updateSettings(currentSettings.copy(lockCropAspect = !currentSettings.lockCropAspect))
                                        }
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (currentSettings.lockCropAspect) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = c.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (currentSettings.lockCropAspect) "Ratio locked" else "Free crop",
                                        color = c.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (activeKind == AssetKind.SIGNATURE) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val detected = withContext(Dispatchers.Default) {
                                                        ImageProcessor.autoDetectSignatureCrop(rotatedSource)
                                                    }
                                                    updateSettings(currentSettings.copy(cropBox = detected))
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp),
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.primary, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Auto-fit", fontSize = 12.sp, color = c.primary)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                val centered = ImageProcessor.centeredAspectCrop(
                                                    rotatedSource.width,
                                                    rotatedSource.height,
                                                    currentSettings.width,
                                                    currentSettings.height,
                                                )
                                                updateSettings(currentSettings.copy(cropBox = centered))
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp),
                                        ) {
                                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = c.primary, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Center", fontSize = 12.sp, color = c.primary)
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            updateSettings(currentSettings.copy(cropBox = CropBox()))
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp),
                                    ) {
                                        Text("Full", fontSize = 12.sp, color = c.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        PreviewMode.OUTPUT -> {
                            val aspect = (currentSettings.width.toFloat() / currentSettings.height.toFloat()).coerceIn(0.4f, 4f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surfaceLow)
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = (currentProcessed?.previewBitmap ?: rotatedSource).asImageBitmap(),
                                    contentDescription = "Final output preview",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxWidth(if (activeKind == AssetKind.SIGNATURE) 0.94f else 0.65f)
                                        .aspectRatio(aspect)
                                        .background(Color.White),
                                )
                            }
                        }

                        PreviewMode.ORIGINAL -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surfaceLow)
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = currentBitmap.asImageBitmap(),
                                    contentDescription = "Original capture",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                )
                            }
                        }
                    }

                    // Live Size Validation Strip
                    currentProcessed?.let { result ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${result.width}×${result.height} px · ${fmtKb(result.sizeKB)} · JPG",
                                color = c.onSurface,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            val isOk = result.limitStatus == LimitStatus.OK
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isOk) c.success else c.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isOk) "Within limit" else if (result.limitStatus == LimitStatus.UNDER) "Below min" else "Above max",
                                    color = if (isOk) c.success else c.error,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    // Primary Download Actions
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val res = currentProcessed ?: return@Button
                                val ok = StorageHelper.exportToDownloads(
                                    context,
                                    res.bytes,
                                    res.filename,
                                    "image/jpeg",
                                )
                                StorageHelper.saveToHistory(context, selectedExam, activeKind, res)
                                onHistoryUpdated()
                                statusMessage = if (ok) "Saved ${res.filename} to Downloads/EasyPDF" else "Could not save file"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download JPG", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                val res = currentProcessed ?: return@OutlinedButton
                                val pdfBytes = PdfBuilder.buildPdfBytes(
                                    title = "${selectedExam.displayName} — ${currentSpec.kind.label}",
                                    subtitle = "${res.width}×${res.height} px · ${fmtKb(res.sizeKB)}",
                                    items = listOf(
                                        PdfSheetItem(
                                            "${selectedExam.displayName} ${currentSpec.kind.label}",
                                            "${res.width}×${res.height} px  |  ${fmtKb(res.sizeKB)}",
                                            res.previewBitmap,
                                        )
                                    ),
                                )
                                val pdfName = res.filename.replace(".jpg", ".pdf")
                                val ok = StorageHelper.exportToDownloads(
                                    context,
                                    pdfBytes,
                                    pdfName,
                                    "application/pdf",
                                )
                                StorageHelper.saveToHistory(context, selectedExam, activeKind, res)
                                onHistoryUpdated()
                                statusMessage = if (ok) "Saved $pdfName to Downloads/EasyPDF" else "Could not save PDF"
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(46.dp),
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF", color = c.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Re-scan / Gallery / Remove row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { launchCameraScan() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan", fontSize = 13.sp, color = c.primary)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gallery", fontSize = 13.sp, color = c.primary)
                        }
                        IconButton(onClick = {
                            if (activeKind == AssetKind.PHOTO) {
                                photoBitmap = null
                                photoProcessed = null
                            } else {
                                signBitmap = null
                                signProcessed = null
                            }
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = c.error)
                        }
                    }

                    HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.6f))

                    // Auto Background Cleanup Control (both Photo & Signature!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = c.accentOrange,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (activeKind == AssetKind.SIGNATURE) "Auto clean & whiten paper" else "Auto clean background",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.onSurface,
                                )
                            }
                            Text(
                                text = if (activeKind == AssetKind.SIGNATURE) {
                                    "Flattens phone shadows & sharpens ink"
                                } else {
                                    "Brightens dull walls toward clean studio white"
                                },
                                fontSize = 12.sp,
                                color = c.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = currentSettings.autoCleanBackground,
                            onCheckedChange = { enabled ->
                                updateSettings(
                                    currentSettings.copy(
                                        autoCleanBackground = enabled,
                                        whitenPaper = if (activeKind == AssetKind.SIGNATURE) enabled else currentSettings.whitenPaper,
                                    )
                                )
                                if (previewMode == PreviewMode.CROP) previewMode = PreviewMode.OUTPUT
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentOrange),
                        )
                    }

                    if (currentSettings.autoCleanBackground) {
                        LabeledSlider(
                            label = if (activeKind == AssetKind.SIGNATURE) "Shadow removal strength" else "Background cleanup strength",
                            valueLabel = "${currentSettings.cleanupStrength}%",
                            value = currentSettings.cleanupStrength.toFloat(),
                            range = 20f..100f,
                            onValueChange = { updateSettings(currentSettings.copy(cleanupStrength = it.toInt())) },
                        )
                    }

                    // Fit mode & rotate buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surfaceLow)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            FitMode.entries.forEach { mode ->
                                val active = currentSettings.fitMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) c.surfaceLowest else Color.Transparent)
                                        .clickable { updateSettings(currentSettings.copy(fitMode = mode)) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(mode.label, fontSize = 12.sp, color = c.onSurface)
                                }
                            }
                        }

                        Row {
                            IconButton(onClick = {
                                updateSettings(
                                    currentSettings.copy(
                                        rotation = (currentSettings.rotation + 270) % 360,
                                        cropBox = CropBox(),
                                    )
                                )
                            }) {
                                Icon(Icons.Rounded.RotateLeft, contentDescription = "Rotate left", tint = c.onSurface)
                            }
                            IconButton(onClick = {
                                updateSettings(
                                    currentSettings.copy(
                                        rotation = (currentSettings.rotation + 90) % 360,
                                        cropBox = CropBox(),
                                    )
                                )
                            }) {
                                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate right", tint = c.onSurface)
                            }
                        }
                    }

                    // Fine-tune Sliders
                    if (activeKind == AssetKind.SIGNATURE) {
                        LabeledSlider(
                            label = "Paper threshold",
                            valueLabel = "${currentSettings.threshold}",
                            value = currentSettings.threshold.toFloat(),
                            range = 115f..238f,
                            onValueChange = { updateSettings(currentSettings.copy(threshold = it.toInt())) },
                        )
                        LabeledSlider(
                            label = "Ink contrast",
                            valueLabel = "${currentSettings.contrast}%",
                            value = currentSettings.contrast.toFloat(),
                            range = 70f..190f,
                            onValueChange = { updateSettings(currentSettings.copy(contrast = it.toInt())) },
                        )
                    } else {
                        LabeledSlider(
                            label = "Brightness",
                            valueLabel = "${currentSettings.brightness}%",
                            value = currentSettings.brightness.toFloat(),
                            range = 65f..140f,
                            onValueChange = { updateSettings(currentSettings.copy(brightness = it.toInt())) },
                        )
                        LabeledSlider(
                            label = "Contrast",
                            valueLabel = "${currentSettings.contrast}%",
                            value = currentSettings.contrast.toFloat(),
                            range = 65f..150f,
                            onValueChange = { updateSettings(currentSettings.copy(contrast = it.toInt())) },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Name & date strip on photo", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                            Switch(
                                checked = currentSettings.addDateStamp,
                                onCheckedChange = {
                                    updateSettings(currentSettings.copy(addDateStamp = it))
                                    if (previewMode == PreviewMode.CROP) previewMode = PreviewMode.OUTPUT
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = c.accentOrange),
                            )
                        }
                        if (currentSettings.addDateStamp) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = currentSettings.stampName,
                                    onValueChange = { updateSettings(currentSettings.copy(stampName = it)) },
                                    label = { Text("Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = currentSettings.stampDate,
                                    onValueChange = { updateSettings(currentSettings.copy(stampDate = it)) },
                                    label = { Text("Date") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Custom Size & KB Limits Accordion
                HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCustomLimits = !showCustomLimits }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Custom size & KB limits", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.onSurfaceVariant)
                    Icon(
                        imageVector = if (showCustomLimits) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = c.onSurfaceVariant,
                    )
                }

                if (showCustomLimits) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Width px", currentSettings.width, Modifier.weight(1f)) {
                            updateSettings(currentSettings.copy(width = it.coerceIn(50, 2000)))
                        }
                        NumberField("Height px", currentSettings.height, Modifier.weight(1f)) {
                            updateSettings(currentSettings.copy(height = it.coerceIn(32, 2000)))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Min KB", currentSettings.minKB, Modifier.weight(1f)) {
                            updateSettings(currentSettings.copy(minKB = it.coerceIn(1, 500)))
                        }
                        NumberField("Max KB", currentSettings.maxKB, Modifier.weight(1f)) {
                            updateSettings(currentSettings.copy(maxKB = it.coerceIn(5, 2000)))
                        }
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            Surface(
                color = c.surfaceLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(10.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(msg, color = c.onSurface, fontSize = 13.sp)
                }
            }
        }

        Text(
            text = "All scanning, cropping, and cleanup happen on your phone. No images leave your device.",
            color = c.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val c = EasyPdfColors.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, fontSize = 13.sp, color = c.onSurface)
            Text(valueLabel, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = c.accentOrange,
                activeTrackColor = c.accentOrange,
                inactiveTrackColor = c.surfaceContainer,
            ),
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { text -> text.toIntOrNull()?.let(onValueChange) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

private fun fmtKb(kb: Float): String = String.format(Locale.US, "%.1f KB", kb)
