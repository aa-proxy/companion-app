package com.github.deadknight.aaproxycompanion.security

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

object ApkVerifier {
    @Suppress("DEPRECATION")
    fun verify(context: Context, file: File, artifact: BootstrapArtifact) {
        require(file.isFile && file.length() > 0) { "Empty APK" }
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES // minSdk 29
        val info = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw IllegalArgumentException("Invalid APK archive")
        val installed = pm.getPackageInfo(context.packageName, flags)
        val actual = info.signingInfo?.apkContentsSigners?.map { it.toByteArray().hexSha256() }?.toSet().orEmpty()
        val trusted = installed.signingInfo?.apkContentsSigners?.map { it.toByteArray().hexSha256() }?.toSet().orEmpty()
        artifact.verifyIdentity(info.packageName, context.packageName, info.versionName,
            info.longVersionCode, installed.longVersionCode, actual, trusted)
        // Android PackageInstaller performs the final cryptographic APK verification.
    }
}
