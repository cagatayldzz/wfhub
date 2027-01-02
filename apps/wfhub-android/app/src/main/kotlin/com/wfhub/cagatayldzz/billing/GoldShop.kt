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
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams

/**
 * Sells the gold packs (consumable Play products) and keeps the ledger, which is in the backup since Play does not
 * restore consumed purchases. The connection to Play is the one of [RemoveAds], which passes every purchase to [handle].
 * iOS: `Core/GoldShop.swift`.
 */
internal object GoldShop {
  private const val CREDIT = "credit."
  private const val ICON = "icon."

  var ledger by mutableStateOf(GoldLedger())
    private set
  /** The prices as Play writes them, by product id; a pack Play does not sell has none. */
  var prices by mutableStateOf(emptyMap<String, String>())
    private set

  private var prefs: SharedPreferences? = null
  private var details = emptyMap<String, ProductDetails>()
  private val main = Handler(Looper.getMainLooper())

  fun start(context: Context) {
    if (prefs != null) return
    val stored = context.applicationContext.getSharedPreferences("wfhub_wallet", Context.MODE_PRIVATE)
    prefs = stored
    fun entries(prefix: String) =
      stored.all.filterKeys { it.startsWith(prefix) }.map { (key, value) -> key.removePrefix(prefix) to (value as? Int ?: 0) }.toMap()
    ledger = GoldLedger(entries(CREDIT), entries(ICON))
  }

  fun loadProducts() {
    if (details.size == GoldLedger.packs.size) return
    val products = GoldLedger.packs.map {
      QueryProductDetailsParams.Product.newBuilder().setProductId(it.productId).setProductType(BillingClient.ProductType.INAPP).build()
    }
    RemoveAds.client?.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(products).build()) { result, response ->
      main.post {
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return@post
        details = response.productDetailsList.associateBy { it.productId }
        prices = details.mapNotNull { (id, product) -> product.oneTimePurchaseOfferDetails?.formattedPrice?.let { id to it } }.toMap()
      }
    }
  }

  fun purchase(activity: Activity, productId: String) {
    val product = details[productId] ?: return
    val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
    product.oneTimePurchaseOfferDetails?.offerToken?.takeIf { it.isNotEmpty() }?.let { params.setOfferToken(it) }
    RemoveAds.launch(activity, params.build())
  }

  /** Credits a bought pack, saves, and only then consumes it, so the same pack can be bought again. */
  fun handle(purchase: Purchase, justBought: Boolean = false) {
    val pack = GoldLedger.packs.firstOrNull { it.productId in purchase.products } ?: return
    if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
      if (justBought && purchase.purchaseState == Purchase.PurchaseState.PENDING) RemoveAds.message = "purchasePending"
      return
    }
    val next = ledger.credit(pack.gold * purchase.quantity, purchase.purchaseToken)
    if (!save(next)) return
    val params = ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
    RemoveAds.client?.consumeAsync(params) { result, _ ->
      // It is handed over again at the next refresh; the ledger counts its token once.
      if (result.responseCode != BillingClient.BillingResponseCode.OK) Log.w("WFHubBilling", "Not consumed: ${result.debugMessage}")
    }
  }

  /** False when there is not enough gold. */
  fun unlock(icon: String): Boolean = ledger.unlock(icon)?.let(::save) ?: false

  private fun save(next: GoldLedger): Boolean {
    val editor = prefs?.edit() ?: return false
    next.credits.forEach { (token, gold) -> editor.putInt(CREDIT + token, gold) }
    next.icons.forEach { (icon, gold) -> editor.putInt(ICON + icon, gold) }
    if (!editor.commit()) return false
    ledger = next
    return true
  }
}
