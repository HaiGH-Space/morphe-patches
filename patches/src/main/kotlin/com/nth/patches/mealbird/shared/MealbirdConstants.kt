package com.nth.patches.mealbird.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object MealbirdConstants {
    val COMPATIBILITY_MEALBIRD = Compatibility(
        name = "Mealbird",
        packageName = "app.mealbird",
        apkFileType = ApkFileType.XAPK,
        appIconColor = 0x4CAF50,
        targets = listOf(
            AppTarget(
                version = "1.2.1",
                versionCode = 35
            )
        )
    )
}
