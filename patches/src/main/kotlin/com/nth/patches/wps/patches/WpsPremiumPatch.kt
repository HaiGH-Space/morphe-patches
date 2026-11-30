package com.nth.patches.wps.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.nth.patches.wps.fingerprints.WpsAdOnlineGateFingerprint
import com.nth.patches.wps.fingerprints.WpsAdPrivilegeFingerprint
import com.nth.patches.wps.fingerprints.WpsBasicVipFingerprint
import com.nth.patches.wps.fingerprints.WpsCheckFromCacheFingerprint
import com.nth.patches.wps.fingerprints.WpsEnVasPackFingerprint
import com.nth.patches.wps.fingerprints.WpsEnVasPremiumFingerprint
import com.nth.patches.wps.fingerprints.WpsEnVasProFingerprint
import com.nth.patches.wps.fingerprints.WpsKEnVasHasPremiumFingerprint
import com.nth.patches.wps.fingerprints.WpsKEnVasPremiumFingerprint
import com.nth.patches.wps.fingerprints.WpsKEnVasProFingerprint
import com.nth.patches.wps.fingerprints.WpsMemberLevelFingerprint
import com.nth.patches.wps.fingerprints.WpsMemberListFingerprint
import com.nth.patches.wps.fingerprints.WpsOwnedPrivilegeDialogFingerprint
import com.nth.patches.wps.fingerprints.WpsPremiumFingerprint
import com.nth.patches.wps.fingerprints.WpsPrivilegeCheckExFingerprint
import com.nth.patches.wps.fingerprints.WpsPrivilegeCheckFingerprint
import com.nth.patches.wps.fingerprints.WpsPrivilegeCheckListExFingerprint
import com.nth.patches.wps.fingerprints.WpsPrivilegeCheckListFingerprint
import com.nth.patches.wps.fingerprints.WpsPrivilegeInterceptorFingerprint
import com.nth.patches.wps.fingerprints.WpsSeniorVipFingerprint
import com.nth.patches.wps.fingerprints.WpsSignatureUtilsFingerprint
import com.nth.patches.wps.fingerprints.WpsUpgradeTipsBarFingerprint
import com.nth.patches.wps.shared.WpsConstants.COMPATIBILITY_WPS
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod

private const val WPS_SUCCESS_RESPONSE = "Lcn/wps/moffice/vas/privilege/request/SuccessResponse;"
private const val WPS_PRIVILEGE_CONTEXT = "Lcn/wps/moffice/vas/privilege/request/VasContext;"

internal val bypassPrivilegeInterceptorOption = booleanOption(
    key = "bypassPrivilegeInterceptor",
    default = true,
    title = "Unlock premium tools (main switch)",
    description = "Answers every premium check with \"yes\"."
)

internal val unlockPremiumIdentityOption = booleanOption(
    key = "unlockPremiumIdentity",
    default = true,
    title = "Show a Pro account",
    description = "Shows your account as Premium, so upgrade banners and price cards go away."
)

internal val unlockMemberLevelOption = booleanOption(
    key = "unlockMemberLevel",
    default = true,
    title = "Open Pro menus",
    description = "Tells the app you have a Pro membership, which opens the menu entries locked behind it."
)

internal val unlockPrivilegeChecksOption = booleanOption(
    key = "unlockPrivilegeChecks",
    default = true,
    title = "Pass ownership checks",
    description = "Answers \"do I own this?\" with yes, so premium fonts, templates and PDF tools open."
)

internal val removeAdsOption = booleanOption(
    key = "removeAds",
    default = true,
    title = "Remove ads",
    description = "Tells the app you are ad-free, so banner and full-screen ads are never requested."
)

internal val hideOwnedPrivilegeDialogOption = booleanOption(
    key = "hideOwnedPrivilegeDialog",
    default = true,
    title = "Hide the \"already a member\" popup",
    description = "Stops the popup that says you are already a WPS Premium user."
)

internal val bypassAsyncPrivilegeChecksOption = booleanOption(
    key = "bypassAsyncPrivilegeChecks",
    default = true,
    title = "Hide the upgrade banner on tool pages",
    description = "Removes the storage and export-limit upsell banner shown above the tool pages."
)

internal val denyAiPrivilegesOption = booleanOption(
    key = "denyAiPrivileges",
    default = false,
    title = "Turn AI features off",
    description = "Answers every AI request as not owned. Use it only if an AI tool keeps loading forever."
)

internal val reportAdGateOfflineOption = booleanOption(
    key = "reportAdGateOffline",
    default = false,
    title = "Skip the ad pre-check",
    description = "Tells the app ads are off before it contacts the server, so those requests never start."
)

internal val passSignatureCheckOption = booleanOption(
    key = "passSignatureCheck",
    default = false,
    title = "Report the stock signature",
    description = "Only analytics reads this. It does not affect premium, ads or sign-in."
)

@Suppress("unused")
val wpsPremiumPatch = patch(
    name = "Unlock Premium & VIP",
    description = "Bypasses WPS Office premium and VIP checks to unlock all premium features.",
    default = true
) {
    compatibleWith(COMPATIBILITY_WPS)

    val bypassPrivilegeInterceptor by bypassPrivilegeInterceptorOption()
    val unlockPremiumIdentity by unlockPremiumIdentityOption()
    val unlockMemberLevel by unlockMemberLevelOption()
    val unlockPrivilegeChecks by unlockPrivilegeChecksOption()
    val removeAds by removeAdsOption()
    val hideOwnedPrivilegeDialog by hideOwnedPrivilegeDialogOption()
    val bypassAsyncPrivilegeChecks by bypassAsyncPrivilegeChecksOption()
    val denyAiPrivileges by denyAiPrivilegesOption()
    val reportAdGateOffline by reportAdGateOfflineOption()
    val passSignatureCheck by passSignatureCheckOption()

    execute {
        // 0. Base PremiumUtil.e() bypass
        WpsPremiumFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """
        )

        // 1. Premium identity
        if (unlockPremiumIdentity == true) {
            listOf(
                "EnVasPrivilegeUtil.d" to WpsEnVasPremiumFingerprint,
                "EnVasPrivilegeUtil.f" to WpsEnVasProFingerprint,
                "KEnVasAssembly.isPremiumVipMember" to WpsKEnVasPremiumFingerprint,
                "KEnVasAssembly.isProVipMember" to WpsKEnVasProFingerprint,
                "KEnVasAssembly.hasPremiumVipPrivilege" to WpsKEnVasHasPremiumFingerprint,
            ).forEach { (label, fingerprint) ->
                fingerprint.method.replaceWithCleanBody(
                    owner = fingerprint.classDef,
                    registerCount = 2,
                    label = label,
                    smaliBody = """
                        const/4 v0, 0x1
                        return v0
                    """
                )
            }
        }

        // 2. Member level
        if (unlockMemberLevel == true) {
            WpsMemberListFingerprint.method.replaceWithCleanBody(
                owner = WpsMemberListFingerprint.classDef,
                registerCount = 3,
                label = "PrivilegeAssembly.getAllMemberList",
                smaliBody = """
                    new-instance v0, Ljava/util/ArrayList;
                    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
                    const-string v1, "vip_pro"
                    invoke-virtual {v0, v1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
                    const-string v1, "vip_pro_plus"
                    invoke-virtual {v0, v1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
                    return-object v0
                """
            )

            WpsMemberLevelFingerprint.method.replaceWithCleanBody(
                owner = WpsMemberLevelFingerprint.classDef,
                registerCount = 2,
                label = "PrivilegeAssembly.getMemberLevel",
                smaliBody = """
                    const-string v0, "vip_pro_plus"
                    return-object v0
                """
            )

            listOf(
                "PrivilegeAssembly.isBasicVip" to WpsBasicVipFingerprint,
                "PrivilegeAssembly.isSeniorVip" to WpsSeniorVipFingerprint,
            ).forEach { (label, fingerprint) ->
                fingerprint.method.replaceWithCleanBody(
                    owner = fingerprint.classDef,
                    registerCount = 2,
                    label = label,
                    smaliBody = """
                        const/4 v0, 0x1
                        return v0
                    """
                )
            }
        }

        // 3. Synchronous privilege checks
        if (unlockPrivilegeChecks == true) {
            val aiGuard = denyAiPrivileges == true
            val instanceBody = if (aiGuard) """
                if-eqz p1, :grant
                const-string v1, "ai"
                invoke-virtual {p1, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                move-result v1
                if-eqz v1, :deny
                const-string v1, "_ai"
                invoke-virtual {p1, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :deny
                const-string v1, "aigc"
                invoke-virtual {p1, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :deny
                :grant
                const/4 v0, 0x1
                return v0
                :deny
                const/4 v0, 0x0
                return v0
            """ else """
                const/4 v0, 0x1
                return v0
            """

            val staticBody = if (aiGuard) """
                if-eqz p0, :grant
                const-string v1, "ai"
                invoke-virtual {p0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                move-result v1
                if-eqz v1, :deny
                const-string v1, "_ai"
                invoke-virtual {p0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :deny
                const-string v1, "aigc"
                invoke-virtual {p0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :deny
                :grant
                const/4 v0, 0x1
                return v0
                :deny
                const/4 v0, 0x0
                return v0
            """ else """
                const/4 v0, 0x1
                return v0
            """

            WpsCheckFromCacheFingerprint.method.replaceWithCleanBody(
                owner = WpsCheckFromCacheFingerprint.classDef,
                registerCount = 4,
                label = "PrivilegeAssembly.checkFromCache",
                smaliBody = instanceBody,
            )

            WpsEnVasPackFingerprint.method.replaceWithCleanBody(
                owner = WpsEnVasPackFingerprint.classDef,
                registerCount = 4,
                label = "EnVasPrivilegeUtil.e",
                smaliBody = staticBody,
            )

            WpsPrivilegeCheckFingerprint.method.replaceWithCleanBody(
                owner = WpsPrivilegeCheckFingerprint.classDef,
                registerCount = 5,
                label = "PrivilegeAssembly.check(String)",
                smaliBody = """
                    if-eqz p3, :done
                    new-instance v0, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilege;
                    invoke-direct {v0}, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilege;-><init>()V
                    invoke-interface {p3, v0}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}Callback;->c(Lcn/wpsx/module/communication/vas/bean/ConsumePrivilege;)V
                    invoke-interface {p3}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}Callback;->a()V
                    :done
                    return-void
                """
            )

            WpsPrivilegeCheckListFingerprint.method.replaceWithCleanBody(
                owner = WpsPrivilegeCheckListFingerprint.classDef,
                registerCount = 9,
                label = "PrivilegeAssembly.check(String[])",
                smaliBody = """
                    if-eqz p3, :done
                    new-instance v0, Ljava/util/HashMap;
                    invoke-direct {v0}, Ljava/util/HashMap;-><init>()V
                    if-nez p2, :skip_loop
                    array-length v1, p2
                    const/4 v2, 0x0
                    :loop
                    if-ge v2, v1, :skip_loop
                    aget-object v3, p2, v2
                    new-instance v4, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilege;
                    invoke-direct {v4}, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilege;-><init>()V
                    invoke-virtual {v0, v3, v4}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    add-int/lit8 v2, v2, 0x1
                    goto :loop
                    :skip_loop
                    invoke-interface {p3, v0}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}ListCallback;->b(Ljava/util/HashMap;)V
                    invoke-interface {p3}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}Callback;->a()V
                    :done
                    return-void
                """
            )

            WpsPrivilegeCheckExFingerprint.method.replaceWithCleanBody(
                owner = WpsPrivilegeCheckExFingerprint.classDef,
                registerCount = 5,
                label = "PrivilegeAssembly.checkEx(String)",
                smaliBody = """
                    if-eqz p3, :done
                    new-instance v0, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilegeEx;
                    invoke-direct {v0}, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilegeEx;-><init>()V
                    invoke-interface {p3, v0}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}CallbackEx;->c(Lcn/wpsx/module/communication/vas/bean/ConsumePrivilegeEx;)V
                    invoke-interface {p3}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}CallbackEx;->a()V
                    :done
                    return-void
                """
            )

            WpsPrivilegeCheckListExFingerprint.method.replaceWithCleanBody(
                owner = WpsPrivilegeCheckListExFingerprint.classDef,
                registerCount = 9,
                label = "PrivilegeAssembly.checkEx(String[])",
                smaliBody = """
                    if-eqz p3, :done
                    new-instance v0, Ljava/util/HashMap;
                    invoke-direct {v0}, Ljava/util/HashMap;-><init>()V
                    if-nez p2, :skip_loop
                    array-length v1, p2
                    const/4 v2, 0x0
                    :loop
                    if-ge v2, v1, :skip_loop
                    aget-object v3, p2, v2
                    new-instance v4, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilegeEx;
                    invoke-direct {v4}, Lcn/wpsx/module/communication/vas/bean/ConsumePrivilegeEx;-><init>()V
                    invoke-virtual {v0, v3, v4}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    add-int/lit8 v2, v2, 0x1
                    goto :loop
                    :skip_loop
                    invoke-interface {p3, v0}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}ListCallbackEx;->b(Ljava/util/HashMap;)V
                    invoke-interface {p3}, Lcn/wpsx/module/communication/vas/service/IPrivilegeAssembly${'$'}CallbackEx;->a()V
                    :done
                    return-void
                """
            )
        }

        // 4. Ads modification
        if (removeAds == true) {
            WpsAdPrivilegeFingerprint.method.replaceWithCleanBody(
                owner = WpsAdPrivilegeFingerprint.classDef,
                registerCount = 2,
                label = "MofficeDelegateImpl.isAdPrivilege",
                smaliBody = """
                    const/4 v0, 0x1
                    return v0
                """
            )
        }

        // 5. Tool-page upsell banner
        if (bypassAsyncPrivilegeChecks == true) {
            WpsUpgradeTipsBarFingerprint.method.replaceWithCleanBody(
                owner = WpsUpgradeTipsBarFingerprint.classDef,
                registerCount = 3,
                label = "UpgradeOrExpandTipsBarProcessor.e",
                smaliBody = """
                    const/4 v0, 0x0
                    invoke-interface {p2, v0}, Lcn/wps/moffice/common/tooltip/CheckShowCallback;->onResult(Z)V
                    return-void
                """
            )
        }

        // 6. Signature check
        if (passSignatureCheck == true) {
            WpsSignatureUtilsFingerprint.method.replaceWithCleanBody(
                owner = WpsSignatureUtilsFingerprint.classDef,
                registerCount = 2,
                label = "SignatureUtils.a",
                smaliBody = """
                    const/4 v0, 0x1
                    return v0
                """
            )
        }

        // 7. Privilege interceptor
        if (bypassPrivilegeInterceptor == true) {
            val method = WpsPrivilegeInterceptorFingerprint.method
            val registers = method.safeRegisterCount()

            method.replaceWithCleanBody(
                owner = WpsPrivilegeInterceptorFingerprint.classDef,
                registerCount = registers,
                label = "PrivilegeInterceptor.a",
                smaliBody = """
                    iget-object v1, p1, Lcn/wps/moffice/vas/privilege/intercept/InterceptorChain;->a:$WPS_PRIVILEGE_CONTEXT
                    new-instance v0, $WPS_SUCCESS_RESPONSE
                    invoke-direct {v0, v1}, $WPS_SUCCESS_RESPONSE-><init>($WPS_PRIVILEGE_CONTEXT)V
                    return-object v0
                """
            )
        }

        // 8. "Already owned" pay dialog
        if (hideOwnedPrivilegeDialog == true) {
            val method = WpsOwnedPrivilegeDialogFingerprint.method
            val instructions = method.implementation?.instructions ?: throw PatchException("owned_privilege_dialog run() has no body")
            var showIndex = -1
            instructions.forEachIndexed { index, instruction ->
                val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: return@forEachIndexed
                if (reference.definingClass == "Lcn/wps/moffice/common/beans/CustomDialog;" && reference.name == "show") {
                    showIndex = index
                }
            }

            if (showIndex < 0) {
                val alreadyNop = instructions.any { it.opcode == Opcode.NOP }
                if (alreadyNop) {
                    println("Premium: the \"already owned\" dialog show() call is already removed. Skipping.")
                } else {
                    throw PatchException("WPS premium patch: CustomDialog.show() not found in the owned-privilege dialog.")
                }
            } else {
                method.replaceInstruction(showIndex, "nop")
            }
        }

        // 9. Remote ad gate
        if (reportAdGateOffline == true) {
            val method = WpsAdOnlineGateFingerprint.method
            val registers = method.safeRegisterCount()
            method.replaceWithCleanBody(
                owner = WpsAdOnlineGateFingerprint.classDef,
                registerCount = registers,
                label = "ADUtil.l",
                smaliBody = """
                    const/4 v0, 0x1
                    return v0
                """
            )
        }
    }
}

private fun guard(ok: Boolean, message: String) {
    if (!ok) throw PatchException("WPS premium patch structural check failed: $message")
}

private fun MutableMethod.safeRegisterCount(): Int {
    val existing = try {
        implementation?.registerCount
    } catch (t: Throwable) {
        null
    }
    if (existing != null) return existing
    val isStatic = (accessFlags and 0x8) != 0
    return parameterTypes.size + (if (isStatic) 0 else 1) + 8
}

private fun MutableMethod.replaceWithCleanBody(
    owner: MutableClass,
    registerCount: Int,
    label: String,
    smaliBody: String,
): MutableMethod {
    guard(
        registerCount > parameterTypes.size,
        "$label register count $registerCount for ${parameterTypes.size} parameters"
    )
    val cleanMethod = ImmutableMethod(
        definingClass, name, parameters, returnType, accessFlags, annotations, hiddenApiRestrictions,
        MutableMethodImplementation(registerCount),
    ).toMutable()
    cleanMethod.addInstructions(0, smaliBody.trimIndent())
    owner.methods.remove(this)
    owner.methods.add(cleanMethod)
    return cleanMethod
}
