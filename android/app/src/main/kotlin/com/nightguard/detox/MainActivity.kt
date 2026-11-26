package com.nightguard.detox

import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import com.nightguard.detox.platform.bridge.DetoxMethodCallHandler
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

    override fun onResume() {
        super.onResume()
        DetoxAccessibilityService.isDoingSettingPermissionRequest = false
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        val blockedDb = BlockedDomainsDatabase.getInstance(applicationContext)
        ContentMatchingEngine.blockedDomainRepository = blockedDb
        CoroutineScope(Dispatchers.IO).launch {
            blockedDb.ensureInitialized()
        }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL)
            .setMethodCallHandler(DetoxMethodCallHandler(this))

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL)
            .setStreamHandler(DetoxEventStreamHandler)
    }
}
