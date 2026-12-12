package com.example.closet.ui.backup

import android.content.Context
import android.net.Uri
import com.example.closet.ui.reminder.ReminderItem
import com.example.closet.ui.reminder.ReminderStorage
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val backupVersion: Int,
    val appVersionName: String,
    val exportedAtMillis: Long,
    val itemCount: Int,
    val closetCount: Int,
    val folderCount: Int,
    val eventCount: Int,
    val reminderCount: Int,
    val photoCount: Int
) {
    val formattedDate: String
        get() = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ITALIAN).format(Date(exportedAtMillis))
}

object ClosetBackupManager {

    private const val BACKUP_JSON_ENTRY = "backup_data.json"
    private const val APP_PREFS_NAME = "closet_app_prefs"
    private const val NOTIF_PREFS_NAME = "closet_notifications_prefs"
    private const val BACKUP_VERSION = 1

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "Closet_Backup_$stamp.zip"
    }

    fun exportBackupZip(
        context: Context,
        destUri: Uri,
        appVersionName: String
    ): Result<BackupSummary> = runCatching {
        val appPrefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
        val notifPrefs = context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
        val reminders = ReminderStorage.loadReminders(context)

        val allAppPrefs = appPrefs.all
        val allNotifPrefs = notifPrefs.all

        val referencedUris = linkedSetOf<String>()
        collectReferencedUris(allAppPrefs, referencedUris)

        val summary = computeSummary(
            appPrefsMap = allAppPrefs,
            remindersCount = reminders.size,
            photoCountHint = 0,
            exportedAtMillis = System.currentTimeMillis(),
            appVersionName = appVersionName
        )

        val uriToArchiveEntry = JSONObject()
        val archiveFiles = mutableListOf<Pair<String, ByteArray>>()
        var imgCounter = 0

        referencedUris.forEach { rawUri ->
            val bytes = readBytesFromUri(context, rawUri)
            if (bytes != null && bytes.isNotEmpty()) {
                val ext = inferExtension(rawUri)
                val entryName = "images/img_${imgCounter++}.$ext"
                uriToArchiveEntry.put(rawUri, entryName)
                archiveFiles.add(entryName to bytes)
            }
        }

        val finalSummary = summary.copy(photoCount = archiveFiles.size)

        val rootJson = JSONObject().apply {
            put("backupVersion", BACKUP_VERSION)
            put("appVersionName", appVersionName)
            put("exportedAtMillis", finalSummary.exportedAtMillis)
            put(
                "summary",
                JSONObject().apply {
                    put("itemCount", finalSummary.itemCount)
                    put("closetCount", finalSummary.closetCount)
                    put("folderCount", finalSummary.folderCount)
                    put("eventCount", finalSummary.eventCount)
                    put("reminderCount", finalSummary.reminderCount)
                    put("photoCount", finalSummary.photoCount)
                }
            )
            put("appPrefs", encodePrefsMap(allAppPrefs))
            put("notificationPrefs", encodePrefsMap(allNotifPrefs))
            put(
                "reminders",
                JSONArray().apply {
                    reminders.forEach { put(it.toJson()) }
                }
            )
            put("uriToArchiveEntry", uriToArchiveEntry)
        }

        val pfd = context.contentResolver.openOutputStream(destUri)
            ?: error("Impossibile aprire il file di destinazione.")

        pfd.use { outStream ->
            ZipOutputStream(outStream).use { zos ->
                zos.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                zos.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                archiveFiles.forEach { (entryName, bytes) ->
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }

        finalSummary
    }

    fun inspectBackupZip(
        context: Context,
        sourceUri: Uri
    ): Result<BackupSummary> = runCatching {
        var jsonText: String? = null
        var countedImages = 0

        val inStream = context.contentResolver.openInputStream(sourceUri)
            ?: error("Impossibile leggere il file selezionato.")

        inStream.use { rawIn ->
            ZipInputStream(rawIn).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        if (entry.name == BACKUP_JSON_ENTRY) {
                            jsonText = zis.readBytes().toString(Charsets.UTF_8)
                        } else if (entry.name.startsWith("images/")) {
                            countedImages++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val rawJson = jsonText ?: error("Archivio non valido: dati di backup mancanti.")
        val root = JSONObject(rawJson)
        val summaryObj = root.optJSONObject("summary")
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())
        val appVer = root.optString("appVersionName", "Sconosciuta")
        val backupVer = root.optInt("backupVersion", 1)

        if (summaryObj != null) {
            BackupSummary(
                backupVersion = backupVer,
                appVersionName = appVer,
                exportedAtMillis = exportedAt,
                itemCount = summaryObj.optInt("itemCount", 0),
                closetCount = summaryObj.optInt("closetCount", 0),
                folderCount = summaryObj.optInt("folderCount", 0),
                eventCount = summaryObj.optInt("eventCount", 0),
                reminderCount = summaryObj.optInt("reminderCount", 0),
                photoCount = summaryObj.optInt("photoCount", countedImages)
            )
        } else {
            val remindersCount = root.optJSONArray("reminders")?.length() ?: 0
            BackupSummary(
                backupVersion = backupVer,
                appVersionName = appVer,
                exportedAtMillis = exportedAt,
                itemCount = 0,
                closetCount = 0,
                folderCount = 0,
                eventCount = 0,
                reminderCount = remindersCount,
                photoCount = countedImages
            )
        }
    }

    fun restoreBackupZip(
        context: Context,
        sourceUri: Uri
    ): Result<BackupSummary> = runCatching {
        var jsonText: String? = null
        val stagingDir = File(context.filesDir, "clothing_images_restore_tmp")
        if (stagingDir.exists()) stagingDir.deleteRecursively()
        stagingDir.mkdirs()

        val stagedFilesByEntry = mutableMapOf<String, File>()

        val inStream = context.contentResolver.openInputStream(sourceUri)
            ?: error("Impossibile aprire il file di backup.")

        try {
            inStream.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            if (entry.name == BACKUP_JSON_ENTRY) {
                                jsonText = zis.readBytes().toString(Charsets.UTF_8)
                            } else if (entry.name.startsWith("images/")) {
                                val safeName = File(entry.name).name.ifBlank { "img_${stagedFilesByEntry.size}.jpg" }
                                val outFile = File(stagingDir, "restored_${System.currentTimeMillis()}_${stagedFilesByEntry.size}_$safeName")
                                FileOutputStream(outFile).use { fos ->
                                    zis.copyTo(fos)
                                    fos.flush()
                                }
                                stagedFilesByEntry[entry.name] = outFile
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            val rawJson = jsonText ?: error("Archivio non valido: dati di backup mancanti.")
            val root = JSONObject(rawJson)

            val uriToArchiveEntry = root.optJSONObject("uriToArchiveEntry")
            val finalImagesDir = File(context.filesDir, "clothing_images")
            if (finalImagesDir.exists()) {
                finalImagesDir.deleteRecursively()
            }
            finalImagesDir.mkdirs()

            val uriRewriteMap = mutableMapOf<String, String>()
            val entryToFinalUri = mutableMapOf<String, String>()

            stagedFilesByEntry.forEach { (entryName, stagedFile) ->
                val targetFile = File(finalImagesDir, stagedFile.name)
                if (stagedFile.renameTo(targetFile) || runCatching { stagedFile.copyTo(targetFile, overwrite = true); true }.getOrDefault(false)) {
                    entryToFinalUri[entryName] = Uri.fromFile(targetFile).toString()
                }
            }

            if (uriToArchiveEntry != null) {
                val keys = uriToArchiveEntry.keys()
                while (keys.hasNext()) {
                    val originalUri = keys.next()
                    val entryName = uriToArchiveEntry.optString(originalUri, "")
                    val newUri = entryToFinalUri[entryName]
                    if (!newUri.isNullOrBlank()) {
                        uriRewriteMap[originalUri] = newUri
                    }
                }
            }

            val appPrefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
            val appPrefsObj = root.optJSONObject("appPrefs") ?: JSONObject()
            writePrefsObject(appPrefs, appPrefsObj, uriRewriteMap)

            val notifPrefs = context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
            val notifPrefsObj = root.optJSONObject("notificationPrefs") ?: JSONObject()
            writePrefsObject(notifPrefs, notifPrefsObj, emptyMap())

            val remindersArr = root.optJSONArray("reminders")
            val restoredReminders = mutableListOf<ReminderItem>()
            if (remindersArr != null) {
                for (i in 0 until remindersArr.length()) {
                    val rObj = remindersArr.optJSONObject(i)
                    if (rObj != null) {
                        ReminderItem.fromJson(rObj)?.let { restoredReminders.add(it) }
                    }
                }
            }
            ReminderStorage.saveReminders(context, restoredReminders)

            val summaryObj = root.optJSONObject("summary")
            BackupSummary(
                backupVersion = root.optInt("backupVersion", 1),
                appVersionName = root.optString("appVersionName", ""),
                exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
                itemCount = summaryObj?.optInt("itemCount", 0) ?: 0,
                closetCount = summaryObj?.optInt("closetCount", 0) ?: 0,
                folderCount = summaryObj?.optInt("folderCount", 0) ?: 0,
                eventCount = summaryObj?.optInt("eventCount", 0) ?: 0,
                reminderCount = restoredReminders.size,
                photoCount = entryToFinalUri.size
            )
        } finally {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    private fun collectReferencedUris(appPrefs: Map<String, *>, out: MutableSet<String>) {
        (appPrefs["clothing_items"] as? String)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val uri = arr.optJSONObject(i)?.optString("imageUri", "").orEmpty()
                    if (uri.isNotBlank()) out.add(uri)
                }
            }
        }
        (appPrefs["closet_folders"] as? String)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val uri = arr.optJSONObject(i)?.optString("cover", "").orEmpty()
                    if (uri.isNotBlank()) out.add(uri)
                }
            }
        }
        (appPrefs["closet_panoramic_photos"] as? String)?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val uri = obj.optString(keys.next(), "")
                    if (uri.isNotBlank()) out.add(uri)
                }
            }
        }
        (appPrefs["active_trip_data"] as? String)?.let { raw ->
            runCatching {
                val tripObj = JSONObject(raw)
                val items = tripObj.optJSONArray("items") ?: return@runCatching
                for (i in 0 until items.length()) {
                    val uri = items.optJSONObject(i)?.optString("imageUri", "").orEmpty()
                    if (uri.isNotBlank()) out.add(uri)
                }
            }
        }
    }

    private fun rewriteUrisForKey(key: String, rawValue: String, uriMap: Map<String, String>): String {
        if (uriMap.isEmpty()) return rawValue
        return when (key) {
            "clothing_items" -> runCatching {
                val arr = JSONArray(rawValue)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val old = obj.optString("imageUri", "")
                    if (old.isNotBlank()) {
                        obj.put("imageUri", uriMap[old] ?: "")
                    }
                }
                arr.toString()
            }.getOrDefault(rawValue)

            "closet_folders" -> runCatching {
                val arr = JSONArray(rawValue)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val old = obj.optString("cover", "")
                    if (old.isNotBlank()) {
                        obj.put("cover", uriMap[old] ?: "")
                    }
                }
                arr.toString()
            }.getOrDefault(rawValue)

            "closet_panoramic_photos" -> runCatching {
                val obj = JSONObject(rawValue)
                val keys = obj.keys()
                val updated = JSONObject()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val old = obj.optString(k, "")
                    val mapped = uriMap[old]
                    if (!mapped.isNullOrBlank()) {
                        updated.put(k, mapped)
                    }
                }
                updated.toString()
            }.getOrDefault(rawValue)

            "active_trip_data" -> runCatching {
                val tripObj = JSONObject(rawValue)
                val items = tripObj.optJSONArray("items")
                if (items != null) {
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val old = obj.optString("imageUri", "")
                        if (old.isNotBlank()) {
                            obj.put("imageUri", uriMap[old] ?: "")
                        }
                    }
                }
                tripObj.toString()
            }.getOrDefault(rawValue)

            else -> rawValue
        }
    }

    private fun readBytesFromUri(context: Context, rawUri: String): ByteArray? = runCatching {
        val uri = Uri.parse(rawUri)
        if (uri.scheme == "file" || uri.scheme == null) {
            val file = File(uri.path ?: rawUri)
            if (file.exists() && file.isFile) file.readBytes() else null
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArrayOutputStream()
                stream.copyTo(buffer)
                buffer.toByteArray()
            }
        }
    }.getOrNull()

    private fun inferExtension(rawUri: String): String {
        val lower = rawUri.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".png") -> "png"
            lower.endsWith(".webp") -> "webp"
            else -> "jpg"
        }
    }

    private fun encodePrefsMap(map: Map<String, *>): JSONObject {
        val out = JSONObject()
        map.forEach { (key, value) ->
            if (value == null) return@forEach
            val entry = JSONObject()
            when (value) {
                is String -> {
                    entry.put("type", "STRING")
                    entry.put("value", value)
                }
                is Int -> {
                    entry.put("type", "INT")
                    entry.put("value", value)
                }
                is Boolean -> {
                    entry.put("type", "BOOLEAN")
                    entry.put("value", value)
                }
                is Long -> {
                    entry.put("type", "LONG")
                    entry.put("value", value)
                }
                is Float -> {
                    entry.put("type", "FLOAT")
                    entry.put("value", value.toDouble())
                }
                is Set<*> -> {
                    entry.put("type", "STRING_SET")
                    val arr = JSONArray()
                    value.forEach { if (it != null) arr.put(it.toString()) }
                    entry.put("value", arr)
                }
                else -> return@forEach
            }
            out.put(key, entry)
        }
        return out
    }

    private fun writePrefsObject(
        prefs: android.content.SharedPreferences,
        prefsObj: JSONObject,
        uriRewriteMap: Map<String, String>
    ) {
        val editor = prefs.edit().clear()
        val keys = prefsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = prefsObj.optJSONObject(key) ?: continue
            when (entry.optString("type")) {
                "STRING" -> {
                    val v = entry.optString("value", "")
                    editor.putString(key, rewriteUrisForKey(key, v, uriRewriteMap))
                }
                "INT" -> editor.putInt(key, entry.optInt("value", 0))
                "BOOLEAN" -> editor.putBoolean(key, entry.optBoolean("value", false))
                "LONG" -> editor.putLong(key, entry.optLong("value", 0L))
                "FLOAT" -> editor.putFloat(key, entry.optDouble("value", 0.0).toFloat())
                "STRING_SET" -> {
                    val arr = entry.optJSONArray("value")
                    val set = mutableSetOf<String>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            set.add(arr.getString(i))
                        }
                    }
                    editor.putStringSet(key, set)
                }
            }
        }
        editor.commit()
    }

    private fun computeSummary(
        appPrefsMap: Map<String, *>,
        remindersCount: Int,
        photoCountHint: Int,
        exportedAtMillis: Long,
        appVersionName: String
    ): BackupSummary {
        val itemsCount = (appPrefsMap["clothing_items"] as? String)?.let {
            runCatching { JSONArray(it).length() }.getOrDefault(0)
        } ?: 0
        val closetsCount = (appPrefsMap["available_closets"] as? String)?.let {
            runCatching { JSONArray(it).length() }.getOrDefault(1)
        } ?: 1
        val foldersCount = (appPrefsMap["closet_folders"] as? String)?.let {
            runCatching { JSONArray(it).length() }.getOrDefault(0)
        } ?: 0
        val eventsCount = (appPrefsMap["calendar_events"] as? String)?.let {
            runCatching { JSONArray(it).length() }.getOrDefault(0)
        } ?: 0

        return BackupSummary(
            backupVersion = BACKUP_VERSION,
            appVersionName = appVersionName,
            exportedAtMillis = exportedAtMillis,
            itemCount = itemsCount,
            closetCount = closetsCount,
            folderCount = foldersCount,
            eventCount = eventsCount,
            reminderCount = remindersCount,
            photoCount = photoCountHint
        )
    }
}
