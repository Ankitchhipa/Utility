package com.itl.commonres.utils

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.itl.commonres.BuildConfig

/**
 * Google's privacy consent message (UMP). No ad may be requested until [canRequestAds] is true,
 * so the remote ad switch only takes effect once consent allows it.
 */
object AdsConsent {
    /** Debug builds only: start the splash with this boolean extra to act as a user in Europe. */
    const val EXTRA_DEBUG_EEA = "debug_consent_eea"

    private const val TAG = "AdsConsent"
    private const val INFO_TIMEOUT_MS = 10_000L
    private const val FORM_TIMEOUT_MS = 10_000L

    @JvmStatic
    @Volatile
    var canRequestAds = false
        private set

    private var remoteAdsOn = false

    /** Result of the Firebase "showAd" switch. */
    fun onRemoteSwitch(isOn: Boolean) {
        remoteAdsOn = isOn
        applyState()
    }

    /**
     * Refreshes the consent state and shows the message when the user still has to choose.
     * [onFinished] runs exactly once, also when offline or slow, so the app always opens.
     */
    fun gather(activity: Activity, onFinished: () -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val handler = Handler(Looper.getMainLooper())
        var isFinished = false
        val finish = {
            handler.removeCallbacksAndMessages(null)
            refresh(info)
            if (!isFinished) {
                isFinished = true
                onFinished()
            }
        }

        val params = ConsentRequestParameters.Builder()
        if (BuildConfig.DEBUG && activity.intent.getBooleanExtra(EXTRA_DEBUG_EEA, false)) {
            params.setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .build()
            )
        }

        handler.postDelayed({ finish() }, INFO_TIMEOUT_MS)
        info.requestConsentInfoUpdate(activity, params.build(), {
            val needsForm = info.consentStatus == ConsentInformation.ConsentStatus.REQUIRED
            if (isFinished || !needsForm) {
                finish()
            } else {
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ finish() }, FORM_TIMEOUT_MS)
                UserMessagingPlatform.loadConsentForm(activity, { form ->
                    // Too late to show it when the screen has already moved on; ask next time.
                    if (!isFinished && !activity.isFinishing && !activity.isDestroyed) {
                        handler.removeCallbacksAndMessages(null)
                        form.show(activity) { error ->
                            error?.let { Log.w(TAG, "Form not shown: ${it.message}") }
                            finish()
                        }
                    }
                }, { error ->
                    Log.w(TAG, "Form not loaded: ${error.message}")
                    finish()
                })
            }
        }, { error ->
            Log.w(TAG, "Consent info not updated: ${error.message}")
            finish()
        })
        // Answered on an earlier launch: open at once while the refresh continues. The saved answer
        // is only readable after requestConsentInfoUpdate has been called.
        if (info.canRequestAds()) finish()
    }

    /** True when the user must be able to change their choice from Settings. */
    fun isPrivacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    /** Reopens the message so the user can change their choice. */
    fun showPrivacyOptions(activity: Activity, onError: () -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            refresh(UserMessagingPlatform.getConsentInformation(activity))
            if (error != null) {
                Log.w(TAG, "Privacy options not shown: ${error.message}")
                onError()
            }
        }
    }

    private fun refresh(info: ConsentInformation) {
        canRequestAds = info.canRequestAds()
        Log.i(TAG, "status=${info.consentStatus} canRequestAds=$canRequestAds")
        applyState()
    }

    private fun applyState() {
        Constants.isAdShow = remoteAdsOn && canRequestAds
    }
}
