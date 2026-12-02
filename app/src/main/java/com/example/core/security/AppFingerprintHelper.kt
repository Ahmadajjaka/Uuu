package com.example.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.security.MessageDigest

data class AppSigningInfo(
  val packageName: String,
  val sha1List: List<String>,
  val sha256List: List<String>,
)

object AppFingerprintHelper {
  fun readSigningInfo(context: Context): AppSigningInfo {
    val pkg = context.packageName
    val signatures: Array<Signature> =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val info =
            context.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
          val signingInfo = info.signingInfo
          if (signingInfo != null) {
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
          } else {
            emptyArray()
          }
        } else {
          @Suppress("DEPRECATION")
          val info = context.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
          @Suppress("DEPRECATION")
          info.signatures ?: emptyArray()
        }
      } catch (_: Exception) {
        emptyArray()
      }

    val sha1 = signatures.map { digestHex(it.toByteArray(), "SHA-1") }.distinct()
    val sha256 = signatures.map { digestHex(it.toByteArray(), "SHA-256") }.distinct()

    return AppSigningInfo(
      packageName = pkg,
      sha1List = sha1,
      sha256List = sha256,
    )
  }

  fun formatCertificateDigest(bytes: ByteArray, algorithm: String): String =
    digestHex(bytes, algorithm)

  private fun digestHex(bytes: ByteArray, algorithm: String): String {
    val md = MessageDigest.getInstance(algorithm)
    val digest = md.digest(bytes)
    return digest.joinToString(":") { "%02X".format(it) }
  }
}
