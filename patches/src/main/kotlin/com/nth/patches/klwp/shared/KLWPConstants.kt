/*
 * Copyright (C) 2026 HaiGH-Space
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nth.patches.klwp.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

internal const val KLWP_PACKAGE_NAME = "org.kustom.wallpaper"

object KLWPConstants {
    val COMPATIBILITY_KLWP = Compatibility(
        name = "KLWP Live Wallpaper Maker",
        packageName = KLWP_PACKAGE_NAME,
        apkFileType = ApkFileType.APKM,
        signatures = setOf(
            "bfe5cd5ee4f81c5a29cd335b89e9e31208d0289a5e5b4ba2d49bad065b450a4c"
        ),
        targets = listOf(
            AppTarget(
                version = "3.83b635712",
                versionCode = 383635712,
                minSdk = 29,
            )
        )
    )
}
