/*
 * Copyright © 2026 hxreborn
 * https://github.com/hxreborn/morphe-patches
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Ported from hxreborn/morphe-patches (extensions/shared/.../gms/GmsCoreSignIn.java).
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */
package com.nth.patches.extension.microg

import android.accounts.AccountManager
import android.accounts.AccountManagerCallback
import android.accounts.AccountManagerFuture
import android.app.Activity
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.widget.Toast
import org.json.JSONObject
import java.lang.reflect.Constructor
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

@Suppress("unused")
object GmsCoreSignIn {
    private const val TAG = "GmsCoreSignIn"
    private const val MARKER = '\u0001'
    private val MARKED_FIELD = Pattern.compile("(\\w+)=$MARKER(\\d+)$MARKER")

    @JvmStatic
    fun getCredential(activity: Activity?, serverClientId: String?, callback: Any) {
        if (activity == null) {
            fail(callback, "NO_ACTIVITY", "No activity available")
            return
        }
        if (serverClientId.isNullOrEmpty()) {
            fail(callback, "MISSING_SERVER_CLIENT_ID", "CredentialManager requires a serverClientId.")
            return
        }
        if (!MicroG.isInstalled(activity)) {
            Toast.makeText(activity, MicroG.signInRequirement(), Toast.LENGTH_LONG).show()
            fail(callback, "UNKNOWN", "${MicroG.label()} is not installed")
            return
        }

        AccountManager.get(activity).getAuthTokenByFeatures(
            MicroG.accountType(),
            "audience:server:client_id:$serverClientId",
            null,
            activity,
            null,
            null,
            TokenCallback(callback),
            null,
        )
    }

    private fun successClass(): Class<*> = Class.forName("<success-class>")
    private fun failureClass(): Class<*> = Class.forName("<failure-class>")
    private fun resultClass(): Class<*> = Class.forName("<result-class>")

    private fun succeed(callback: Any, idToken: String, accountName: String?) {
        try {
            val claims = decodeClaims(idToken)
            val email = claims.optStringOrNull("email") ?: accountName ?: ""
            val fields = mapOf<String, String?>(
                "displayName" to claims.optStringOrNull("name"),
                "givenName" to claims.optStringOrNull("given_name"),
                "familyName" to claims.optStringOrNull("family_name"),
                "email" to email,
                "id" to email,
                "uniqueId" to (claims.optStringOrNull("sub") ?: email),
                "idToken" to idToken,
                "profilePictureUri" to claims.optStringOrNull("picture"),
            )

            val successConstructor = singleArgumentConstructor(successClass())
            val credential = newCredential(successConstructor.parameterTypes[0], fields)
            complete(callback, successConstructor.newInstance(credential))
        } catch (throwable: Throwable) {
            Log.e(TAG, "Could not deliver the credential", throwable)
            fail(callback, "UNKNOWN", throwable.message.toString())
        }
    }

    private fun newCredential(credentialClass: Class<*>, fields: Map<String, String?>): Any {
        val constructor = stringConstructor(credentialClass)
        val parameterCount = constructor.parameterTypes.size
        val markers = Array<Any>(parameterCount) { i -> "$MARKER$i$MARKER" }
        val arguments = arrayOfNulls<Any>(parameterCount)
        val matcher = MARKED_FIELD.matcher(constructor.newInstance(*markers).toString())
        while (matcher.find()) {
            val fieldName = matcher.group(1) ?: continue
            val index = matcher.group(2)?.toIntOrNull() ?: continue
            arguments[index] = fields[fieldName]
        }
        return constructor.newInstance(*arguments)
    }

    private fun stringConstructor(type: Class<*>): Constructor<*> {
        for (constructor in type.constructors) {
            val params = constructor.parameterTypes
            if (params.isNotEmpty() && params.all { it === String::class.java }) {
                return constructor
            }
        }
        throw NoSuchMethodException("${type.name} has no String constructor")
    }

    private fun singleArgumentConstructor(type: Class<*>): Constructor<*> {
        for (constructor in type.constructors) {
            if (constructor.parameterTypes.size == 1) {
                return constructor
            }
        }
        throw NoSuchMethodException("${type.name} has no single-argument constructor")
    }

    private fun fail(callback: Any, type: String, message: String) {
        try {
            val failureConstructor = failureClass().constructors.firstOrNull { constructor ->
                val params = constructor.parameterTypes
                params.size == 3 && params[0].isEnum
            } ?: throw NoSuchMethodException("No failure constructor")

            val failureType = enumValue(failureConstructor.parameterTypes[0], type)
            complete(callback, failureConstructor.newInstance(failureType, message, null))
        } catch (throwable: Throwable) {
            Log.e(TAG, "Could not deliver the failure", throwable)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun enumValue(typeClass: Class<*>, name: String): Any =
        java.lang.Enum.valueOf(typeClass as Class<out Enum<*>>, name)

    private fun complete(callback: Any, value: Any) {
        val resultConstructor = resultClass().getDeclaredConstructor(Any::class.java)
        resultConstructor.isAccessible = true
        val invoke = callback.javaClass.getMethod("invoke", Any::class.java)
        invoke.isAccessible = true
        invoke.invoke(callback, resultConstructor.newInstance(value))
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null

    private fun decodeClaims(idToken: String): JSONObject = try {
        val parts = idToken.split('.')
        if (parts.size < 2) {
            JSONObject()
        } else {
            val payload = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            JSONObject(String(payload, StandardCharsets.UTF_8))
        }
    } catch (_: Throwable) {
        JSONObject()
    }

    private class TokenCallback(private val callback: Any) : AccountManagerCallback<Bundle> {
        override fun run(future: AccountManagerFuture<Bundle>) {
            try {
                val result = future.result
                val idToken = result.getString(AccountManager.KEY_AUTHTOKEN)
                if (idToken == null) {
                    fail(callback, "NO_CREDENTIAL", "GmsCore returned no token")
                    return
                }
                succeed(callback, idToken, result.getString(AccountManager.KEY_ACCOUNT_NAME))
            } catch (throwable: Throwable) {
                fail(callback, "UNKNOWN", throwable.message.toString())
            }
        }
    }
}
