package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

@Composable
fun SponsoredBannerAd(
    modifier: Modifier = Modifier,
    topSpacing: Dp = 0.dp,
    testTag: String = "sponsored_banner_ad"
) {
    if (LocalInspectionMode.current) return

    val unitId = BuildConfig.ADMOB_BANNER_UNIT_ID
    if (unitId.isBlank()) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sponsoredLabel = stringResource(R.string.label_sponsored)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
            .semantics { contentDescription = sponsoredLabel }
    ) {
        val availableWidthDp = (maxWidth.value - 24f).toInt().coerceAtLeast(0)
        val adSize = remember(context, availableWidthDp) {
            if (availableWidthDp > 0) {
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, availableWidthDp)
            } else {
                AdSize.BANNER
            }
        }

        var isLoaded by remember(unitId, adSize) { mutableStateOf(false) }
        var hasFailed by remember(unitId, adSize) { mutableStateOf(false) }

        if (hasFailed) return@BoxWithConstraints

        val adView = remember(context, unitId, adSize) {
            AdView(context).apply {
                setAdSize(adSize)
                adUnitId = unitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        isLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoaded = false
                        hasFailed = true
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLoaded && topSpacing > 0.dp) Modifier.padding(top = topSpacing) else Modifier),
            shape = if (isLoaded) RoundedCornerShape(12.dp) else RoundedCornerShape(0.dp),
            color = if (isLoaded) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0f)
            },
            border = if (isLoaded) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
        ) {
            Column(
                modifier = if (isLoaded) {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                } else {
                    Modifier.fillMaxWidth()
                },
                verticalArrangement = if (isLoaded) Arrangement.spacedBy(8.dp) else Arrangement.Top
            ) {
                if (isLoaded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = sponsoredLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                // Keep a single AndroidView mounted so AdView is never reparented on load completion
                AndroidView(
                    factory = { adView },
                    modifier = if (isLoaded) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .alpha(0f)
                    }
                )
            }
        }
    }
}
