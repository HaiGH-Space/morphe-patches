package com.nth.patches.payback3.money

import app.morphe.patcher.Fingerprint

object Payback3UpdateAdsFingerprint : Fingerprint(
    definingClass = "Lnet/apex_designs/pb3/PaybackActivity;",
    name = "updateAds",
    returnType = "V",
    parameters = listOf()
)
