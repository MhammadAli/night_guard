package com.nightguard.detox.platform.permission

import android.content.Context
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Locale

/**
 * Identifies banking, fintech, and e-wallet applications (including regional Egyptian apps
 * such as InstaPay Egypt) both by known package identifiers/patterns and by scanning installed
 * launchable app labels on the device so Night Guard avoids inspecting or capturing them.
 */
object BankingAppDetector {

    private val EXACT_BANKING_PACKAGES = setOf(
        "com.egyptianbanks.instapay",
        "com.cibeg.mobile",
        "com.nbe.mobile",
        "com.banquemisr.bmonline",
        "com.fawry.myfawry",
        "com.telda.app",
        "com.klivvr.app",
        "com.valu.app",
        "com.thndr.app",
        "com.google.android.apps.walletnfcrel"
    )

    private val PACKAGE_KEYWORDS = listOf(
        "instapay",
        "egyptianbanks",
        "bank",
        "wallet",
        "gpay",
        "googlepay",
        "samsung.android.spay",
        "paypal",
        "revolut",
        "wise",
        "venmo",
        "cashapp",
        "payoneer",
        "skrill",
        "monzo",
        "paymob",
        "meeza",
        "fawry",
        "myfawry",
        "telda",
        "klivvr",
        "valu",
        "thndr",
        "cibeg",
        "cibmobile",
        "ahlymobile",
        "ahlynet",
        "banquemisr",
        "bmonline",
        "bebasata",
        "alexbank",
        "banqueducaire",
        "fabmisr",
        "hsbc",
        "mashreq",
        "albaraka",
        "creditagricole",
        "emiratesnbd",
        "arabbank",
        "khazna",
        "moneyfellows",
        "vodafonecash",
        "orangecash",
        "etisalatcash",
        "eandmoney",
        "wepay",
        "authenticator",
        "authy",
        "fido",
        "softtoken",
        "hardtoken",
        "binance",
        "coinbase",
        "metamask",
        "trustwallet"
    )

    private val LABEL_SUBSTRINGS = listOf(
        "instapay",
        "إنستاباي",
        "انستاباي",
        "bank",
        "banking",
        "بنك",
        "مصرف",
        "wallet",
        "محفظة",
        "fawry",
        "فوري",
        "telda",
        "تيلدا",
        "klivvr",
        "valu",
        "فاليو",
        "thndr",
        "ثاندر",
        "meeza",
        "ميزة",
        "paypal",
        "revolut",
        "payoneer",
        "vodafone cash",
        "فودافون كاش",
        "orange cash",
        "أورانج كاش",
        "etisalat cash",
        "اتصالات كاش",
        "e& money",
        "we pay",
        "banque",
        "bebasata",
        "بساطة",
        "ahly mobile",
        "ahly net",
        "الأهلي",
        "الاهلي",
        "khazna",
        "خزنة",
        "moneyfellows",
        "soft token",
        "hard token",
        "authenticator",
        "credit agricole",
        "كريدي أجريكول",
        "hsbc",
        "fabmisr",
        "adib",
        "mashreq",
        "المشرق",
        "google pay",
        "samsung pay",
        "bm online"
    )

    private val LABEL_WORD_REGEX = Regex(
        """(?<![\p{L}\p{N}_])(cib|nbe|qnb|aaib|egb|hdb|scb|saib|atm|gpay|adib|hsbc)(?![\p{L}\p{N}_])""",
        RegexOption.IGNORE_CASE
    )

    @Volatile
    private var runtimeDetectedPackages: Set<String> = emptySet()

    fun isBankingApp(packageName: String?, appLabel: String? = null): Boolean {
        val pkg = normalizePackage(packageName) ?: return false
        if (pkg in EXACT_BANKING_PACKAGES || PACKAGE_KEYWORDS.any { pkg.contains(it) }) {
            return true
        }
        val label = appLabel?.trim()?.lowercase(Locale.ROOT)
        if (!label.isNullOrEmpty()) {
            if (LABEL_SUBSTRINGS.any { label.contains(it) }) {
                return true
            }
            if (LABEL_WORD_REGEX.containsMatchIn(label)) {
                return true
            }
        }
        return false
    }

    fun seedFromSettings(settings: DetoxSettingsRepository?) {
        val persisted = settings?.autoDetectedBankingApps
            ?.mapNotNull(::normalizePackage)
            ?.toSet()
            ?: return
        if (persisted.isNotEmpty()) {
            runtimeDetectedPackages = runtimeDetectedPackages + persisted
        }
    }

    fun updateRuntimeCache(packages: Set<String>) {
        runtimeDetectedPackages = packages.mapNotNull(::normalizePackage).toSet()
    }

    fun clearRuntimeCache() {
        runtimeDetectedPackages = emptySet()
    }

    fun isProtectedBankingPackage(
        packageName: String?,
        settings: DetoxSettingsRepository? = null
    ): Boolean {
        val pkg = normalizePackage(packageName) ?: return false
        if (pkg in runtimeDetectedPackages) return true
        if (settings?.autoDetectedBankingApps?.any { it.trim().lowercase(Locale.ROOT) == pkg } == true) {
            return true
        }
        return isBankingApp(pkg)
    }

    fun scanInstalledBankingApps(context: Context): Set<String> {
        return runCatching {
            InstalledAppsHelper.getLaunchableApps(context)
                .mapNotNull { entry ->
                    val pkg = normalizePackage(entry["packageName"]) ?: return@mapNotNull null
                    val label = entry["appName"]
                    if (isBankingApp(pkg, label)) pkg else null
                }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun refreshAndPersist(context: Context, settings: DetoxSettingsRepository): Set<String> {
        val scanned = scanInstalledBankingApps(context)
        val merged = (settings.autoDetectedBankingApps.mapNotNull(::normalizePackage) + scanned).toSet()
        settings.autoDetectedBankingApps = merged
        runtimeDetectedPackages = merged
        return merged
    }

    private fun normalizePackage(packageName: String?): String? {
        return packageName?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
    }
}
