/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** No authentication result is persisted or reused for another reveal/copy operation. */
internal class PasswordAuthentication(
    private val activity: Activity,
    private val launchCredential: (Intent) -> Unit,
    private val message: (String) -> Unit,
) {
    private var pending: (() -> Unit)? = null
    private var cancellation: CancellationSignal? = null
    private var generation = 0

    fun authenticate(action: () -> Unit) {
        if (pending != null) return
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceSecure != true) {
            message("Set a device screen lock in Android Settings to reveal or copy passwords.")
            return
        }
        pending = action
        val token = ++generation
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val signal = CancellationSignal().also { cancellation = it }
                BiometricPrompt.Builder(activity)
                    .setTitle("Unlock saved password")
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                    .build()
                    .authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            if (token == generation) finish(true)
                        }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (token == generation) {
                                finish(false)
                                message("Authentication cancelled or unavailable. Try again.")
                            }
                        }
                    })
            } else {
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent("Unlock saved password", "Confirm your device screen lock")
                if (intent == null) {
                    finish(false)
                    message("Device authentication is unavailable.")
                } else launchCredential(intent)
            }
        } catch (_: Exception) {
            finish(false)
            message("Device authentication is unavailable. Try again.")
        }
    }

    fun credentialResult(resultCode: Int) = finish(resultCode == Activity.RESULT_OK)

    private fun finish(success: Boolean) {
        val action = pending
        pending = null
        cancellation = null
        if (success && !activity.isFinishing && !activity.isDestroyed) action?.invoke()
    }

    fun cancel() {
        generation++
        pending = null
        cancellation?.cancel()
        cancellation = null
    }
}
