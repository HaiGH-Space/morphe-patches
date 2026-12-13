package com.nth.patches.gaminik.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Fingerprints matching Pro, Premium, login, and entitlement check methods in Gaminik.
 */
object GaminikLoginCheckFingerprint : Fingerprint(
    definingClass = "Llv4;",
    name = "OooOOO0",
    returnType = "Z",
    parameters = emptyList()
)

object GaminikEntitlementCheckFingerprint : Fingerprint(
    definingClass = "Llv4;",
    name = "OooOOo",
    returnType = "Z",
    parameters = emptyList()
)

object GaminikProCheckFingerprint : Fingerprint(
    definingClass = "Llv4;",
    name = "OooOOOo",
    returnType = "Z",
    parameters = emptyList()
)

object GaminikPremiumCheckFingerprint : Fingerprint(
    definingClass = "Llv4;",
    name = "OooOOOO",
    returnType = "Z",
    parameters = emptyList()
)

object GaminikPointsTrialCheckFingerprint : Fingerprint(
    definingClass = "Llv4;",
    name = "OooOOO",
    returnType = "Z",
    parameters = emptyList()
)

object GaminikPurchaseGuideLaunchFingerprint : Fingerprint(
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("PurchaseGuideActivity")
)
