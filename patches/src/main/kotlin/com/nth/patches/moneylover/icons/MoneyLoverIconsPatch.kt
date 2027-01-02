package com.nth.patches.moneylover.icons

import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.returnEarly
import com.nth.patches.moneylover.shared.MoneyLoverConstants.COMPATIBILITY_MONEY_LOVER

@Suppress("unused")
val moneyLoverIconsPatch = patch(
    name = "Unlock Icons",
    description = "Unlocks all paid category icon packs in the Icon Store for free download and selection.",
    default = true
) {
    compatibleWith(COMPATIBILITY_MONEY_LOVER)

    execute {
        // Force PaymentItem.isPurchased() to return true, treating all store icon packs as purchased
        MoneyLoverPaymentItemIsPurchasedFingerprint.method.returnEarly(true)
    }
}
