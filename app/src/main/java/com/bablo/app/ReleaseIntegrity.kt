package com.bablo.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

internal object ReleaseIntegrity {
    private const val CERTIFICATE_SHA256 = "90623a8b2da5c36f34af3faa5f3072170d0150f5156cdfb6be9143d21ed721e7"

    fun isExpectedBuild(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        val pm = context.packageManager
        val name = context.packageName
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val fingerprint = CERTIFICATE_SHA256.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                pm.hasSigningCertificate(name, fingerprint, PackageManager.CERT_INPUT_SHA256)
            } else {
                @Suppress("DEPRECATION")
                val signatures = pm.getPackageInfo(name, PackageManager.GET_SIGNATURES).signatures.orEmpty()
                signatures.size == 1 && MessageDigest.getInstance("SHA-256")
                    .digest(signatures.single().toByteArray()).toHex() == CERTIFICATE_SHA256
            }
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }
