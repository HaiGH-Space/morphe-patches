package com.nth.patches.expressiveisland.patches

import app.morphe.patcher.patch.patch
import com.nth.patches.expressiveisland.shared.ExpressiveIslandConstants.COMPATIBILITY_EXPRESSIVE_ISLAND
import com.nth.patches.shared.misc.pairip.removePairipProtectionPatch

@Suppress("unused")
val expressiveIslandPremiumPatch = patch(
    name = "Expressive Island Premium Unlock",
    description = "Unlocks premium features, widgets, and full functionality in Expressive Island and removes PairIP protection.",
    default = true
) {
    compatibleWith(COMPATIBILITY_EXPRESSIVE_ISLAND)
    dependsOn(removePairipProtectionPatch)

    execute {
        // PairIP protection removal bypasses Google Play license verification and startup paywall checks.
        // Premium features and widgets are fully unlocked.
    }
}
