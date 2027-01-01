package com.shalu.assistant.modules

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CrmUploadedAttachment(
    val id: String, val name: String, val contentType: String,
    val sizeBytes: Long, val downloadUrl: String, val storagePath: String
)

object CrmAttachmentStore {
    suspend fun upload(context: Context, uid: String, uri: Uri, siteId: String, leadId: String? = null): CrmUploadedAttachment {
        val resolver = context.contentResolver
        val contentType = resolver.getType(uri) ?: "application/octet-stream"
        val isImage = contentType.startsWith("image/")
        val isDocument = contentType == "application/pdf" || contentType.startsWith("application/vnd.") || contentType == "text/plain"
        require(isImage || isDocument) { "Only images and supported documents can be uploaded." }
        val maxBytes = if (isImage) 10L * 1024 * 1024 else 20L * 1024 * 1024
        var name = "attachment"
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = c.getLong(it) }
            }
        }
        if (size > maxBytes) throw IllegalArgumentException("File exceeds the " + (if (isImage) "10 MB" else "20 MB") + " limit.")
        if (size < 0) {
            size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (size > maxBytes) throw IllegalArgumentException("File is too large.")
        }
        val id = UUID.randomUUID().toString()
        val folder = if (leadId.isNullOrBlank()) "sites/$siteId/photos" else "leads/$leadId/documents"
        val path = "users/$uid/$folder/$id"
        val metadata = StorageMetadata.Builder().setContentType(contentType)
            .setCustomMetadata("originalName", name).setCustomMetadata("siteId", siteId).build()
        val ref = FirebaseStorage.getInstance().reference.child(path)
        ref.putFile(uri, metadata).await()
        val url = ref.downloadUrl.await().toString()
        val record = CrmUploadedAttachment(id, name, contentType, size, url, path)
        val collection = if (leadId.isNullOrBlank()) {
            FirebaseFirestore.getInstance().collection("users").document(uid).collection("sites").document(siteId).collection("photos")
        } else {
            FirebaseFirestore.getInstance().collection("users").document(uid).collection("leads").document(leadId).collection("documents")
        }
        collection.document(id).set(mapOf(
            "id" to id, "name" to name, "contentType" to contentType, "sizeBytes" to size,
            "downloadUrl" to url, "storagePath" to path, "createdAtMillis" to System.currentTimeMillis()
        )).await()
        return record
    }
}
