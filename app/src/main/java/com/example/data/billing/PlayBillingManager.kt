package com.example.data.billing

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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Persists Google Play verified Lifetime Pro entitlement per authenticated user ID so offline
 * workouts and features stay unlocked smoothly across cold launches until Play Billing reconciles.
 */
class ProEntitlementStore(context: Context, userId: String) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val safeUserKey = userId.ifBlank { "default" }
    private val proKey = "is_pro_$safeUserKey"
    private val purchasedAtKey = "pro_purchased_at_$safeUserKey"

    fun isProCached(): Boolean = prefs.getBoolean(proKey, false)

    fun purchasedAtMs(): Long = prefs.getLong(purchasedAtKey, 0L)

    fun setProCached(isPro: Boolean, purchasedAtMs: Long = 0L) {
        prefs.edit().apply {
            putBoolean(proKey, isPro)
            if (isPro && purchasedAtMs > 0L) {
                putLong(purchasedAtKey, purchasedAtMs)
            } else if (!isPro) {
                remove(purchasedAtKey)
            }
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "strengthforge_pro_entitlements"
    }
}

class PlayBillingManager(
    context: Context,
    userId: String
) : ProBillingClient {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val entitlementStore = ProEntitlementStore(appContext, userId)

    private val _billingState = MutableStateFlow(
        BillingUiState(
            isPro = entitlementStore.isProCached(),
            purchasedAtMs = entitlementStore.purchasedAtMs()
        )
    )
    override val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    @Volatile
    private var proProductDetails: ProductDetails? = null

    @Volatile
    private var initialized = false

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        scope.launch {
            handlePurchasesUpdate(billingResult, purchases)
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    override fun initialize() {
        if (initialized) return
        initialized = true
        connectAndSync(showRestoringStatus = false)
    }

    override fun refreshPurchases() {
        if (!initialized) {
            initialize()
            return
        }
        if (billingClient.isReady) {
            scope.launch {
                if (proProductDetails == null) {
                    queryProductDetailsInternal()
                }
                queryOwnedPurchasesInternal(showResultMessage = false)
            }
        } else {
            connectAndSync(showRestoringStatus = false)
        }
    }

    override fun restorePurchases() {
        _billingState.update {
            it.copy(
                isRestoring = true,
                statusMessage = null,
                errorMessage = null
            )
        }
        if (billingClient.isReady) {
            scope.launch {
                queryOwnedPurchasesInternal(showResultMessage = true)
            }
        } else {
            connectAndSync(showRestoringStatus = true)
        }
    }

    override fun launchLifetimePurchase(activity: Activity) {
        if (_billingState.value.isPro) {
            _billingState.update {
                it.copy(
                    statusMessage = "StrengthForge Pro Lifetime is already active on your account.",
                    errorMessage = null
                )
            }
            return
        }

        val details = proProductDetails
        if (details == null || !billingClient.isReady) {
            _billingState.update {
                it.copy(
                    isConnecting = true,
                    statusMessage = null,
                    errorMessage = null
                )
            }
            connectAndSync(
                showRestoringStatus = false,
                onConnectedReady = { loadedDetails ->
                    if (loadedDetails != null) {
                        launchBillingSheetInternal(activity, loadedDetails)
                    } else {
                        _billingState.update {
                            it.copy(
                                isPurchasing = false,
                                errorMessage = "Google Play product '${BillingConstants.PRO_LIFETIME_PRODUCT_ID}' is not available yet. Verify your Play Console in-app product is active and you are signed into Google Play."
                            )
                        }
                    }
                }
            )
            return
        }

        launchBillingSheetInternal(activity, details)
    }

    override fun clearMessages() {
        _billingState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    override fun release() {
        runCatching { billingClient.endConnection() }
        scope.cancel()
    }

    private fun connectAndSync(
        showRestoringStatus: Boolean,
        onConnectedReady: ((ProductDetails?) -> Unit)? = null
    ) {
        _billingState.update { it.copy(isConnecting = true) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                scope.launch {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.update {
                            it.copy(
                                isConnecting = false,
                                isBillingAvailable = true,
                                errorMessage = null
                            )
                        }
                        val details = queryProductDetailsInternal()
                        queryOwnedPurchasesInternal(showResultMessage = showRestoringStatus)
                        onConnectedReady?.invoke(details)
                    } else {
                        Log.w(TAG, "Billing setup failed (${billingResult.responseCode}): ${billingResult.debugMessage}")
                        _billingState.update {
                            it.copy(
                                isConnecting = false,
                                isRestoring = false,
                                isBillingAvailable = false,
                                errorMessage = if (showRestoringStatus || onConnectedReady != null) {
                                    "Google Play Billing unavailable (${billingResult.debugMessage.ifBlank { "check Play Store connection" }})."
                                } else {
                                    it.errorMessage
                                }
                            )
                        }
                        onConnectedReady?.invoke(null)
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                scope.launch {
                    _billingState.update { it.copy(isConnecting = false) }
                }
            }
        })
    }

    private suspend fun queryProductDetailsInternal(): ProductDetails? {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(BillingConstants.PRO_LIFETIME_PRODUCT_ID)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryProductDetails(params)
        }
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "Product details query failed: ${result.billingResult.debugMessage}")
            return proProductDetails
        }

        val details = result.productDetailsList
            ?.firstOrNull { it.productId == BillingConstants.PRO_LIFETIME_PRODUCT_ID }
        proProductDetails = details

        if (details != null) {
            val formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice
                ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                ?: ""
            _billingState.update {
                it.copy(
                    formattedPrice = formattedPrice,
                    productTitle = details.title.ifBlank { it.productTitle },
                    isBillingAvailable = true
                )
            }
        }
        return details
    }

    private suspend fun queryOwnedPurchasesInternal(showResultMessage: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryPurchasesAsync(params)
        }
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(
                    isRestoring = false,
                    errorMessage = if (showResultMessage) {
                        "Could not verify purchases: ${result.billingResult.debugMessage}"
                    } else {
                        it.errorMessage
                    }
                )
            }
            return
        }

        val ownedLifetime = result.purchasesList.firstOrNull { purchase ->
            purchase.products.contains(BillingConstants.PRO_LIFETIME_PRODUCT_ID) &&
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        }
        val pendingLifetime = result.purchasesList.firstOrNull { purchase ->
            purchase.products.contains(BillingConstants.PRO_LIFETIME_PRODUCT_ID) &&
                purchase.purchaseState == Purchase.PurchaseState.PENDING
        }

        if (ownedLifetime != null) {
            acknowledgeIfNeeded(ownedLifetime)
            entitlementStore.setProCached(true, ownedLifetime.purchaseTime)
            _billingState.update {
                it.copy(
                    isPro = true,
                    isRestoring = false,
                    isPurchasing = false,
                    purchasedAtMs = ownedLifetime.purchaseTime,
                    statusMessage = if (showResultMessage) {
                        "StrengthForge Pro Lifetime restored!"
                    } else {
                        it.statusMessage
                    },
                    errorMessage = null
                )
            }
        } else {
            entitlementStore.setProCached(false, 0L)
            _billingState.update {
                it.copy(
                    isPro = false,
                    isRestoring = false,
                    purchasedAtMs = 0L,
                    statusMessage = when {
                        pendingLifetime != null -> "Your Google Play purchase is pending payment confirmation."
                        showResultMessage -> "No previous StrengthForge Pro purchase found for this Google Play account."
                        else -> it.statusMessage
                    }
                )
            }
        }
    }

    private fun launchBillingSheetInternal(activity: Activity, details: ProductDetails) {
        val productDetailsParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        val offerToken = details.oneTimePurchaseOfferDetailsList
            ?.firstOrNull()
            ?.offerToken
        if (!offerToken.isNullOrBlank()) {
            productDetailsParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParamsBuilder.build()))
            .build()

        _billingState.update {
            it.copy(
                isPurchasing = true,
                statusMessage = null,
                errorMessage = null
            )
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(
                    isPurchasing = false,
                    errorMessage = "Could not open Google Play checkout (${launchResult.debugMessage.ifBlank { "try again" }})."
                )
            }
        }
    }

    private suspend fun handlePurchasesUpdate(
        billingResult: BillingResult,
        purchases: List<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val matchingPurchase = purchases
                    ?.firstOrNull { it.products.contains(BillingConstants.PRO_LIFETIME_PRODUCT_ID) }
                when (matchingPurchase?.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> {
                        acknowledgeIfNeeded(matchingPurchase)
                        entitlementStore.setProCached(true, matchingPurchase.purchaseTime)
                        _billingState.update {
                            it.copy(
                                isPro = true,
                                isPurchasing = false,
                                isRestoring = false,
                                purchasedAtMs = matchingPurchase.purchaseTime,
                                statusMessage = "Welcome to StrengthForge Pro Lifetime!",
                                errorMessage = null
                            )
                        }
                    }
                    Purchase.PurchaseState.PENDING -> {
                        _billingState.update {
                            it.copy(
                                isPurchasing = false,
                                statusMessage = "Purchase is pending Google Play approval. Pro unlocks automatically once payment completes.",
                                errorMessage = null
                            )
                        }
                    }
                    else -> {
                        queryOwnedPurchasesInternal(showResultMessage = false)
                        _billingState.update { it.copy(isPurchasing = false) }
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.update {
                    it.copy(
                        isPurchasing = false,
                        statusMessage = null,
                        errorMessage = null
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryOwnedPurchasesInternal(showResultMessage = true)
                _billingState.update { it.copy(isPurchasing = false) }
            }
            else -> {
                _billingState.update {
                    it.copy(
                        isPurchasing = false,
                        errorMessage = "Google Play checkout could not complete (${billingResult.debugMessage.ifBlank { "Error ${billingResult.responseCode}" }})."
                    )
                }
            }
        }
    }

    private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            val ackResult = withContext(Dispatchers.IO) {
                billingClient.acknowledgePurchase(ackParams)
            }
            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "Acknowledge failed: ${ackResult.debugMessage}")
            }
        }
    }

    companion object {
        private const val TAG = "PlayBillingManager"
    }
}
