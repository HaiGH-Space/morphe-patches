package com.nth.patches.mapswithme.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object MapsWithMeConstants {
    val COMPATIBILITY_MAPS_WITH_ME = Compatibility(
        name = "MAPS.ME",
        packageName = "com.mapswithme.maps.pro",
        apkFileType = ApkFileType.XAPK,
//        signatures = setOf(
//            "73090b2880f08137a01fde3c0bdbc50666fa4f564a63f38d3fdfb5174e95a2fa"
//        ),
        targets = listOf(
            AppTarget(
                version = "18.0.72060-googleRelease",
                versionCode = 72060
            )
        )
    )
}
