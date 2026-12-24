package com.intcount.missedme

import android.app.Activity
import android.os.SystemClock
import android.view.ViewGroup
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.concurrent.thread

/**
 * Consent, banner, interstitial and rewarded ads. The SDK calls back on background threads, so
 * everything that reaches the caller is moved to the main thread first.
 */
class AdsManager(private val activity: Activity, private val bannerContainer: ViewGroup) {
    private val policy = AdPolicy()
    private val consent = UserMessagingPlatform.getConsentInformation(activity)
    private var started = false
    private var banner: AdView? = null

    /** True when the player must be able to change their consent choice. */
    val needsPrivacyButton: Boolean
        get() = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    /** Asks for consent where the law requires it, then starts the ads. */
    fun start(onConsentKnown: () -> Unit) {
        val done = {
            onConsentKnown()
            startAdsIfAllowed()
        }
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { done() } },
            { done() },
        )
        // Consent from an earlier session is enough to start without waiting for the network.
        startAdsIfAllowed()
    }

    fun showPrivacyOptions() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { startAdsIfAllowed() }
    }

    /** Shows an ad if the policy allows one and it is loaded. Always calls [then] once. */
    fun showInterstitial(finishedLevel: Int, then: () -> Unit) {
        val allowed = started && policy.mayShowInterstitial(finishedLevel, SystemClock.elapsedRealtime())
        val ad = if (allowed) InterstitialAdPreloader.pollAd(BuildConfig.AD_INTERSTITIAL) else null
        if (ad == null) {
            then()
            return
        }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdDismissedFullScreenContent() = onMain {
                policy.onAdClosed(SystemClock.elapsedRealtime())
                then()
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                onMain(then)
        }
        ad.show(activity)
    }

    /**
     * Returns false when no video is ready. Otherwise calls [onClosed] once the player is back in
     * the game, with whether they earned the reward.
     */
    fun showRewarded(onClosed: (earned: Boolean) -> Unit): Boolean {
        val ad = (if (started) RewardedAdPreloader.pollAd(BuildConfig.AD_REWARDED) else null) ?: return false
        var earned = false
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() = onMain {
                policy.onAdClosed(SystemClock.elapsedRealtime())
                onClosed(earned)
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                onMain { onClosed(false) }
        }
        ad.show(activity) { onMain { earned = true } }
        return true
    }

    fun destroy() {
        bannerContainer.removeAllViews()
        banner?.destroy()
        banner = null
    }

    private fun startAdsIfAllowed() {
        if (started || !consent.canRequestAds()) return
        started = true
        val context = activity.applicationContext
        thread(name = "ads-init") {
            MobileAds.initialize(context, InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build())
            InterstitialAdPreloader.start(BuildConfig.AD_INTERSTITIAL, preload(BuildConfig.AD_INTERSTITIAL))
            RewardedAdPreloader.start(BuildConfig.AD_REWARDED, preload(BuildConfig.AD_REWARDED))
            onMain { loadBanner() }
        }
    }

    private fun preload(unitId: String) = PreloadConfiguration(AdRequest.Builder(unitId).build())

    private fun loadBanner() {
        val metrics = activity.resources.displayMetrics
        val widthDp = (bannerContainer.width / metrics.density).toInt()
        val size = AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp)
        val view = AdView(activity)
        banner = view
        bannerContainer.addView(view)
        view.loadAd(
            BannerAdRequest.Builder(BuildConfig.AD_BANNER, size).build(),
            object : AdLoadCallback<BannerAd> {},
        )
    }

    private fun onMain(action: () -> Unit) {
        activity.runOnUiThread {
            if (!activity.isDestroyed) action()
        }
    }
}
