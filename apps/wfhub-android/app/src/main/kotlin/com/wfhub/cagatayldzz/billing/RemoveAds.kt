package com.wfhub.cagatayldzz.billing

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.wfhub.cagatayldzz.ads.Ads

private const val TAG = "WFHubBilling"

/** The one-time "Remove ads" purchase (Google Play Billing). `Ads` follows `owned`. iOS: `Core/RemoveAds.swift`. */
object RemoveAds {
  const val PRODUCT_ID = "com.wfhub.cagatayldzz.removeads"

  /** Kept on the device so that no ad starts before Play has answered. Not in the backup: Play says who owns it. */
  var owned by mutableStateOf(false)
    private set
  /** The price as Play writes it; null while there is no such product to sell, and the settings show no row then. */
  var price by mutableStateOf<String?>(null)
    private set
  /** The translation key of the message to show after a purchase or a restore. */
  var message by mutableStateOf<String?>(null)

  /** The app's one connection to Play, which [GoldShop] sells through as well. */
  internal var client: BillingClient? = null
    private set
  private var prefs: SharedPreferences? = null
  private var details: ProductDetails? = null
  private var answered = false
  private val waiting = mutableListOf<() -> Unit>()
  private val main = Handler(Looper.getMainLooper())

  private val listener = PurchasesUpdatedListener { result, purchases ->
    main.post {
      when (result.responseCode) {
        BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach {
          grant(it)
          GoldShop.handle(it, justBought = true)
        }
        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
        BillingClient.BillingResponseCode.USER_CANCELED -> {}
        else -> message = "purchaseFailed"
      }
    }
  }

  /** [onKnown] runs once it is known whether ads are wanted: after Play's first answer, or a few seconds without one. */
  fun start(context: Context, onKnown: () -> Unit) {
    GoldShop.start(context)
    if (prefs == null) {
      prefs = context.applicationContext.getSharedPreferences("wfhub_billing", Context.MODE_PRIVATE)
      owned = prefs?.getBoolean("adsRemoved", false) == true
    }
    if (answered || owned) onKnown() else {
      waiting += onKnown
      main.postDelayed(::known, 5_000)
    }
    if (client != null) return
    val billing = BillingClient.newBuilder(context.applicationContext)
      .setListener(listener)
      .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
      .enableAutoServiceReconnection()
      .build()
    client = billing
    billing.startConnection(object : BillingClientStateListener {
      override fun onBillingSetupFinished(result: BillingResult) {
        main.post {
          if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            loadProduct()
            GoldShop.loadProducts()
            refresh()
          } else {
            Log.w(TAG, "Billing is not available: ${result.debugMessage}")
            known()
          }
        }
      }

      override fun onBillingServiceDisconnected() {}
    })
  }

  private fun known() {
    answered = true
    val callbacks = waiting.toList()
    waiting.clear()
    callbacks.forEach { it() }
  }

  fun loadProduct() {
    if (details != null) return
    val product = QueryProductDetailsParams.Product.newBuilder()
      .setProductId(PRODUCT_ID)
      .setProductType(BillingClient.ProductType.INAPP)
      .build()
    client?.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { result, response ->
      main.post {
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return@post
        details = response.productDetailsList.firstOrNull { it.productId == PRODUCT_ID }
        price = details?.oneTimePurchaseOfferDetails?.formattedPrice
      }
    }
  }

  /** Asks Play what is owned: at the start, when the app comes back (a pending payment may have gone through) and for a restore. */
  fun refresh(onDone: ((Boolean) -> Unit)? = null) {
    val billing = client ?: return
    val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
    billing.queryPurchasesAsync(params) { result, purchases ->
      main.post {
        val ok = result.responseCode == BillingClient.BillingResponseCode.OK
        // Only an answer changes what is owned: offline, the last one stands. A refunded purchase is no longer in it.
        if (ok) {
          // Gold that was paid for but not credited or consumed yet.
          purchases.forEach { GoldShop.handle(it) }
          val bought = purchases.filter(::isBought)
          bought.forEach(::grant)
          if (bought.isEmpty()) setOwnership(false)
        }
        known()
        onDone?.invoke(ok)
      }
    }
  }

  fun restore() {
    refresh { ok ->
      if (!ok) message = "purchaseFailed" else if (!owned) message = "restoreNothing"
    }
  }

  fun purchase(activity: Activity) {
    val product = details ?: return
    val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
    product.oneTimePurchaseOfferDetails?.offerToken?.takeIf { it.isNotEmpty() }?.let { params.setOfferToken(it) }
    launch(activity, params.build())
  }

  internal fun launch(activity: Activity, product: BillingFlowParams.ProductDetailsParams) {
    val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(product)).build()
    val result = client?.launchBillingFlow(activity, flow) ?: return
    if (result.responseCode != BillingClient.BillingResponseCode.OK) listener.onPurchasesUpdated(result, null)
  }

  private fun isBought(purchase: Purchase) =
    PRODUCT_ID in purchase.products && purchase.purchaseState == Purchase.PurchaseState.PURCHASED

  private fun grant(purchase: Purchase) {
    if (!isBought(purchase)) return
    setOwnership(true)
    // Play refunds a purchase that is not acknowledged within three days.
    if (!purchase.isAcknowledged) {
      val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
      client?.acknowledgePurchase(params) { result ->
        if (result.responseCode != BillingClient.BillingResponseCode.OK) Log.w(TAG, "Not acknowledged: ${result.debugMessage}")
      }
    }
  }

  private fun setOwnership(value: Boolean) {
    prefs?.edit()?.putBoolean("adsRemoved", value)?.apply()
    if (owned == value) return
    owned = value
    if (value) Ads.remove()
  }
}
