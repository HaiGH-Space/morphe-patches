package com.nth.patches.simplypiano.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Fingerprint matching Simply Piano premium entitlement check: com.joytunes.simplypiano.account.m0#H()
 */
object SimplyPianoPremiumCheckFingerprint : Fingerprint(
    definingClass = "Lcom/joytunes/simplypiano/account/m0;",
    name = "H",
    returnType = "Z",
    parameters = emptyList()
)

/**
 * Fingerprint matching Simply Piano active subscription check: com.joytunes.simplypiano.account.m0#D()
 */
object SimplyPianoActiveSubscriptionFingerprint : Fingerprint(
    definingClass = "Lcom/joytunes/simplypiano/account/m0;",
    name = "D",
    returnType = "Z",
    parameters = emptyList()
)
