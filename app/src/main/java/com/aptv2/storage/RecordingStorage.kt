package com.aptv2.storage

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object RecordingStorage {
    fun recordingsDirectory(context: Context): File = File(context.filesDir, "recordings").apply {
        if (!exists() && !mkdirs()) error("Could not create private recordings directory")
        File(this, ".nomedia").let { marker -> if (!marker.exists()) marker.createNewFile() }
    }

    fun newRecordingFile(context: Context): File {
        val name = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(recordingsDirectory(context), "${name}_${UUID.randomUUID().toString().take(8)}.mp4")
    }

    fun listRecordings(context: Context): List<File> = recordingsDirectory(context)
        .listFiles { file -> file.isFile && file.extension.equals("mp4", ignoreCase = true) }
        .orEmpty()
        .sortedByDescending(File::lastModified)

    fun deleteRecording(context: Context, path: String): Boolean {
        val directory = recordingsDirectory(context).canonicalFile
        val file = File(path).canonicalFile
        require(file.parentFile == directory && file.extension.equals("mp4", ignoreCase = true)) {
            "The selected file is not a private recording"
        }
        return !file.exists() || file.delete()
    }
}
