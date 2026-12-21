package com.yourstudio.neonricochet.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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
import com.yourstudio.neonricochet.model.GameSkin
import com.yourstudio.neonricochet.model.SkinPricing

/**
 * Manages real Google Play Billing one-time in-app purchases for the 8 paid skins:
 *   skin_glass, skin_water_balloon, skin_hot_lava, skin_diamond,
 *   skin_charcoal, skin_plant_leaf, skin_fire, skin_church_bell.
 *
 * Regional pricing is configured in Google Play Console as ₹49 (India) and $1.50 (International),
 * and live store prices automatically override fallback labels when Play Store products resolve.
 */
class SkinBillingManager(
    context: Context,
    private val onPurchasesOwned: (List<GameSkin>) -> Unit,
    private val onPricesLoaded: (Map<GameSkin, String>) -> Unit,
    private val onMessage: (String) -> Unit,
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val countryCode = SkinPricing.detectCountryCode(appContext)
    private val productDetailsMap = mutableMapOf<GameSkin, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndOwnedPurchases()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryCatalogAndOwnedPurchases()
                } else {
                    Log.w(TAG, "Billing setup unavailable: ${billingResult.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                // Automatic service reconnection is enabled via enableAutoServiceReconnection().
            }
        })
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            onMessage("Connecting to Google Play to restore purchases…")
            return
        }
        queryOwnedPurchases(notifyIfEmpty = true)
    }

    fun launchPurchase(activity: Activity, skin: GameSkin) {
        if (skin.isFree) return
        val productId = skin.playProductId ?: return

        if (!billingClient.isReady) {
            startConnection()
            onMessage("Connecting to Google Play Billing. Please try again in a moment.")
            return
        }

        val details = productDetailsMap[skin]
        if (details == null) {
            // Re-query once in case catalog hasn't finished loading yet
            queryProductDetails {
                val refreshed = productDetailsMap[skin]
                if (refreshed != null) {
                    launchBillingFlowInternal(activity, refreshed)
                } else {
                    val expectedPrice = SkinPricing.paidTierPriceLabel(countryCode)
                    onMessage(
                        "Store item '$productId' ($expectedPrice) is not active in Google Play Console yet.",
                    )
                }
            }
            return
        }

        launchBillingFlowInternal(activity, details)
    }

    private fun launchBillingFlowInternal(activity: Activity, details: ProductDetails) {
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        val offerToken = details.oneTimePurchaseOfferDetails?.let { null }
            ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        if (!offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offerToken)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "launchBillingFlow failed (${result.responseCode}): ${result.debugMessage}")
            onMessage("Unable to open Google Play checkout (${result.responseCode}).")
        }
    }

    private fun queryCatalogAndOwnedPurchases() {
        queryProductDetails(onDone = null)
        queryOwnedPurchases(notifyIfEmpty = false)
    }

    private fun queryProductDetails(onDone: (() -> Unit)?) {
        val products = GameSkin.PAID_SKINS.mapNotNull { skin ->
            skin.playProductId?.let { id ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(id)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
        }
        if (products.isEmpty()) {
            onDone?.invoke()
            return
        }

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val prices = mutableMapOf<GameSkin, String>()
                for (details in queryResult.productDetailsList) {
                    val skin = GameSkin.fromProductId(details.productId) ?: continue
                    productDetailsMap[skin] = details
                    val formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice
                        ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                    if (!formattedPrice.isNullOrBlank()) {
                        prices[skin] = formattedPrice
                    }
                }
                if (prices.isNotEmpty()) {
                    onPricesLoaded(prices)
                }
            } else {
                Log.w(TAG, "queryProductDetails failed: ${billingResult.debugMessage}")
            }
            onDone?.invoke()
        }
    }

    private fun queryOwnedPurchases(notifyIfEmpty: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val ownedSkins = processPurchasedList(purchases)
                if (notifyIfEmpty) {
                    if (ownedSkins.isEmpty()) {
                        onMessage("No previous paid skin purchases found on this Google Play account.")
                    } else {
                        onMessage("Restored ${ownedSkins.size} paid skin(s)!")
                    }
                }
            } else if (notifyIfEmpty) {
                onMessage("Could not restore purchases right now.")
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    val unlocked = processPurchasedList(purchases)
                    if (unlocked.isNotEmpty()) {
                        onMessage("Purchased ${unlocked.first().displayName} skin!")
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onMessage("Purchase cancelled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryOwnedPurchases(notifyIfEmpty = false)
                onMessage("Skin already owned — synced to your account!")
            }
            else -> {
                Log.w(TAG, "onPurchasesUpdated error (${billingResult.responseCode}): ${billingResult.debugMessage}")
                onMessage("Purchase could not be completed (${billingResult.responseCode}).")
            }
        }
    }

    private fun processPurchasedList(purchases: List<Purchase>): List<GameSkin> {
        val unlocked = mutableListOf<GameSkin>()
        for (purchase in purchases) {
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                for (productId in purchase.products) {
                    GameSkin.fromProductId(productId)?.let { unlocked.add(it) }
                }
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) { ackResult ->
                        if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                            Log.w(TAG, "acknowledgePurchase failed: ${ackResult.debugMessage}")
                        }
                    }
                }
            } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                onMessage("Purchase is pending confirmation from Google Play.")
            }
        }
        if (unlocked.isNotEmpty()) {
            onPurchasesOwned(unlocked.distinct())
        }
        return unlocked.distinct()
    }

    companion object {
        private const val TAG = "SkinBillingManager"
    }
}
