package com.nth.patches.chineseskill.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.nth.patches.chineseskill.fingerprints.ChineseSkillApiAvailabilityLightCheckFingerprint
import com.nth.patches.chineseskill.fingerprints.ChineseSkillApiAvailabilityLightContextCheckFingerprint
import com.nth.patches.chineseskill.fingerprints.ChineseSkillPlayServicesUtilLightCheckFingerprint
import com.nth.patches.chineseskill.fingerprints.ChineseSkillPlayServicesUtilLightEnsureFingerprint
import com.nth.patches.chineseskill.shared.ChineseSkillConstants.COMPATIBILITY_CHINESE_SKILL
import com.nth.patches.chineseskill.shared.ChineseSkillMicroGRoutes
import com.nth.patches.chineseskill.shared.MICROG_PACKAGE
import com.nth.patches.chineseskill.shared.MICROG_VENDOR
import com.nth.patches.chineseskill.shared.safeInstructions
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod

private fun gmsStringReplacements(): Map<String, String> = buildMap {
    put("com.google", MICROG_VENDOR)
    put("com.google.android.gms", MICROG_PACKAGE)
    (ChineseSkillMicroGRoutes.PERMISSIONS + ChineseSkillMicroGRoutes.ACTIONS + ChineseSkillMicroGRoutes.AUTHORITIES).forEach { name ->
        put(name, name.replace("com.google", MICROG_VENDOR))
    }
}

private fun contentUriReplacement(value: String): String? {
    if (!value.startsWith("content://")) return null
    for (authority in ChineseSkillMicroGRoutes.AUTHORITIES) {
        val prefix = "content://$authority"
        if (value.startsWith(prefix)) {
            return "content://" + authority.replace("com.google", MICROG_VENDOR) + value.substring(prefix.length)
        }
    }
    return null
}

private fun replacementFor(instruction: Instruction, replacements: Map<String, String>): String? {
    if (instruction.opcode != Opcode.CONST_STRING && instruction.opcode != Opcode.CONST_STRING_JUMBO) {
        return null
    }
    val value = ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string ?: return null
    return replacements[value] ?: contentUriReplacement(value)
}

private fun MutableClass.forceBody(method: MutableMethod, body: String, label: String) {
    val existingRegisters = try {
        method.implementation?.registerCount
    } catch (t: Throwable) {
        null
    }
    val registerCount = existingRegisters ?: run {
        val isStatic = (method.accessFlags and 0x8) != 0
        method.parameterTypes.size + (if (isStatic) 0 else 1) + 8
    }

    val fresh = ImmutableMethod(
        method.definingClass,
        method.name,
        method.parameters,
        method.returnType,
        method.accessFlags,
        method.annotations,
        method.hiddenApiRestrictions,
        MutableMethodImplementation(registerCount),
    ).toMutable()

    fresh.addInstructions(0, body)
    methods.remove(method)
    methods.add(fresh)
}

@Suppress("unused")
val chineseSkillMicroGAuthPatch = patch(
    name = "MicroG Auth & Play Services Bypass",
    description = "Bypasses Google Play Services availability checks and routes GMS calls to MicroG RE for Google Sign-In in ChineseSkill.",
    default = true
) {
    compatibleWith(COMPATIBILITY_CHINESE_SKILL)
    dependsOn(chineseSkillMicroGManifestPatch)

    execute {
        // 1. Rewrite GMS strings across DEX classes
        val replacements = gmsStringReplacements()
        val targets = mutableListOf<ClassDef>()
        var skippedCorrupt = 0

        classDefForEach { classDef ->
            val hit = classDef.methods.any { method ->
                method.safeInstructions().any { replacementFor(it, replacements) != null }
            }
            if (hit) targets += classDef
        }

        var edits = 0
        for (classDef in targets) {
            val mutableClass = mutableClassDefBy(classDef)
            for (method in mutableClass.methods) {
                val instructions = method.safeInstructions()
                if (instructions.isEmpty()) {
                    skippedCorrupt++
                    continue
                }
                instructions.forEachIndexed { index, instruction ->
                    val replacement = replacementFor(instruction, replacements) ?: return@forEachIndexed
                    val register = (instruction as OneRegisterInstruction).registerA
                    method.replaceInstruction(index, "const-string v$register, \"$replacement\"")
                    edits++
                }
            }
        }

        if (edits == 0) {
            var alreadyApplied = false
            classDefForEach { classDef ->
                if (!alreadyApplied) {
                    alreadyApplied = classDef.methods.any { method ->
                        method.safeInstructions().any { instruction ->
                            ((instruction as? ReferenceInstruction)?.reference as? StringReference)
                                ?.string?.contains(MICROG_VENDOR) == true
                        }
                    }
                }
            }

            if (alreadyApplied) {
                println("MicroG: Google Play services strings are already rewritten. Skipping.")
            } else {
                throw PatchException(
                    "ChineseSkill MicroG patch: no Google Play services string was rewritten and $MICROG_VENDOR is not present."
                )
            }
        } else {
            println("MicroG: rewrote $edits Google Play services string(s) in ${targets.size} class(es).")
        }

        // 2. Force availability check methods to return SUCCESS (0 = ConnectionResult.SUCCESS)
        val availabilityMethods = listOfNotNull(
            ChineseSkillApiAvailabilityLightCheckFingerprint.methodOrNull,
            ChineseSkillApiAvailabilityLightContextCheckFingerprint.methodOrNull,
            ChineseSkillPlayServicesUtilLightCheckFingerprint.methodOrNull
        )

        if (availabilityMethods.isEmpty()) {
            throw PatchException("ChineseSkill MicroG patch: no Google Play Services availability check method found.")
        }

        for (method in availabilityMethods.distinct()) {
            val owner = mutableClassDefBy(method.definingClass)
            val targetMethod = owner.methods.firstOrNull {
                it.name == method.name && it.returnType == method.returnType && it.parameterTypes == method.parameterTypes
            }
            if (targetMethod != null) {
                owner.forceBody(
                    targetMethod,
                    "const/4 v0, 0x0\nreturn v0",
                    method.name
                )
            }
        }

        ChineseSkillPlayServicesUtilLightEnsureFingerprint.methodOrNull?.let { ensureMethod ->
            val owner = mutableClassDefBy(ensureMethod.definingClass)
            val targetMethod = owner.methods.firstOrNull {
                it.name == ensureMethod.name && it.returnType == "V" && it.parameterTypes == ensureMethod.parameterTypes
            }
            if (targetMethod != null) {
                owner.forceBody(
                    targetMethod,
                    "return-void",
                    ensureMethod.name
                )
            }
        }
    }
}
