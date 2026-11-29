package com.nightguard.detox

import android.content.Intent
import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.guard.ScreenGuardMethodCallHandler
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import com.nightguard.detox.platform.bridge.DetoxMethodCallHandler
import com.nightguard.detox.platform.permission.BankingAppDetector
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : FlutterActivity() {

    companion object {
        private const val METHOD_CHANNEL = "com.nightguard.detox/detox_methods"
        private const val EVENT_CHANNEL = "com.nightguard.detox/detox_events"
    }

    private var screenGuardHandler: ScreenGuardMethodCallHandler? = null

    override fun onResume() {
        super.onResume()
        DetoxAccessibilityService.endSettingPermissionRequest()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (screenGuardHandler?.handleActivityResult(requestCode, resultCode, data) == true) {
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        val blockedDb = BlockedDomainsDatabase.getInstance(applicationContext)
        ContentMatchingEngine.blockedDomainRepository = blockedDb
        val prefs = DetoxPreferences(applicationContext)
        BankingAppDetector.seedFromSettings(prefs)
        CoroutineScope(Dispatchers.IO).launch {
            blockedDb.ensureInitialized()
            runCatching { BankingAppDetector.refreshAndPersist(applicationContext, prefs) }
        }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL)
            .setMethodCallHandler(DetoxMethodCallHandler(this))

        val guardHandler = ScreenGuardMethodCallHandler(this)
        screenGuardHandler = guardHandler
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, ScreenGuardMethodCallHandler.CHANNEL_NAME)
            .setMethodCallHandler(guardHandler)

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL)
            .setStreamHandler(DetoxEventStreamHandler)
    }
}
