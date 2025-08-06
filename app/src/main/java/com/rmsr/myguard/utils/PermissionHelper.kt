package com.rmsr.myguard.utils

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import android.os.Environment


open class PermissionHelper constructor(
    val onPermissionCheck: (permission: String) -> Boolean
) {

    open val canReadAllImages: Boolean
        get() = onPermissionCheck(ALL_IMAGES_READ)

    open val canReadWriteOwnMedia: Boolean
        get() = OWN_MEDIA_READ_WRITE?.let { it.all { onPermissionCheck(it) } } ?: true

    open val canUseCamera: Boolean
        get() = onPermissionCheck(CAMERA)

    open val canPostNotifications: Boolean
        get() = POST_NOTIFICATIONS?.run(onPermissionCheck) ?: true

    fun isPermissionGranted(p: String): Boolean = onPermissionCheck(p)


    companion object {
        val ALL_IMAGES_READ_WRITE: Set<String> by lazy {
            buildSet {
                add(ALL_IMAGES_READ)

                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q || Environment.isExternalStorageLegacy()) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }

        val ALL_MEDIA_WRITE: String? = Manifest.permission.WRITE_EXTERNAL_STORAGE
            .takeIf { Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q || Environment.isExternalStorageLegacy() }


        val ALL_IMAGES_READ: String by lazy {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_IMAGES
            else
                Manifest.permission.READ_EXTERNAL_STORAGE
        }

        val OWN_MEDIA_READ_WRITE: Set<String>? by lazy {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                null
            else
                setOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
        }

        const val CAMERA = Manifest.permission.CAMERA


        @SuppressLint("InlinedApi")
        val POST_NOTIFICATIONS =
            Manifest.permission.POST_NOTIFICATIONS
                .takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }

    }
}