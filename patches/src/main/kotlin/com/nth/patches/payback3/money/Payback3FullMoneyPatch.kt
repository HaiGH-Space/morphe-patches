package com.nth.patches.payback3.money

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import com.nth.patches.payback3.shared.Payback3Constants.COMPATIBILITY_PAYBACK3

@Suppress("unused")
val payback3FullMoneyPatch = patch(
    name = "Full Money & Unlocks",
    description = "Unlocks all in-app purchases and grants 999,999 coins on game startup and resume.",
    default = true
) {
    compatibleWith(COMPATIBILITY_PAYBACK3)

    execute {
        try {
            Payback3UpdateAdsFingerprint.method.addInstructions(
                0,
                """
                    const/4 v1, 0x1
                    const/4 v2, 0x0

                    # Mark all IAPs as purchased
                    iget-object v0, p0, Lnet/apex_designs/pb3/PaybackActivity;->iapPurchased:[Z
                    if-nez v0, :skip_iap

                    :loop_iap
                    array-length v3, v0
                    if-ge v2, v3, :skip_iap
                    aput-boolean v1, v0, v2
                    add-int/lit16 v2, v2, 0x1
                    goto :loop_iap

                    :skip_iap
                    # Set Video_awardedCoins flag
                    iput-boolean v1, p0, Lnet/apex_designs/pb3/PaybackActivity;->Video_awardedCoins:Z

                    # Grant 999,999 coins
                    invoke-virtual {p0}, Landroid/content/Context;->getApplicationContext()Landroid/content/Context;
                    move-result-object v0
                    invoke-static {v0}, Landroid/preference/PreferenceManager;->getDefaultSharedPreferences(Landroid/content/Context;)Landroid/content/SharedPreferences;
                    move-result-object v0
                    invoke-interface {v0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                    move-result-object v0
                    const-string v1, "PBAwardCoins"
                    const v2, 0xf423f
                    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences${'$'}Editor;->putInt(Ljava/lang/String;I)Landroid/content/SharedPreferences${'$'}Editor;
                    move-result-object v0
                    invoke-interface {v0}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V

                    return-void
                """.trimIndent()
            )
        } catch (_: Throwable) {
        }
    }
}
