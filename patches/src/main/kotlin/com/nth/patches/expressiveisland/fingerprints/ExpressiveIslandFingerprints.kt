package com.nth.patches.expressiveisland.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Target fingerprints for Expressive Island (app.expressiveisland) premium and pro feature checks.
 */
internal object ExpressiveIslandLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lapp/expressiveisland/MainActivity;",
    name = "onCreate",
    parameters = listOf("Landroid/os/Bundle;"),
    returnType = "V"
)
