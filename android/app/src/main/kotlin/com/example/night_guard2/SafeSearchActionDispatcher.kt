package com.example.night_guard2

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Browser
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Pure Kotlin SafeSearch Address-Bar In-Tab Injection & Intent Fallback Dispatcher.
 *
 * Responsibilities:
 * 1. Performs direct in-tab address-bar injection for Chrome on Android 11+ (API 30+) using
 *    Accessibility actions ACTION_SET_TEXT (id: 2097152) and ACTION_IME_ENTER.
 * 2. Provides explicit Intent redirection fallback (loadSafeUrlFromNormalUrl) for all other
 *    browsers (Firefox, Opera, Brave, Edge, etc.) or Android versions < 30.
 * 3. Enforces tab reuse flags (EXTRA_APPLICATION_ID, create_new_tab=false, FLAG_ACTIVITY_CLEAR_TOP)
 *    to prevent duplicate browser tab accumulation.
 */
object SafeSearchActionDispatcher {

    private const val TAG = "SafeSearchDispatcher"

    const val CHROME_PACKAGE = "com.android.chrome"
    const val ACTION_SET_TEXT_ID = 2097152 // 0x200000

    /**
     * Checks if in-tab address-bar injection is supported for the given package and Android SDK version.
     * Supported specifically for Google Chrome on Android 11+ (API 30+).
     */
    fun isChromeTabInjectionSupported(packageName: String, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        return packageName == CHROME_PACKAGE && sdkInt >= Build.VERSION_CODES.R
    }

    /**
     * Injects SafeSearch URL directly into Google Chrome's address bar on Android 11+ (API 30+).
     * Avoids triggering app chooser or opening external activities.
     *
     * Execution flow:
     * 1. Validates that package is Chrome and SDK is API 30+.
     * 2. Inspects node actionList for ACTION_SET_TEXT (id 2097152) and ACTION_IME_ENTER.
     * 3. Focuses address bar (ACTION_FOCUS = 1).
     * 4. Injects URL via ACTION_SET_TEXT with ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE.
     * 5. Dispatches ACTION_IME_ENTER to commit the query in the current tab.
     */
    fun loadSafeSearchUrlInCurrentTab(
        addressBarNode: AccessibilityNodeInfo?,
        newSafeSearchUrl: String,
        packageName: String,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): Boolean {
        if (addressBarNode == null) return false
        if (!isChromeTabInjectionSupported(packageName, sdkInt)) {
            return false
        }

        return try {
            val supportedActions = addressBarNode.actionList ?: return false

            val supportsSetText = supportedActions.any { it.id == ACTION_SET_TEXT_ID }
            val supportsImeEnter = supportedActions.any {
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
            }

            if (supportsSetText && supportsImeEnter) {
                // Step 1: Focus the address bar
                addressBarNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)

                // Step 2: Set text to SafeSearch URL
                val arguments = Bundle()
                arguments.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    newSafeSearchUrl
                )
                val setTextSuccess = addressBarNode.performAction(ACTION_SET_TEXT_ID, arguments)

                // Step 3: Trigger Enter action
                val imeEnterSuccess = addressBarNode.performAction(
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
                )

                setTextSuccess && imeEnterSuccess
            } else {
                false
            }
        } catch (e: SecurityException) {
            Log.d(TAG, "SecurityException during in-tab injection: ${e.message}")
            false
        } catch (e: Exception) {
            Log.d(TAG, "Exception during in-tab injection: ${e.message}")
            false
        }
    }

    /**
     * Builds the explicit Intent configured to reuse the active browser tab without stacking.
     */
    fun createSafeSearchBrowserIntent(
        safeSearchUrl: String,
        browserPackage: String
    ): Intent {
        val targetUrl = if (safeSearchUrl.startsWith("http://") || safeSearchUrl.startsWith("https://")) {
            safeSearchUrl
        } else {
            "https://$safeSearchUrl"
        }

        return Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            setPackage(browserPackage)
            addCategory(Intent.CATEGORY_BROWSABLE)
            // FLAG_ACTIVITY_NEW_TASK (0x10000000) or FLAG_ACTIVITY_CLEAR_TOP (0x04000000) = 335544320
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

            putExtra(Browser.EXTRA_APPLICATION_ID, browserPackage)
            putExtra("create_new_tab", false)
            putExtra("com.google.android.apps.chrome.EXTRA_OPEN_NEW_INCOGNITO_TAB", false)
        }
    }

    /**
     * Fallback intent launcher when accessibility address bar injection is not possible
     * (e.g. non-Chrome browsers or Android < 30).
     * Fires an explicit ACTION_VIEW intent targeted directly to the browser package.
     */
    fun loadSafeUrlFromNormalUrl(
        context: Context,
        safeSearchUrl: String,
        browserPackage: String,
        onFailure: () -> Unit = {}
    ): Boolean {
        return try {
            val intent = createSafeSearchBrowserIntent(safeSearchUrl, browserPackage)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.d(TAG, "Primary intent launch failed, trying fallback: ${e.message}")
            try {
                val targetUrl = if (safeSearchUrl.startsWith("http://") || safeSearchUrl.startsWith("https://")) {
                    safeSearchUrl
                } else {
                    "https://$safeSearchUrl"
                }
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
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
}

/**
 * Compatibility wrapper matching BlockerX CommonUtils signature
 */
object CommonUtils {
    fun loadSafeUrlFromNormalUrl(
        context: Context,
        safeSearchUrl: String,
        browserPackage: String,
        onFailure: () -> Unit = {}
    ): Boolean {
        return SafeSearchActionDispatcher.loadSafeUrlFromNormalUrl(context, safeSearchUrl, browserPackage, onFailure)
    }
}
