package com.nth.patches.expressiveisland.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Target fingerprints for Expressive Island (app.expressiveisland) Pro features unlock.
 */

// 1. Matches gw1#toString() -> String (used to resolve obfuscated ProBillingState class dynamically)
object ExpressiveIslandProBillingStateToStringFingerprint : Fingerprint(
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    strings = listOf("ProBillingState(isConnected=")
)

// 2. Matches iu1#p(boolean, boolean, boolean) -> void (saves Pro status to expressive_island_billing_cache)
object ExpressiveIslandProBillingCacheSaveFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Z", "Z", "Z"),
    strings = listOf("expressive_island_billing_cache", "last_known_pro")
)

// 3. Matches iu1#h(xx1) -> boolean (checks if a product ID belongs to monthly or lifetime Pro)
object ExpressiveIslandCheckProProductFingerprint : Fingerprint(
    returnType = "Z",
    strings = listOf("expressive_island_pro_monthly", "expressive_island_pro_lifetime")
)

// 4. Matches iu1#l(...) -> void (processes Google Play billing query results)
object ExpressiveIslandProcessPurchasesFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("Expressive Island Pro is active. All integrations are unlocked.")
)

// 5. Matches p91#O(boolean, boolean, Context, sl0, boolean, boolean) -> boolean (limits free plan to 2 integrations)
object ExpressiveIslandCheckFreeIntegrationsLimitFingerprint : Fingerprint(
    returnType = "Z",
    strings = listOf("The free plan includes 2 integrations. Upgrade to Pro for unlimited integrations.")
)


