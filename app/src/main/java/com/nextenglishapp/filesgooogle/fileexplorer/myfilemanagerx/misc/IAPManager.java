package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementation according to Google Play Billing Documentation:
 * https://developer.android.com/google/play/billing
 */
public class IAPManager implements PurchasesUpdatedListener {

    private static final String TAG = "IAPManager";
    
    // Product IDs (Must match Google Play Console)
    public static final String PRODUCT_ID_REMOVE_ADS = "remove_ads";
    public static final String PRODUCT_ID_YEARLY = "remove_ads_yearly";
    public static final String PRODUCT_ID_LIFETIME = "remove_ads_lifetime";
    
    private static final String PREF_NAME = "AdmobPref";
    private static final String KEY_IS_ADS_REMOVED = "is_ads_removed";
    
    // DEBUG_MODE: Set to false for production
    private static final boolean DEBUG_MODE = true; 

    private final BillingClient billingClient;
    private final Activity activity;
    private final SharedPreferences prefs;
    
    private ProductDetails removeAdsProductDetails;
    private ProductDetails yearlyProductDetails;
    private ProductDetails lifetimeProductDetails;

    public interface OnPurchaseListener {
        void onPurchaseSuccess();
        void onPurchaseFailed(String error);
        default void onPurchasePending() {}
    }

    private OnPurchaseListener purchaseListener;

    public IAPManager(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        
        // 1. Initialize BillingClient
        this.billingClient = BillingClient.newBuilder(activity)
                .setListener(this)
                .enablePendingPurchases()
                .build();
    }

    /**
     * 2. Connect to Google Play
     */
    public void startConnection() {
        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "Billing Setup Finished successfully");
                    queryPurchases();
                    queryProductDetails();
                } else {
                    Log.e(TAG, "Billing Setup Failed: " + billingResult.getDebugMessage());
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                Log.w(TAG, "Billing Service Disconnected.");
            }
        });
    }

    /**
     * Fetch prices and details from Google Play
     */
    private void queryProductDetails() {
        if (!billingClient.isReady()) return;

        // 1. Query IN-APP Products (Remove Ads One-time, Lifetime)
        List<QueryProductDetailsParams.Product> inAppProductList = new ArrayList<>();
        inAppProductList.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_REMOVE_ADS).setProductType(BillingClient.ProductType.INAPP).build());
        inAppProductList.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_LIFETIME).setProductType(BillingClient.ProductType.INAPP).build());

        QueryProductDetailsParams inAppParams = QueryProductDetailsParams.newBuilder()
                .setProductList(inAppProductList)
                .build();

        billingClient.queryProductDetailsAsync(inAppParams, (billingResult, productDetailsList) -> {
            Log.d(TAG, "queryProductDetails (INAPP) Response: " + billingResult.getResponseCode());
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && productDetailsList != null) {
                for (ProductDetails productDetails : productDetailsList) {
                    if (productDetails.getProductId().equals(PRODUCT_ID_REMOVE_ADS)) {
                        removeAdsProductDetails = productDetails;
                    } else if (productDetails.getProductId().equals(PRODUCT_ID_LIFETIME)) {
                        lifetimeProductDetails = productDetails;
                    }
                }
            }
        });

        // 2. Query SUBSCRIPTIONS (Yearly)
        List<QueryProductDetailsParams.Product> subProductList = new ArrayList<>();
        subProductList.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_YEARLY).setProductType(BillingClient.ProductType.SUBS).build());

        QueryProductDetailsParams subParams = QueryProductDetailsParams.newBuilder()
                .setProductList(subProductList)
                .build();

        billingClient.queryProductDetailsAsync(subParams, (billingResult, productDetailsList) -> {
            Log.d(TAG, "queryProductDetails (SUBS) Response: " + billingResult.getResponseCode());
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && productDetailsList != null) {
                for (ProductDetails productDetails : productDetailsList) {
                    if (productDetails.getProductId().equals(PRODUCT_ID_YEARLY)) {
                        yearlyProductDetails = productDetails;
                    }
                }
            }
        });
    }

    /**
     * Refresh purchase status - Used at app start
     */
    public void queryPurchases() {
        if (!billingClient.isReady()) return;

        // Check current saved state
        boolean alreadyRemoved = isAdsRemoved(activity);

        billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                (billingResult1, inAppPurchases) -> {
                    if (billingResult1.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        boolean inAppFound = processPurchases(inAppPurchases);

                        billingClient.queryPurchasesAsync(
                                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
                                (billingResult2, subscriptionPurchases) -> {
                                    if (billingResult2.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                                        boolean subsFound = processPurchases(subscriptionPurchases);
                                        
                                        // Update state only if we found something or if we are sure it's gone
                                        // Avoid turning ads back on if query failed or if it's already removed
                                        if (inAppFound || subsFound) {
                                            setAdsRemoved(true);
                                        } else if (alreadyRemoved) {
                                            // If it was already removed, but query found nothing, 
                                            // we might want to check if it was a subscription that expired.
                                            // For now, let's keep it removed to avoid showing ads to premium users on laggy connections.
                                            // Only set to false if we are absolutely sure.
                                            // setAdsRemoved(false); // Commented out to be safe
                                        }
                                    }
                                }
                        );
                    }
                }
        );
    }

    private boolean processPurchases(List<Purchase> purchases) {
        boolean validFound = false;
        if (purchases != null) {
            for (Purchase purchase : purchases) {
                if (purchase.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                    for (String productId : purchase.getProducts()) {
                        if (productId.equals(PRODUCT_ID_REMOVE_ADS) || 
                            productId.equals(PRODUCT_ID_YEARLY) || 
                            productId.equals(PRODUCT_ID_LIFETIME)) {
                            validFound = true;
                            if (!purchase.isAcknowledged()) {
                                acknowledgePurchase(purchase);
                            }
                        }
                    }
                }
            }
        }
        return validFound;
    }

    /**
     * Launch Purchase Flow
     */
    public void launchPurchaseFlow(String productId, OnPurchaseListener listener) {
        this.purchaseListener = listener;
        
        if (!billingClient.isReady()) {
            Log.w(TAG, "launchPurchaseFlow: BillingClient not ready. Reconnecting...");
            startConnection();
            if (listener != null) listener.onPurchaseFailed("Syncing with Google... please try again in a moment.");
            return;
        }

        if (DEBUG_MODE) {
            setAdsRemoved(true);
            if (purchaseListener != null) purchaseListener.onPurchaseSuccess();
            return;
        }

        ProductDetails targetDetails = null;
        if (productId.equals(PRODUCT_ID_REMOVE_ADS)) targetDetails = removeAdsProductDetails;
        else if (productId.equals(PRODUCT_ID_YEARLY)) targetDetails = yearlyProductDetails;
        else if (productId.equals(PRODUCT_ID_LIFETIME)) targetDetails = lifetimeProductDetails;

        Log.d(TAG, "launchPurchaseFlow: productId=" + productId + " targetDetails=" + (targetDetails != null));

        if (targetDetails != null) {
            List<BillingFlowParams.ProductDetailsParams> productDetailsParamsList = new ArrayList<>();
            BillingFlowParams.ProductDetailsParams.Builder paramsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(targetDetails);
            
            if (targetDetails.getProductType().equals(BillingClient.ProductType.SUBS) && 
                targetDetails.getSubscriptionOfferDetails() != null && 
                !targetDetails.getSubscriptionOfferDetails().isEmpty()) {
                paramsBuilder.setOfferToken(targetDetails.getSubscriptionOfferDetails().get(0).getOfferToken());
            }

            productDetailsParamsList.add(paramsBuilder.build());
            BillingFlowParams billingFlowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(productDetailsParamsList)
                    .build();

            billingClient.launchBillingFlow(activity, billingFlowParams);
        } else {
            if (listener != null) listener.onPurchaseFailed("Product not loaded yet.");
            queryProductDetails();
        }
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
        if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase purchase : purchases) {
                handlePurchase(purchase);
            }
        } else if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
            if (purchaseListener != null) purchaseListener.onPurchaseFailed("Canceled");
        } else {
            if (purchaseListener != null) purchaseListener.onPurchaseFailed(billingResult.getDebugMessage());
        }
    }

    private void handlePurchase(Purchase purchase) {
        if (purchase.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
            setAdsRemoved(true);
            if (purchaseListener != null) purchaseListener.onPurchaseSuccess();
            if (!purchase.isAcknowledged()) acknowledgePurchase(purchase);
        } else if (purchase.getPurchaseState() == Purchase.PurchaseState.PENDING) {
            if (purchaseListener != null) purchaseListener.onPurchasePending();
        }
    }

    private void acknowledgePurchase(Purchase purchase) {
        AcknowledgePurchaseParams params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.getPurchaseToken()).build();
        billingClient.acknowledgePurchase(params, billingResult -> {
            Log.d(TAG, "Acknowledge Result: " + billingResult.getResponseCode());
        });
    }

    public void destroy() {
        if (billingClient != null && billingClient.isReady()) {
            billingClient.endConnection();
        }
    }

    public ProductDetails getYearlyProduct() { return yearlyProductDetails; }
    public ProductDetails getLifetimeProduct() { return lifetimeProductDetails; }

    private void setAdsRemoved(boolean value) {
        Log.d(TAG, "Setting is_ads_removed to: " + value);
        prefs.edit().putBoolean(KEY_IS_ADS_REMOVED, value).commit(); // Using commit to ensure it's saved before finish()
    }

    public static boolean isAdsRemoved(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_ADS_REMOVED, false);
    }
}



