package com.nth.patches.gaminik.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Fingerprint matching coin balance or coin deduction check methods.
 */
object GaminikCoinCheckFingerprint : Fingerprint(
    returnType = "I",
    parameters = emptyList(),
    strings = listOf("coin", "balance")
)
