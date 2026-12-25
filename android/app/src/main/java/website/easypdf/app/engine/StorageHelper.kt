package website.easypdf.app.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import website.easypdf.app.data.AssetKind
import website.easypdf.app.data.ExamId
import website.easypdf.app.data.ProcessedAsset
import website.easypdf.app.data.SavedDownload
import java.io.File
import java.io.FileOutputStream

object StorageHelper {
    private const val PREFS_NAME = "easypdf_history_prefs"
    private const val KEY_ITEMS = "saved_downloads_json"
    private const val SAVED_DIR = "easypdf_saved"

    private fun getSavedDir(context: Context): File {
        val dir = File(context.filesDir, SAVED_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun saveToHistory(
        context: Context,
        examId: ExamId,
        kind: AssetKind,
        asset: ProcessedAsset,
    ): SavedDownload {
        val id = "${examId.name.lowercase()}_${kind.name.lowercase()}_${System.currentTimeMillis()}"
        val file = File(getSavedDir(context), "$id.jpg")
        FileOutputStream(file).use { it.write(asset.bytes) }

        val entry = SavedDownload(
            id = id,
            examId = examId,
            kind = kind,
            filename = asset.filename,
            filePath = file.absolutePath,
            width = asset.width,
            height = asset.height,
            sizeKB = asset.sizeKB,
            createdAt = System.currentTimeMillis(),
        )

        val current = loadHistory(context).toMutableList()
        current.add(0, entry)
        persistHistory(context, current.take(50))
        return entry
    }

    fun loadHistory(context: Context): List<SavedDownload> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.getString("filePath")
                    if (!File(path).exists()) continue
                    add(
                        SavedDownload(
                            id = obj.getString("id"),
                            examId = ExamId.valueOf(obj.getString("examId")),
                            kind = AssetKind.valueOf(obj.getString("kind")),
                            filename = obj.getString("filename"),
                            filePath = path,
                            width = obj.getInt("width"),
                            height = obj.getInt("height"),
                            sizeKB = obj.getDouble("sizeKB").toFloat(),
                            createdAt = obj.getLong("createdAt"),
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun deleteHistoryItem(context: Context, id: String) {
        val current = loadHistory(context)
        val target = current.find { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        persistHistory(context, current.filterNot { it.id == id })
    }

    fun clearHistory(context: Context) {
        getSavedDir(context).listFiles()?.forEach { runCatching { it.delete() } }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ITEMS)
            .apply()
    }

    private fun persistHistory(context: Context, list: List<SavedDownload>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("examId", item.examId.name)
                    put("kind", item.kind.name)
                    put("filename", item.filename)
                    put("filePath", item.filePath)
                    put("width", item.width)
                    put("height", item.height)
                    put("sizeKB", item.sizeKB.toDouble())
                    put("createdAt", item.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    /**
     * Exports a JPG or PDF into the user's public Downloads/EasyPDF folder using scoped storage.
     */
    fun exportToDownloads(
        context: Context,
        bytes: ByteArray,
        filename: String,
        mimeType: String,
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/EasyPDF")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val downloadsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "EasyPDF"
                )
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                FileOutputStream(File(downloadsDir, filename)).use { it.write(bytes) }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun shareBytes(
        context: Context,
        bytes: ByteArray,
        filename: String,
        mimeType: String,
    ) {
        val shareDir = File(context.cacheDir, "share")
        if (!shareDir.exists()) shareDir.mkdirs()
        val file = File(shareDir, filename)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share $filename"))
    }
}
