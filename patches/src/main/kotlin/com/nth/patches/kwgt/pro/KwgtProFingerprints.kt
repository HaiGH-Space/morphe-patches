/*
 * Copyright (C) 2026 HaiGH-Space
 */
package com.nth.patches.kwgt.pro

import app.morphe.patcher.Fingerprint

internal object LicenseStateIsLicensedFingerprint : Fingerprint(
    definingClass = "Lorg/kustom/billing/LicenseState;",
    name = "isLicensed",
    returnType = "Z",
)

internal object LicenseStateIsValidFingerprint : Fingerprint(
    definingClass = "Lorg/kustom/billing/LicenseState;",
    name = "isValid",
    returnType = "Z",
)
