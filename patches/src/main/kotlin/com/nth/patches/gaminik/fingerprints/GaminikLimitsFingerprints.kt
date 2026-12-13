package com.nth.patches.gaminik.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Fingerprint matching limit check methods for fonts or glossary words.
 */
object GaminikLimitCheckFingerprint : Fingerprint(
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("limit", "max", "count", "vip", "pro")
)
