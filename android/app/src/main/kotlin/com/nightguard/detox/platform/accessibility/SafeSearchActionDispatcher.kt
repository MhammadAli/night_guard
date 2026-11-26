package com.nightguard.detox.platform.accessibility

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Browser
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo

/**
 * SafeSearch Address-Bar In-Tab Injection & Intent Fallback Dispatcher.
 */
object SafeSearchActionDispatcher {

    private const val TAG = "SafeSearchDispatcher"

    const val CHROME_PACKAGE = "com.android.chrome"
    const val ACTION_SET_TEXT_ID = 2097152 // 0x200000

    fun isChromeTabInjectionSupported(
        packageName: String,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        return packageName == CHROME_PACKAGE && sdkInt >= Build.VERSION_CODES.R
    }

    fun loadSafeSearchUrlInCurrentTab(
        addressBarNode: AccessibilityNodeInfo?,
        newSafeSearchUrl: String,
        packageName: String,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        if (addressBarNode == null || !isChromeTabInjectionSupported(packageName, sdkInt)) {
            return false
        }

        return try {
            val supportedActions = addressBarNode.actionList ?: return false
            val supportsSetText = supportedActions.any { it.id == ACTION_SET_TEXT_ID }
            val supportsImeEnter = supportedActions.any {
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
            }
            if (!supportsSetText || !supportsImeEnter) return false

            addressBarNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)

            val arguments = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    newSafeSearchUrl
                )
            }
            val setTextSuccess = addressBarNode.performAction(ACTION_SET_TEXT_ID, arguments)
            val imeEnterSuccess = addressBarNode.performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
            )
            setTextSuccess && imeEnterSuccess
        } catch (e: SecurityException) {
            Log.d(TAG, "SecurityException during in-tab injection: ${e.message}")
            false
        } catch (e: Exception) {
            Log.d(TAG, "Exception during in-tab injection: ${e.message}")
            false
        }
    }

    fun createSafeSearchBrowserIntent(
        safeSearchUrl: String,
        browserPackage: String
    ): Intent {
        val targetUrl = ensureHttpsScheme(safeSearchUrl)
        return Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            setPackage(browserPackage)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(Browser.EXTRA_APPLICATION_ID, browserPackage)
            putExtra("create_new_tab", false)
            putExtra("com.google.android.apps.chrome.EXTRA_OPEN_NEW_INCOGNITO_TAB", false)
        }
    }

    fun loadSafeUrlFromNormalUrl(
        context: Context,
        safeSearchUrl: String,
        browserPackage: String,
        onFailure: () -> Unit = {}
    ): Boolean {
        return try {
            context.startActivity(createSafeSearchBrowserIntent(safeSearchUrl, browserPackage))
            true
        } catch (e: Exception) {
            Log.d(TAG, "Primary intent launch failed, trying fallback: ${e.message}")
            try {
                val fallbackIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(ensureHttpsScheme(safeSearchUrl))
                ).apply {
                    setPackage(browserPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(Browser.EXTRA_APPLICATION_ID, browserPackage)
                    putExtra("create_new_tab", false)
                }
                context.startActivity(fallbackIntent)
                true
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback intent launch failed: ${e2.message}", e2)
                onFailure()
                false
            }
        }
    }

    private fun ensureHttpsScheme(url: String): String {
        return if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "https://$url"
        }
    }
}
