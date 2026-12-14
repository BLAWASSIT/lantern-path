package com.lanternpath.game

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * The one-time "Remove ads" purchase. Create a one-time product with the id
 * [PRODUCT_REMOVE_ADS] in Play Console > Monetize > Products before testing.
 */
class Billing(context: Context, private val prefs: Prefs, private val onChange: () -> Unit) {

    private val main = Handler(Looper.getMainLooper())
    private var details: ProductDetails? = null

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                purchases.forEach { handle(it) }
            } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
                Log.w(TAG, "Purchase result: ${result.debugMessage}")
            }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** Localized price, such as "$2.99", once Play has answered. */
    val price: String? get() = details?.oneTimePurchaseOfferDetails?.formattedPrice

    fun connect() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "Billing setup: ${result.debugMessage}")
                    return
                }
                restore()
                loadDetails()
            }
            override fun onBillingServiceDisconnected() {}
        })
    }

    private fun loadDetails() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(PRODUCT_REMOVE_ADS)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            )
        ).build()
        client.queryProductDetailsAsync(params) { result, productResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val found = productResult.productDetailsList.firstOrNull()
                main.post { details = found; onChange() }
            }
        }
    }

    /** Re-applies a purchase made earlier, on this or another device. */
    private fun restore() {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases.forEach { handle(it) }
        }
    }

    private fun handle(purchase: Purchase) {
        if (PRODUCT_REMOVE_ADS !in purchase.products) return
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        main.post { prefs.adsRemoved = true; onChange() }
        if (!purchase.isAcknowledged) {
            val ack = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            client.acknowledgePurchase(ack) { r ->
                if (r.responseCode != BillingClient.BillingResponseCode.OK) Log.w(TAG, "Ack: ${r.debugMessage}")
            }
        }
    }

    /** Opens Google Play's purchase sheet. Returns false if the product isn't loaded yet. */
    fun buyRemoveAds(activity: Activity): Boolean {
        val d = details ?: return false
        val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build())
        ).build()
        return client.launchBillingFlow(activity, flow).responseCode == BillingClient.BillingResponseCode.OK
    }

    fun close() = client.endConnection()

    companion object {
        const val PRODUCT_REMOVE_ADS = "remove_ads"
        private const val TAG = "LanternBilling"
    }
}
