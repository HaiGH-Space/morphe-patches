package com.nth.patches.wps.fingerprints

import app.morphe.patcher.Fingerprint

/**
 * Target fingerprints for WPS Office advertisement gates.
 */

object WpsAdPrivilegeFingerprint : Fingerprint(
    definingClass = "Lcn/wps/moffice/MofficeDelegateImpl;",
    name = "isAdPrivilege",
    returnType = "Z",
    parameters = emptyList()
)

object WpsAdOnlineGateFingerprint : Fingerprint(
    definingClass = "Lcn/wps/moffice/common/ADUtil;",
    name = "l",
    returnType = "Z",
    parameters = emptyList()
)
