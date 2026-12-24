package com.intcount.missedme

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.LinearLayout

/** Hosts the game, which is the page in assets/index.html, and shows native ads around it. */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var ads: AdsManager

    @Volatile
    private var needsPrivacyButton = false

    @SuppressLint("SetJavaScriptEnabled") // The page is our own and loads nothing from the network.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.textZoom = 100
            setBackgroundColor(getColor(R.color.background))
            overScrollMode = View.OVER_SCROLL_NEVER
            addJavascriptInterface(Bridge(), "App")
        }
        // The banner is at the top, because players drag near the bottom and would tap it by mistake.
        val banner = FrameLayout(this)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(banner, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(web, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            setOnApplyWindowInsetsListener { view, insets ->
                view.padForSystemBars(insets)
                insets
            }
        })

        ads = AdsManager(this, banner)
        web.loadUrl("file:///android_asset/index.html")
        // Wait for the first layout, because the banner needs to know its width.
        banner.post {
            if (!isDestroyed) ads.start { needsPrivacyButton = ads.needsPrivacyButton }
        }
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onPause() {
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        ads.destroy()
        web.destroy()
        super.onDestroy()
    }

    private fun send(event: String) = web.evaluateJavascript("appEvent('$event')", null)

    /** What the page can call. These run on a WebView thread, not the main thread. */
    private inner class Bridge {
        @JavascriptInterface
        fun needsPrivacyButton() = needsPrivacyButton

        @JavascriptInterface
        fun showPrivacyOptions() = runOnUiThread { ads.showPrivacyOptions() }

        @JavascriptInterface
        fun showInterstitial(finishedLevel: Int) = runOnUiThread {
            ads.showInterstitial(finishedLevel) { send("continue") }
        }

        @JavascriptInterface
        fun showRewarded() = runOnUiThread {
            val shown = ads.showRewarded { earned -> send(if (earned) "reward" else "noReward") }
            if (!shown) send("noVideo")
        }
    }

    @Suppress("DEPRECATION") // The old inset getters are the only ones before Android 11.
    private fun View.padForSystemBars(insets: WindowInsets) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            setPadding(bars.left, bars.top, bars.right, bars.bottom)
        } else {
            setPadding(
                insets.systemWindowInsetLeft,
                insets.systemWindowInsetTop,
                insets.systemWindowInsetRight,
                insets.systemWindowInsetBottom,
            )
        }
    }
}
