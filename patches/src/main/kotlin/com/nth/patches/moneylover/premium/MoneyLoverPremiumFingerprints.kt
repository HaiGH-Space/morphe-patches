package com.nth.patches.moneylover.premium

import app.morphe.patcher.Fingerprint

/**
 * Target fingerprints for Money Lover (com.bookmark.money) Premium unlock.
 */

/**
 * Root fingerprint matching preference.a.l0() method (isSubscriptionActive check).
 * Unlocks Premium and No-Ads across the entire app at the root level.
 */
object MoneyLoverIsSubscriptionActiveFingerprint : Fingerprint(
    definingClass = "Lcom/zoostudio/moneylover/preference/a;",
    name = "l0",
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("app_pref.SUBSCRIPTION_EXPIRE_DATE", "KEY_PURCHASE_TYPE")
)

/**
 * Root fingerprint matching preference.a.e0() method (isSubscriptionLinkWalletActive check).
 * Unlocks Linked Wallet (bank sync) features.
 */
object MoneyLoverIsSubscriptionLinkWalletActiveFingerprint : Fingerprint(
    definingClass = "Lcom/zoostudio/moneylover/preference/a;",
    name = "e0",
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("app_pref.SUBSCRIPTION_LINK_WALLET_EXPIRE_DATE")
)

/**
 * Root fingerprint matching preference.a.b0() method (isBpActive check).
 * Unlocks BP (Business/Budget Plan) features.
 */
object MoneyLoverIsBpActiveFingerprint : Fingerprint(
    definingClass = "Lcom/zoostudio/moneylover/preference/a;",
    name = "b0",
    returnType = "Z",
    parameters = emptyList(),
    strings = listOf("KEY_BP_EXPIRE")
)
