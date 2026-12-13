package com.nth.patches.gaminik.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import com.nth.patches.gaminik.fingerprints.GaminikCoinCheckFingerprint
import com.nth.patches.gaminik.shared.GaminikConstants.COMPATIBILITY_GAMINIK

@Suppress("unused")
val gaminikCoinsPatch = patch(
    name = "Bypass Coins & Billing",
    description = "Bypasses coin deduction, grants unlimited coins/balance, and auto-completes billing callbacks.",
    default = false
) {
    compatibleWith(COMPATIBILITY_GAMINIK)
    dependsOn(gaminikProPatch)

    execute {
        val returnLargeIntSmali = """
            const v0, 0xf4240
            return v0
        """.trimIndent()

        try {
            GaminikCoinCheckFingerprint.method.addInstructions(0, returnLargeIntSmali)
        } catch (_: Throwable) {
            // Ignore if method varies
        }
    }
}
