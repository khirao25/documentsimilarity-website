package com.example.monetization

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.screens.findActivity
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesView
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

private fun resolveAvailableWidthDp(context: Context, maxConstraintDp: Int): Int {
    if (maxConstraintDp >= 300) return maxConstraintDp.coerceAtMost(728)
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
    val widthPixels = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        wm.currentWindowMetrics.bounds.width().toFloat()
    } else {
        val outMetrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getMetrics(outMetrics)
        outMetrics.widthPixels.toFloat()
    }
    return (widthPixels / density).toInt().coerceIn(320, 728)
}

@Composable
fun AdMobBannerBar(
    isSdkInitialized: Boolean,
    canRequestAds: Boolean,
    modifier: Modifier = Modifier
) {
    if (!canRequestAds || !isSdkInitialized) return

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val unitId = remember(context) { context.getString(R.string.admob_banner_unit_id) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("admob_banner_bar")
    ) {
        val widthDp = resolveAvailableWidthDp(context, maxWidth.value.toInt())
        val adSize = remember(context, widthDp) {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
        }
        val reservedHeightDp = remember(adSize) { adSize.height.coerceAtLeast(52).dp }

        var bannerState by remember(unitId, widthDp) { mutableStateOf<AdSlotUiState>(AdSlotUiState.Loading) }
        var loadedBanner by remember(unitId, widthDp) { mutableStateOf<BannerAd?>(null) }

        val adView = remember(context, unitId, widthDp) { AdView(context) }

        DisposableEffect(adView, unitId, adSize, activity) {
            bannerState = AdSlotUiState.Loading
            val request = BannerAdRequest.Builder(unitId, adSize).build()
            adView.loadAd(
                request,
                object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) {
                        ad.adEventCallback = object : BannerAdEventCallback {
                            override fun onAdImpression() = Unit
                            override fun onAdClicked() = Unit
                        }
                        adView.post {
                            if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                                adView.registerBannerAd(ad, activity)
                            }
                            loadedBanner = ad
                            bannerState = AdSlotUiState.Ready
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        adView.post {
                            loadedBanner = null
                            bannerState = AdSlotUiState.Error(adError.message)
                        }
                    }
                }
            )
            onDispose {
                loadedBanner?.destroy()
                loadedBanner = null
                adView.destroy()
            }
        }

        if (bannerState !is AdSlotUiState.Error) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(reservedHeightDp),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (bannerState is AdSlotUiState.Loading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ad_label_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.ad_loading_banner),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdMobNativeAdCard(
    adMobManager: AdMobManager,
    isProSubscriber: Boolean,
    isSdkInitialized: Boolean,
    canRequestAds: Boolean,
    placementKey: String,
    modifier: Modifier = Modifier
) {
    if (isProSubscriber || !canRequestAds || !isSdkInitialized) return

    var slotState by remember(placementKey) { mutableStateOf<AdSlotUiState>(AdSlotUiState.Loading) }
    var loadedNativeAd by remember(placementKey) { mutableStateOf<NativeAd?>(null) }

    LaunchedEffect(placementKey, isSdkInitialized, canRequestAds, isProSubscriber) {
        if (!isProSubscriber && canRequestAds && isSdkInitialized && loadedNativeAd == null) {
            slotState = AdSlotUiState.Loading
            adMobManager.loadNativeAd(
                onLoaded = { nativeAd ->
                    loadedNativeAd?.destroy()
                    loadedNativeAd = nativeAd
                    slotState = AdSlotUiState.Ready
                },
                onFailed = { message ->
                    loadedNativeAd = null
                    slotState = AdSlotUiState.Error(message)
                }
            )
        }
    }

    DisposableEffect(placementKey) {
        onDispose {
            loadedNativeAd?.destroy()
            loadedNativeAd = null
        }
    }

    when (slotState) {
        is AdSlotUiState.Error -> Unit
        AdSlotUiState.Idle -> Unit
        AdSlotUiState.Loading -> {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("admob_native_loading_$placementKey")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ad_label_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ad_loading_native),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        AdSlotUiState.Ready -> {
            val nativeAd = loadedNativeAd ?: return
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("admob_native_card_$placementKey")
            ) {
                NativeAdAndroidView(nativeAd = nativeAd)
            }
        }
    }
}

@Composable
private fun NativeAdAndroidView(nativeAd: NativeAd) {
    val context = LocalContext.current
    val adView = remember(context) {
        LayoutInflater.from(context).inflate(R.layout.admob_native_card, null, false) as NativeAdView
    }

    DisposableEffect(adView) {
        onDispose {
            adView.destroy()
        }
    }

    AndroidView(
        factory = { adView },
        modifier = Modifier.fillMaxWidth(),
        update = { view ->
            bindNativeAdViews(view, nativeAd)
        }
    )
}

private fun bindNativeAdViews(adView: NativeAdView, nativeAd: NativeAd) {
    val headlineView = adView.findViewById<TextView>(R.id.ad_headline)
    val bodyView = adView.findViewById<TextView>(R.id.ad_body)
    val advertiserView = adView.findViewById<TextView>(R.id.ad_advertiser)
    val iconView = adView.findViewById<ImageView>(R.id.ad_icon)
    val ctaView = adView.findViewById<Button>(R.id.ad_call_to_action)
    val mediaView = adView.findViewById<MediaView>(R.id.ad_media)
    val adChoicesView = adView.findViewById<AdChoicesView>(R.id.ad_choices_view)

    adView.headlineView = headlineView
    adView.bodyView = bodyView
    adView.advertiserView = advertiserView
    adView.iconView = iconView
    adView.callToActionView = ctaView
    adView.adChoicesView = adChoicesView

    headlineView.text = nativeAd.headline ?: "Sponsored Partner"

    val bodyText = nativeAd.body
    if (bodyText.isNullOrBlank()) {
        bodyView.visibility = View.GONE
    } else {
        bodyView.visibility = View.VISIBLE
        bodyView.text = bodyText
    }

    val advertiserText = nativeAd.advertiser
    advertiserView.text = if (advertiserText.isNullOrBlank()) "Sponsored" else advertiserText

    val iconDrawable = nativeAd.icon?.drawable
    if (iconDrawable != null) {
        iconView.setImageDrawable(iconDrawable)
        iconView.visibility = View.VISIBLE
    } else {
        iconView.visibility = View.GONE
    }

    val ctaText = nativeAd.callToAction
    if (ctaText.isNullOrBlank()) {
        ctaView.visibility = View.GONE
    } else {
        ctaView.visibility = View.VISIBLE
        ctaView.text = ctaText
    }

    val mediaContent = nativeAd.mediaContent
    if (mediaContent != null) {
        mediaView.visibility = View.VISIBLE
        mediaView.mediaContent = mediaContent
    } else {
        mediaView.visibility = View.GONE
    }

    adView.registerNativeAd(nativeAd, mediaView)
}
