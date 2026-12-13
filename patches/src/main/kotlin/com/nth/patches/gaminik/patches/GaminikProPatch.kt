package com.nth.patches.gaminik.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import com.nth.patches.gaminik.fingerprints.*
import com.nth.patches.gaminik.shared.GaminikConstants.COMPATIBILITY_GAMINIK

@Suppress("unused")
val gaminikProPatch = patch(
    name = "Unlock Pro & Bypass Login",
    description = "Unlocks active points/trial windows, bypasses login checks, and enables offline translation unlimited.",
    default = true
) {
    compatibleWith(COMPATIBILITY_GAMINIK)
    dependsOn(gaminikBypassSecurityPatch)

    execute {
        val returnTrueSmali = """
            const/4 v0, 0x1
            return v0
        """.trimIndent()

        listOf(
            GaminikLoginCheckFingerprint,
            GaminikEntitlementCheckFingerprint,
            GaminikProCheckFingerprint,
            GaminikPremiumCheckFingerprint,
            GaminikPointsTrialCheckFingerprint
        ).forEach { fingerprint ->
            try {
                fingerprint.method.addInstructions(0, returnTrueSmali)
            } catch (_: Throwable) {
                // Ignore if method signature varies across versions
            }
        }

        try {
            GaminikPurchaseGuideLaunchFingerprint.method.addInstructions(
                0,
                """
                    return-void
                """.trimIndent()
            )
        } catch (_: Throwable) {
            // Ignore if purchase guide launch method varies
        }
    }
}
