package com.example.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.JobEntity
import org.json.JSONArray
import java.io.File
import java.io.FileWriter

object ExportUtils {

    // Converts a list of JobEntity objects to string CSV representation
    fun convertJobsToCsv(jobs: List<JobEntity>): String {
        val builder = java.lang.StringBuilder()
        // Header
        builder.append("Serial No.,Date Posted,Company,Job Title,Match Score,ATS Matched Skills,Missing Skills,Status,Direct Apply URL\n")
        
        jobs.forEachIndexed { index, job ->
            val matchScoreStr = if (job.matchScore >= 0) "${job.matchScore}%" else "N/A"
            
            // Format arrays for CSV safely by wrapping in double quotes and escaping
            val matchedSkills = parseSkillsJson(job.matchedSkillsJson).joinToString(", ")
            val missingSkills = parseSkillsJson(job.missingSkillsJson).joinToString(", ")

            val escapedCompany = escapeCsv(job.company)
            val escapedTitle = escapeCsv(job.title)
            val escapedMatched = escapeCsv(matchedSkills)
            val escapedMissing = escapeCsv(missingSkills)
            val escapedUrl = escapeCsv(job.applyUrl)

            builder.append("${index + 1},\"${job.datePosted}\",\"$escapedCompany\",\"$escapedTitle\",\"$matchScoreStr\",\"$escapedMatched\",\"$escapedMissing\",\"${job.status}\",\"$escapedUrl\"\n")
        }
        return builder.toString()
    }

    private fun escapeCsv(value: String): String {
        return value.replace("\"", "\"\"").replace("\n", " ")
    }

    private fun parseSkillsJson(json: String): List<String> {
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                list.add(arr.getString(i))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Copys text to clipboard with a success toast feedback
    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "$label copied to clipboard!", Toast.LENGTH_SHORT).show()
    }

    // Shares text or file using FileProvider and the system default share drawer
    fun shareTextFile(context: Context, filename: String, textContent: String) {
        try {
            val cacheDir = File(context.cacheDir, "shared_documents")
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            val file = File(cacheDir, filename)
            val writer = FileWriter(file)
            writer.write(textContent)
            writer.close()

            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, filename)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export $filename"))
        } catch (e: java.lang.Exception) {
            Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // Saves file directly into Public Downloads directory for easy access
    fun saveToDownloads(context: Context, filename: String, textContent: String) {
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, filename)
            file.writeText(textContent)
            Toast.makeText(context, "Successfully saved $filename to your device's Downloads directory!", Toast.LENGTH_LONG).show()
        } catch (e: java.lang.Exception) {
            // Fallback: If public directory permission is rejected or not writable,
            // we save to App specific files directory and offer immediate Share Sheet share bypass
            try {
                val appFilesDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                val file = File(appFilesDir, filename)
                file.writeText(textContent)
                Toast.makeText(context, "Saved to App Downloads folder. Creating share sheet fallback...", Toast.LENGTH_SHORT).show()
                shareTextFile(context, filename, textContent)
            } catch (ex: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
