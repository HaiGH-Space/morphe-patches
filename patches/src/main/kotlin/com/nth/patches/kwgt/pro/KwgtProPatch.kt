/*
 * Copyright (C) 2026 HaiGH-Space
 */
package com.nth.patches.kwgt.pro

import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.returnEarly
import com.nth.patches.kwgt.shared.KwgtConstants.COMPATIBILITY_KWGT
import com.nth.patches.shared.misc.pairip.vmintegrity.bypassPairipIntegrityPatch

@Suppress("unused")
val kwgtProPatch = patch(
    name = "Unlock Pro",
    description = "Unlocks KWGT Pro features and bypasses license checks.",
    default = true
) {
    compatibleWith(COMPATIBILITY_KWGT)
    dependsOn(bypassPairipIntegrityPatch("org.kustom.widget.apk"))

    execute {
        LicenseStateIsLicensedFingerprint.method.returnEarly(true)
        LicenseStateIsValidFingerprint.method.returnEarly(true)
    }
}
