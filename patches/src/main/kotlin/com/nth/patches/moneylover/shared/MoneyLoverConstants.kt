package com.nth.patches.moneylover.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object MoneyLoverConstants {
    val COMPATIBILITY_MONEY_LOVER = Compatibility(
        name = "Money Lover",
        packageName = "com.bookmark.money",
        apkFileType = ApkFileType.XAPK,
        appIconColor = 0x4CAF50
    )
}
