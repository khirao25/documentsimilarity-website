package com.example

import com.example.monetization.AdMobPolicyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class AdMobPolicyTest {

    private fun resolveAppFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app", relativePath),
            File("..", relativePath)
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from working dir ${File(".").absolutePath}")
    }

    private fun parseStringResources(relativePath: String): Map<String, String> {
        val xmlFile = resolveAppFile(relativePath)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        val map = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as org.w3c.dom.Element
            map[element.getAttribute("name")] = element.textContent
        }
        return map
    }

    @Test
    fun `release config has live admob ids and debug config overrides with official test ids`() {
        val releaseStrings = parseStringResources("src/main/res/values/strings.xml")
        assertEquals("DocuSimilarity AI", releaseStrings["app_name"])
        assertEquals("ca-app-pub-6559715478019608~2628150725", releaseStrings["admob_app_id"])
        assertEquals("ca-app-pub-6559715478019608/6456907063", releaseStrings["admob_banner_unit_id"])
        assertEquals("ca-app-pub-6559715478019608/6477088362", releaseStrings["admob_interstitial_unit_id"])
        assertEquals("ca-app-pub-6559715478019608/3064456961", releaseStrings["admob_rewarded_unit_id"])
        assertEquals("ca-app-pub-6559715478019608/6812130288", releaseStrings["admob_native_unit_id"])
        assertEquals("Ad", releaseStrings["ad_label_badge"])

        val debugStrings = parseStringResources("src/debug/res/values/admob_ids.xml")
        assertEquals(AdMobPolicyConfig.GOOGLE_TEST_APP_ID, debugStrings["admob_app_id"])
        assertEquals(AdMobPolicyConfig.GOOGLE_TEST_BANNER_UNIT_ID, debugStrings["admob_banner_unit_id"])
        assertEquals(AdMobPolicyConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID, debugStrings["admob_interstitial_unit_id"])
        assertEquals(AdMobPolicyConfig.GOOGLE_TEST_REWARDED_UNIT_ID, debugStrings["admob_rewarded_unit_id"])
        assertEquals(AdMobPolicyConfig.GOOGLE_TEST_NATIVE_UNIT_ID, debugStrings["admob_native_unit_id"])

        assertTrue(AdMobPolicyConfig.GMA_SDK_ARTIFACT.endsWith(":1.7.0"))
        assertTrue(AdMobPolicyConfig.UMP_SDK_ARTIFACT.endsWith(":4.0.0"))
    }

    @Test
    fun `manifest declares internet permissions and admob application id metadata`() {
        val manifestFile = resolveAppFile("src/main/AndroidManifest.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile)

        val permissions = doc.getElementsByTagName("uses-permission")
        val permNames = (0 until permissions.length).map { i ->
            (permissions.item(i) as org.w3c.dom.Element).getAttribute("android:name")
        }.toSet()

        assertTrue(permNames.contains("android.permission.INTERNET"))
        assertTrue(permNames.contains("android.permission.ACCESS_NETWORK_STATE"))

        val metaDataNodes = doc.getElementsByTagName("meta-data")
        val metaMap = (0 until metaDataNodes.length).associate { i ->
            val el = metaDataNodes.item(i) as org.w3c.dom.Element
            el.getAttribute("android:name") to el.getAttribute("android:value")
        }
        assertEquals("@string/admob_app_id", metaMap["com.google.android.gms.ads.APPLICATION_ID"])
    }

    @Test
    fun `interstitial transition guard blocks pro users unconsented busy states and respects frequency cap`() {
        val appStart = 1_000_000L
        val afterGrace = appStart + AdMobPolicyConfig.STARTUP_INTERSTITIAL_GRACE_MS + 1_000L

        // Eligible at a clean natural transition
        assertTrue(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = afterGrace,
                appStartMs = appStart,
                lastShownMs = 0L,
                shownCountThisSession = 0
            )
        )

        // Blocked for Pro subscribers
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = true,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = afterGrace,
                appStartMs = appStart,
                lastShownMs = 0L,
                shownCountThisSession = 0
            )
        )

        // Blocked while uploading, editing, or AI processing
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = true,
                isAdReady = true,
                nowMs = afterGrace,
                appStartMs = appStart,
                lastShownMs = 0L,
                shownCountThisSession = 0
            )
        )

        // Blocked when consent not granted or SDK not ready
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = false,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = afterGrace,
                appStartMs = appStart,
                lastShownMs = 0L,
                shownCountThisSession = 0
            )
        )

        // Blocked during startup grace window
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = appStart + 5_000L,
                appStartMs = appStart,
                lastShownMs = 0L,
                shownCountThisSession = 0
            )
        )

        // Blocked within 120s cooldown window
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = afterGrace + 30_000L,
                appStartMs = appStart,
                lastShownMs = afterGrace,
                shownCountThisSession = 1
            )
        )

        // Blocked once session cap reached
        assertFalse(
            AdMobPolicyConfig.isInterstitialEligible(
                isProSubscriber = false,
                canRequestAds = true,
                isSdkInitialized = true,
                isUserBusyProcessingOrEditing = false,
                isAdReady = true,
                nowMs = afterGrace + 500_000L,
                appStartMs = appStart,
                lastShownMs = afterGrace,
                shownCountThisSession = AdMobPolicyConfig.MAX_INTERSTITIALS_PER_SESSION
            )
        )
    }

    @Test
    fun `rewarded session nonce is safe and unique for server side verification`() {
        val nonce1 = AdMobPolicyConfig.generateRewardSessionNonce()
        val nonce2 = AdMobPolicyConfig.generateRewardSessionNonce()

        assertTrue(nonce1.startsWith("rw_"))
        assertTrue(nonce1.matches(Regex("^[a-zA-Z0-9_-]{10,64}$")))
        assertTrue(nonce1 != nonce2)
    }
}
