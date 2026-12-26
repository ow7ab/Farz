package com.farz.smartorganizer.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

enum class GalleryAccessState {
    FULL_ACCESS,
    PARTIAL_ACCESS,
    DENIED
}

/**
 * Official Android 14+ / 13 / <=12 media permission helper.
 * Never assumes full access when Android has only granted READ_MEDIA_VISUAL_USER_SELECTED.
 */
object MediaPermissionHelper {

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES
        )
        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    fun getAccessState(context: Context): GalleryAccessState {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val full = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED
                if (full) return GalleryAccessState.FULL_ACCESS

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val partial = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED
                    if (partial) return GalleryAccessState.PARTIAL_ACCESS
                }
                GalleryAccessState.DENIED
            }
            else -> {
                val legacy = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                if (legacy) GalleryAccessState.FULL_ACCESS else GalleryAccessState.DENIED
            }
        }
    }

    fun canReadAnyImages(context: Context): Boolean =
        getAccessState(context) != GalleryAccessState.DENIED
}
