package website.easypdf.app.ui.screens

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.easypdf.app.data.ExamId
import website.easypdf.app.data.SavedDownload
import website.easypdf.app.engine.PdfBuilder
import website.easypdf.app.engine.PdfSheetItem
import website.easypdf.app.engine.StorageHelper
import website.easypdf.app.ui.theme.EasyPdfColors
import java.io.File
import java.util.Locale

@Composable
fun DownloadsScreen(
    contentPadding: PaddingValues,
    downloads: List<SavedDownload>,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onGoToUpload: () -> Unit,
) {
    val c = EasyPdfColors.current
    val context = LocalContext.current
    var filter by remember { mutableStateOf<ExamId?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    val filtered = if (filter == null) downloads else downloads.filter { it.examId == filter }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Downloads",
                    color = c.onSurface,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Saved on this phone. Export or share anytime.",
                    color = c.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            if (downloads.isNotEmpty()) {
                if (!confirmClear) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text("Clear all", color = c.error)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            onClearAll()
                            confirmClear = false
                        }) {
                            Text("Confirm", color = c.error, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { confirmClear = false }) {
                            Text("Cancel", color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (downloads.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceContainer)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val options: List<Pair<ExamId?, String>> = listOf(
                    null to "All",
                    ExamId.IBPS to "IBPS",
                    ExamId.UPSC to "UPSC",
                    ExamId.SSC to "SSC",
                )
                options.forEach { (id, label) ->
                    val active = filter == id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) c.surfaceLowest else Color.Transparent)
                            .clickable { filter = id }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) c.onSurface else c.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        notice?.let { msg ->
            Text(text = msg, color = c.primary, fontSize = 13.sp)
        }

        if (downloads.isEmpty()) {
            Surface(
                color = c.surfaceLowest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(c.surfaceLow),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = "No saved files yet",
                        color = c.onSurface,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Scan or resize a photo or signature for IBPS, UPSC, or SSC and it will appear here.",
                        color = c.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onGoToUpload,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(46.dp),
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload photo & sign", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val thumb = remember(item.filePath) {
                        BitmapFactory.decodeFile(item.filePath)
                    }
                    Surface(
                        color = c.surfaceLowest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp)),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.surfaceLow),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = item.filename,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().background(Color.White),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.filename,
                                        color = c.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.examId.displayName} · ${item.kind.label} · ${item.width}×${item.height} px · ${String.format(Locale.US, "%.1f KB", item.sizeKB)}",
                                        color = c.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        val bytes = runCatching { File(item.filePath).readBytes() }.getOrNull() ?: return@Button
                                        val ok = StorageHelper.exportToDownloads(context, bytes, item.filename, "image/jpeg")
                                        notice = if (ok) "Exported ${item.filename}" else "Export failed"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accentOrange),
                                    modifier = Modifier.weight(1f).height(40.dp),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("JPG", fontSize = 13.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val bmp = thumb ?: return@OutlinedButton
                                        val pdf = PdfBuilder.buildPdfBytes(
                                            title = "${item.examId.displayName} — ${item.kind.label}",
                                            subtitle = "${item.width}×${item.height} px · ${String.format(Locale.US, "%.1f KB", item.sizeKB)}",
                                            items = listOf(
                                                PdfSheetItem(
                                                    "${item.examId.displayName} ${item.kind.label}",
                                                    "${item.width}×${item.height} px  |  ${String.format(Locale.US, "%.1f KB", item.sizeKB)}",
                                                    bmp,
                                                )
                                            ),
                                        )
                                        val pdfName = item.filename.replace(".jpg", ".pdf")
                                        val ok = StorageHelper.exportToDownloads(context, pdf, pdfName, "application/pdf")
                                        notice = if (ok) "Exported $pdfName" else "PDF export failed"
                                    },
                                    modifier = Modifier.height(40.dp),
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PDF", fontSize = 13.sp, color = c.primary)
                                }
                                IconButton(onClick = {
                                    val bytes = runCatching { File(item.filePath).readBytes() }.getOrNull() ?: return@IconButton
                                    StorageHelper.shareBytes(context, bytes, item.filename, "image/jpeg")
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = c.onSurface)
                                }
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = c.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
