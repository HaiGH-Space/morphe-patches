package com.nth.patches.moneylover.icons

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

/**
 * Target fingerprints for Money Lover (com.bookmark.money) Icon Pack unlock.
 * Fully dynamic string-anchored fingerprints without hardcoded obfuscated class or method names.
 */

/**
 * Fingerprint matching PaymentItem.isPurchased() method.
 * Unlocks all paid category icon packs in Money Lover Store dynamically.
 * Anchored by checking that the class contains PaymentItem string constants (",purchased:", ",canShareToBuy: ").
 */
object MoneyLoverPaymentItemIsPurchasedFingerprint : Fingerprint(
    returnType = "Z",
    parameters = emptyList(),
    custom = { method, classDef ->
        val isPaymentItemClass = classDef.type.endsWith("/PaymentItem;") || classDef.methods.any { m ->
            try {
                m.implementation?.instructions?.any { inst ->
                    val ref = (inst as? ReferenceInstruction)?.reference?.toString().orEmpty()
                    ref.contains(",purchased:") || ref.contains(",canShareToBuy: ") || ref.contains("ITEM_SUB_PREMIUM")
                } == true
            } catch (_: Throwable) {
                false
            }
        }
        isPaymentItemClass && method.returnType == "Z" && method.parameterTypes.isEmpty() && method.name == "isPurchased"
    }
)
