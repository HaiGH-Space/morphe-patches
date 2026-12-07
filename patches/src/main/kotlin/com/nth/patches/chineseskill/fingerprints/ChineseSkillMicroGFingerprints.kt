package com.nth.patches.chineseskill.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Target fingerprints for Google Play Services / MicroG availability checks in ChineseSkill.
 */

// 1. GoogleApiAvailabilityLight.isGooglePlayServicesAvailable(Context, int) -> int (0 = SUCCESS)
object ChineseSkillApiAvailabilityLightCheckFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GoogleApiAvailabilityLight;",
    returnType = "I",
    parameters = listOf("Landroid/content/Context;", "I")
)

// 2. GoogleApiAvailabilityLight.isGooglePlayServicesAvailable(Context) -> int (0 = SUCCESS)
object ChineseSkillApiAvailabilityLightContextCheckFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GoogleApiAvailabilityLight;",
    returnType = "I",
    parameters = listOf("Landroid/content/Context;")
)

// 3. GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int) -> int (if unobfuscated)
object ChineseSkillPlayServicesUtilLightCheckFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GooglePlayServicesUtilLight;",
    returnType = "I",
    parameters = listOf("Landroid/content/Context;", "I")
)

// 4. GooglePlayServicesUtilLight.ensurePlayServicesAvailable(Context, int) -> void (if unobfuscated)
object ChineseSkillPlayServicesUtilLightEnsureFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GooglePlayServicesUtilLight;",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;", "I")
)
