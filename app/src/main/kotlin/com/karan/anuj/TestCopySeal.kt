package com.karan.anuj

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Whether this copy is the one that was built. A test copy carries the
 * fingerprint of the key it was signed with; a copy that has been taken
 * apart and put together again is signed with another key, is no longer
 * the copy that was handed out for testing, and is treated as ended.
 *
 * @param fingerprint the SHA-256 of the signing certificate as lowercase hex; blank for a build that is not a test copy
 */
internal fun Context.isBuiltAs(fingerprint: String): Boolean {
    if (fingerprint.isBlank()) return true
    val signers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures
    }
    val digest = MessageDigest.getInstance("SHA-256")
    return signers.orEmpty().any { signer -> digest.digest(signer.toByteArray()).joinToString("") {
        "%02x".format(it)
    } == fingerprint.lowercase() }
}

private const val TEST_COPY_NOTES = "test_copy"
private const val LATEST_DAY = "latest_day"

/**
 * The date a test copy goes by: today, or the latest day this copy has
 * seen, whichever is later. A phone's clock can be wrong or be moved, and
 * a copy's days are meant to be counted once, so the date never goes
 * backwards for it. The latest day is kept on the phone and outlives an
 * update of the copy.
 */
internal fun Context.testCopyToday(): LocalDate {
    val notes = getSharedPreferences(TEST_COPY_NOTES, Context.MODE_PRIVATE)
    val today = LocalDate.now().toEpochDay()
    val seen = notes.getLong(LATEST_DAY, today)
    val latest = maxOf(seen, today)
    if (latest != seen || !notes.contains(LATEST_DAY)) notes.edit().putLong(LATEST_DAY, latest).apply()
    return LocalDate.ofEpochDay(latest)
}
