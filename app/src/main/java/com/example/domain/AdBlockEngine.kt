package com.example.domain

import com.example.data.db.FilterRuleEntity
import java.util.concurrent.ConcurrentHashMap

sealed class FilterDecision {
    data class Blocked(
        val domain: String,
        val category: AdCategory,
        val reason: String
    ) : FilterDecision()

    data class Allowed(
        val domain: String,
        val reason: String
    ) : FilterDecision()
}

data class FilterConfig(
    val blockAppAds: Boolean = true,
    val blockWebAds: Boolean = true,
    val blockTrackers: Boolean = true
)

class AdBlockEngine {

    private val customAllowlist = ConcurrentHashMap.newKeySet<String>()
    private val customBlocklist = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var config = FilterConfig()

    fun updateRules(rules: List<FilterRuleEntity>) {
        val allow = HashSet<String>()
        val block = HashSet<String>()
        for (rule in rules) {
            val normalized = normalizeDomain(rule.domain)
            if (normalized.isNotEmpty()) {
                if (rule.isAllowlist) allow.add(normalized) else block.add(normalized)
            }
        }
        customAllowlist.clear()
        customAllowlist.addAll(allow)
        customBlocklist.clear()
        customBlocklist.addAll(block)
    }

    fun updateConfig(newConfig: FilterConfig) {
        config = newConfig
    }

    fun evaluateDomain(rawDomain: String): FilterDecision {
        val domain = normalizeDomain(rawDomain)
        if (domain.isEmpty()) {
            return FilterDecision.Allowed(rawDomain, "Noto‘g‘ri domen")
        }

        // 1. User Allowlist takes highest priority
        if (matchesDomainSet(domain, customAllowlist)) {
            return FilterDecision.Allowed(domain, "Oq ro‘yxatda (foydalanuvchi ruxsati)")
        }

        // 2. User Custom Blocklist
        if (matchesDomainSet(domain, customBlocklist)) {
            return FilterDecision.Blocked(
                domain = domain,
                category = AdCategory.CUSTOM,
                reason = "Maxsus qora ro‘yxat qoidasi"
            )
        }

        // 3. Built-in App Ads SDKs
        val currentConfig = config
        if (currentConfig.blockAppAds && matchesDomainSet(domain, AdDomainCatalog.appAdDomains)) {
            return FilterDecision.Blocked(
                domain = domain,
                category = AdCategory.APP_AD,
                reason = "Ilova reklama tarmog‘i"
            )
        }

        // 4. Built-in Web / Pop-up / Banner Ads
        if (currentConfig.blockWebAds && matchesDomainSet(domain, AdDomainCatalog.webAdDomains)) {
            return FilterDecision.Blocked(
                domain = domain,
                category = AdCategory.WEB_AD,
                reason = "Sayt/Pop-up reklama serveri"
            )
        }

        // 5. Built-in Trackers & Telemetry
        if (currentConfig.blockTrackers && matchesDomainSet(domain, AdDomainCatalog.trackerDomains)) {
            return FilterDecision.Blocked(
                domain = domain,
                category = AdCategory.TRACKER,
                reason = "Kuzatuvchi (treker) domeni"
            )
        }

        // 6. Built-in Safe Allowlist (exact match prevents heuristic false positives on core services)
        if (AdDomainCatalog.safeAllowDomains.contains(domain)) {
            return FilterDecision.Allowed(domain, "Xavfsiz tizim/asosiy domen")
        }

        // 7. Heuristic Prefix / Substring checks when Web or App ad blocking is active
        if (currentConfig.blockWebAds || currentConfig.blockAppAds) {
            for (prefix in AdDomainCatalog.heuristicPrefixes) {
                if (domain.startsWith(prefix) || domain.contains(".$prefix")) {
                    val cat = if (prefix.startsWith("track") || prefix.startsWith("telemet") || prefix.startsWith("metric")) {
                        if (!currentConfig.blockTrackers) continue
                        AdCategory.TRACKER
                    } else if (currentConfig.blockWebAds) {
                        AdCategory.WEB_AD
                    } else {
                        AdCategory.APP_AD
                    }
                    return FilterDecision.Blocked(
                        domain = domain,
                        category = cat,
                        reason = "Avtomatik reklama namunasi ($prefix*)"
                    )
                }
            }

            for (needle in AdDomainCatalog.heuristicSubstrings) {
                if (domain.contains(needle)) {
                    return FilterDecision.Blocked(
                        domain = domain,
                        category = if (currentConfig.blockAppAds) AdCategory.APP_AD else AdCategory.WEB_AD,
                        reason = "Reklama signaturasi ($needle)"
                    )
                }
            }
        }

        return FilterDecision.Allowed(domain, "Toza domen • Ruxsat berildi")
    }

    private fun matchesDomainSet(domain: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var candidate = domain
        while (true) {
            if (set.contains(candidate)) return true
            val dotIndex = candidate.indexOf('.')
            if (dotIndex < 0 || dotIndex + 1 >= candidate.length) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    companion object {
        fun normalizeDomain(input: String): String {
            var cleaned = input.trim().lowercase()
            cleaned = cleaned.removePrefix("https://").removePrefix("http://")
            val slash = cleaned.indexOf('/')
            if (slash >= 0) cleaned = cleaned.substring(0, slash)
            val colon = cleaned.indexOf(':')
            if (colon >= 0) cleaned = cleaned.substring(0, colon)
            return cleaned.trimEnd('.')
        }
    }
}
