package com.nth.patches.gaminik.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import com.nth.patches.gaminik.fingerprints.GaminikLimitCheckFingerprint
import com.nth.patches.gaminik.shared.GaminikConstants.COMPATIBILITY_GAMINIK

@Suppress("unused")
val gaminikLimitsPatch = patch(
    name = "Remove Font & Glossary Limits",
    description = "Removes free-tier restrictions on custom fonts and glossary word counts for unlimited vocabulary and font imports.",
    default = false
) {
    compatibleWith(COMPATIBILITY_GAMINIK)
    dependsOn(gaminikProPatch)

    execute {
        val returnFalseSmali = """
            const/4 v0, 0x0
            return v0
        """.trimIndent()

        try {
            GaminikLimitCheckFingerprint.method.addInstructions(0, returnFalseSmali)
        } catch (_: Throwable) {
            // Ignore if method varies
        }
    }
}
