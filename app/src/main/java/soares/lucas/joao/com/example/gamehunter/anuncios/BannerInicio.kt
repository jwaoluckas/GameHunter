package soares.lucas.joao.com.example.gamehunter.anuncios

import android.view.View
import android.widget.FrameLayout
import androidx.core.view.doOnLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import soares.lucas.joao.com.example.gamehunter.BuildConfig

// A variante debug usa uma unidade de teste; release usa o banner do GameHunter.
internal class BannerInicio(private val container: FrameLayout) {
    private var anuncio: AdView? = null
    private var destruido = false
    private var pausado = false

    suspend fun carregar() {
        val aplicativo = container.context.applicationContext
        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine<Unit> { continuacao ->
                MobileAds.initialize(aplicativo) {
                    if (continuacao.isActive) continuacao.resume(Unit)
                }
            }
        }
        if (destruido) return
        container.visibility = View.VISIBLE
        container.doOnLayout {
            if (destruido || anuncio != null) return@doOnLayout
            val larguraDp = (container.width / container.resources.displayMetrics.density).toInt()
            if (larguraDp <= 0) {
                container.visibility = View.GONE
                return@doOnLayout
            }
            val banner = AdView(container.context)
            anuncio = banner
            banner.adUnitId = BuildConfig.ADMOB_BANNER_ID
            banner.setAdSize(AdSize.getInlineAdaptiveBannerAdSize(larguraDp, 60))
            banner.adListener = object : AdListener() {
                override fun onAdFailedToLoad(erro: LoadAdError) {
                    if (!destruido) container.visibility = View.GONE
                }

                override fun onAdLoaded() {
                    if (!destruido) container.visibility = View.VISIBLE
                }
            }
            container.addView(banner, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
            banner.loadAd(AdRequest.Builder().build())
            if (pausado) banner.pause()
        }
    }

    fun pausar() {
        pausado = true
        anuncio?.pause()
    }

    fun retomar() {
        pausado = false
        anuncio?.resume()
    }

    fun destruir() {
        destruido = true
        container.removeAllViews()
        container.visibility = View.GONE
        anuncio?.destroy()
        anuncio = null
    }
}
