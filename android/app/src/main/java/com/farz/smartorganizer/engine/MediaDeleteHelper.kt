package com.farz.smartorganizer.engine

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

sealed class PermanentDeletePrepResult {
    data class RequiresConsent(val intentSender: IntentSender, val remainingLegacyUris: List<Uri> = emptyList()) : PermanentDeletePrepResult()
    data object NeedsLegacyWritePermission : PermanentDeletePrepResult()
    data class Completed(val deletedCount: Int) : PermanentDeletePrepResult()
    data class Error(val message: String) : PermanentDeletePrepResult()
}

/**
 * Official Android MediaStore permanent deletion helper.
 * - Android 11+ (API 30+): MediaStore.createDeleteRequest (single system consent dialog for batch delete).
 * - Android 10 (API 29): RecoverableSecurityException consent flow.
 * - Android 8-9 (API 26-28): ContentResolver.delete with WRITE_EXTERNAL_STORAGE.
 * Never bypasses Android user consent or requires MANAGE_EXTERNAL_STORAGE.
 */
object MediaDeleteHelper {

    fun hasLegacyWritePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun parseValidContentUris(uriStrings: List<String>): List<Uri> =
        uriStrings
            .distinct()
            .mapNotNull { raw ->
                runCatching { Uri.parse(raw) }.getOrNull()?.takeIf { it.scheme == "content" }
            }

    fun preparePermanentDelete(context: Context, uris: List<Uri>): PermanentDeletePrepResult {
        val lctx = com.farz.smartorganizer.util.LocaleHelper.localizedContext(
            context,
            com.farz.smartorganizer.util.LocaleHelper.getSavedLanguage(context)
        )
        if (uris.isEmpty()) {
            return PermanentDeletePrepResult.Error(lctx.getString(com.farz.smartorganizer.R.string.delete_no_valid_uris))
        }

        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return runCatching {
                val pendingIntent = MediaStore.createDeleteRequest(resolver, uris)
                PermanentDeletePrepResult.RequiresConsent(intentSender = pendingIntent.intentSender)
            }.getOrElse { err ->
                PermanentDeletePrepResult.Error(err.message ?: lctx.getString(com.farz.smartorganizer.R.string.delete_unable_create_request))
            }
        }

        if (!hasLegacyWritePermission(context)) {
            return PermanentDeletePrepResult.NeedsLegacyWritePermission
        }

        var deleted = 0
        for (index in uris.indices) {
            val uri = uris[index]
            try {
                val rows = resolver.delete(uri, null, null)
                if (rows > 0) deleted++
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    val remaining = uris.subList(index, uris.size).toList()
                    return PermanentDeletePrepResult.RequiresConsent(
                        intentSender = sec.userAction.actionIntent.intentSender,
                        remainingLegacyUris = remaining
                    )
                }
                return PermanentDeletePrepResult.Error(sec.message ?: lctx.getString(com.farz.smartorganizer.R.string.delete_permission_denied))
            } catch (err: Exception) {
                return PermanentDeletePrepResult.Error(err.message ?: lctx.getString(com.farz.smartorganizer.R.string.delete_failed_generic))
            }
        }
        return PermanentDeletePrepResult.Completed(deleted)
    }

    fun deleteSingleAfterLegacyConsent(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }
}
