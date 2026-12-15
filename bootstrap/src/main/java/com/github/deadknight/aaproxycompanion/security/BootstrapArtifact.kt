package com.github.deadknight.aaproxycompanion.security

import java.net.URI
import java.security.MessageDigest

internal fun ByteArray.hexSha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(this).joinToString("") { "%02x".format(it.toInt() and 255) }

/** Existing release JSON contains only versionName and the HTTPS download URL. */
data class BootstrapArtifact(val version: String, val url: String) {
    init {
        require(version.matches(Regex("[A-Za-z0-9._+\\-]{1,64}"))) { "Invalid APK version" }
        val uri = URI(url)
        require(uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() &&
            uri.rawUserInfo == null && uri.rawFragment == null) { "Invalid HTTPS APK URL" }
    }

    fun differsFrom(installedVersion: String?): Boolean = version != installedVersion

    fun verifyIdentity(actualPackage: String, expectedPackage: String, actualVersion: String?,
        actualCode: Long, installedCode: Long, actualSigners: Set<String>, trustedSigners: Set<String>) {
        require(actualPackage == expectedPackage) { "APK package mismatch" }
        require(actualVersion == version) { "APK versionName mismatch" }
        require(trustedSigners.isNotEmpty() && actualSigners == trustedSigners) { "APK signing certificate mismatch" }
    }
}

data class BootstrapCatalog(val stable: BootstrapArtifact, val beta: BootstrapArtifact?) {
    fun selected(betaChannel: Boolean): BootstrapArtifact = if (betaChannel) {
        beta ?: throw IllegalStateException("No beta release available")
    } else stable
}
