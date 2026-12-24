// SPDX-FileCopyrightText: 2026 MadKarma <me@madkarma.top>
// SPDX-License-Identifier: AGPL-3.0-or-later
/*
 * Copyright (C) 2026 HaiGH-Space
 */
package com.nth.patches.shared.misc.pairip.vmintegrity

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.util.returnEarly
import org.w3c.dom.Element

private const val IDENTITY_CRISIS_EXTENSION_CLASS_DESCRIPTOR = "Ltop/madkarma/universal/signature/IdentityCrisis;"
private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a")

@Suppress("unused")
val bypassPairipIntegrityPatch: Patch = patch(
    name = "Bypass PairIP Integrity",
    description = "Redirects PairIP VM raw APK file opens at the native layer using PLT/GOT hooking, disables telemetry collection, and neutralizes PairIP license checks to bypass Play Integrity verification.",
    default = false
) {
    extendWith("extensions/pairip-vm.mpe")

    execute {
        // Fail-Fast Check: Play Keystore VM Encryption
        val keyStoreDef = classDefByOrNull(KEYSTORE_MANAGER_CLASS)
        if (keyStoreDef?.methods?.any { it.name == "isEncryptionKeyPresent" } == true) {
            throw PatchException("PairIP Play Keystore VM encryption is active in target APK and cannot be bypassed dynamically.")
        }

        // 0. Embed libIdentityCrisis.so only for ABIs present in the target APK (to avoid
        //    breaking Android's native library extraction), plus optional original APK asset.
        val loader = object {}.javaClass.classLoader
        val appNativeLibs = listApkEntries("lib/").filter { it.endsWith(".so") }
        val targetAbis = if (appNativeLibs.isEmpty()) {
            SUPPORTED_ABIS
        } else {
            SUPPORTED_ABIS.filter { abi -> appNativeLibs.any { it.startsWith("lib/$abi/") } }
        }
        if (targetAbis.isEmpty()) {
            throw PatchException("No supported native ABI found in target APK (supported: ${SUPPORTED_ABIS.joinToString()}).")
        }

        for (abi in targetAbis) {
            val resPath = "lib/$abi/libIdentityCrisis.so"
            val stream = loader.getResourceAsStream(resPath) ?: continue
            val target = resourceFile(resPath, false)
            target.parentFile?.mkdirs()
            stream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        }
        for (assetPath in listOf("assets/IdentityCrisis/base.apk.delta", "assets/IdentityCrisis/base.apk")) {
            val stream = loader.getResourceAsStream(assetPath) ?: continue
            val target = resourceFile(assetPath, false)
            target.parentFile?.mkdirs()
            stream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            break
        }

        // 1. Manifest Cleaning & Telemetry Switch Deactivation
        val packageName = document("AndroidManifest.xml").use { doc ->
            val pkg = doc.documentElement.getAttribute("package")
            val appList = doc.getElementsByTagName("application")
            if (appList.length > 0) {
                val appElement = appList.item(0) as? Element
                if (appElement != null) {
                    // Restore application class if PairIP wrapper
                    if (appElement.getAttribute("android:name") == "com.pairip.application.Application") {
                        val wrapperClass = classDefByOrNull("Lcom/pairip/application/Application;")
                        val superName = wrapperClass?.superclass
                        if (superName != null && superName.length > 2) {
                            val cleanSuperName = superName.substring(1, superName.length - 1).replace('/', '.')
                            appElement.setAttribute("android:name", cleanSuperName)
                        } else {
                            appElement.removeAttribute("android:name")
                        }
                    }

                    val metaDataNodes = doc.getElementsByTagName("meta-data")
                    for (i in metaDataNodes.length - 1 downTo 0) {
                        val meta = metaDataNodes.item(i) as? Element ?: continue
                        val name = meta.getAttribute("android:name")
                        if (name.startsWith("com.pairip.")) {
                            meta.parentNode?.removeChild(meta)
                        }
                    }
                }
            }

            // Remove CHECK_LICENSE permission
            val permissionList = doc.getElementsByTagName("uses-permission")
            for (i in permissionList.length - 1 downTo 0) {
                val element = permissionList.item(i) as? Element ?: continue
                if (element.getAttribute("android:name") == "com.android.vending.CHECK_LICENSE") {
                    element.parentNode?.removeChild(element)
                }
            }

            // Remove com.pairip.* components
            for (tag in listOf("activity", "activity-alias", "service", "receiver", "provider")) {
                val nodes = doc.getElementsByTagName(tag)
                for (i in nodes.length - 1 downTo 0) {
                    val element = nodes.item(i) as? Element ?: continue
                    val name = element.getAttribute("android:name")
                    if (name.startsWith("com.pairip.")) {
                        element.parentNode?.removeChild(element)
                    }
                }
            }

            pkg
        }

        // 2. LicenseClient Neutralization (initializeLicenseCheck is handled by removePairipProtectionPatch)
        val licenseClientDef = classDefByOrNull(LICENSE_CLIENT_CLASS)
        if (licenseClientDef != null) {
            val mutableClient = mutableClassDefBy(licenseClientDef)
            mutableClient.methods.forEach { method ->
                when (method.name) {
                    "performLocalInstallerCheck", "isIsolated" -> method.returnEarly(true)
                    "onActivityCreate" -> method.returnEarly()
                }
            }
        }

        // 3. Response Validator & License Response Helper
        for (validatorType in listOf("Lcom/pairip/licensecheck/ResponseValidator;", "Lcom/pairip/licensecheck/LicenseResponseHelper;")) {
            val classDef = classDefByOrNull(validatorType)
            if (classDef != null) {
                val mutableClass = mutableClassDefBy(classDef)
                mutableClass.methods.filter { it.name == "validateResponse" }.forEach { method ->
                    if (method.returnType == "V") method.returnEarly() else method.returnEarly(true)
                }
            }
        }

        // 4. SignatureCheck Neutralization
        val signatureCheckDef = classDefByOrNull("Lcom/pairip/SignatureCheck;")
        if (signatureCheckDef != null) {
            val mutableClass = mutableClassDefBy(signatureCheckDef)
            mutableClass.methods.forEach { method ->
                when (method.name) {
                    "verifyIntegrity" -> method.returnEarly()
                    "verifySignatureMatches" -> method.returnEarly(true)
                }
            }
        }

        // 5. Keep StartupLauncher.launch and VMRunner alive for apps that run code in the PairIP VM.
        val vmRunnerDef = classDefByOrNull("Lcom/pairip/VMRunner;")

        // 6. Early Initialization Hook: CoreComponentFactory
        val coreFactoryClass = classDefByOrNull(CORE_COMPONENT_FACTORY_CLASS)
        if (coreFactoryClass != null) {
            if (packageName.isNullOrBlank()) {
                throw PatchException("AndroidManifest.xml has no package attribute.")
            }
            CoreComponentFactoryFingerprint.methodOrNull?.addInstructions(
                0,
                """
                    const-string t0, "$packageName"
                    const-string t1, ""
                    const/4 t2, 0x0
                    invoke-static { t0, t1, t2 }, $IDENTITY_CRISIS_EXTENSION_CLASS_DESCRIPTOR->initializeNativeFileAccess(Ljava/lang/String;Ljava/lang/String;Z)V
                """.trimIndent()
            )
        }

        // 7. Redirection Trigger Hook: arm after libpairipcore.so loads (matching loadPairipLibrary.after).
        if (vmRunnerDef != null) {
            val clinitMethod = PairipCoreLoadFingerprint.methodOrNull
            val insertIndex = clinitMethod?.implementation?.instructions?.size?.minus(1)
            if (clinitMethod != null && insertIndex != null && insertIndex >= 0) {
                clinitMethod.addInstructions(
                    insertIndex,
                    """
                        const-string t0, "libpairipcore.so"
                        invoke-static { t0 }, $IDENTITY_CRISIS_EXTENSION_CLASS_DESCRIPTOR->redirectRawApkOpensAfterFork(Ljava/lang/String;)V
                    """.trimIndent()
                )
            }
        }
    }
}
