package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.billingclient.api.ProductDetails;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IAPManager;
import java.util.List;

public class PremiumActivity extends AppCompatActivity {

    private IAPManager iapManager;
    private TextView tvYearlyPrice;
    private TextView tvLifetimePrice;
    private Button btnBuyYearly;
    private Button btnBuyLifetime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_premium);

        iapManager = new IAPManager(this);
        iapManager.startConnection();

        initViews();
        setupListeners();
        updatePrices();
    }

    private void initViews() {
        tvYearlyPrice = findViewById(R.id.tv_yearly_price);
        tvLifetimePrice = findViewById(R.id.tv_lifetime_price);
        btnBuyYearly = findViewById(R.id.btn_buy_yearly);
        btnBuyLifetime = findViewById(R.id.btn_buy_lifetime);
    }

    private void setupListeners() {
        findViewById(R.id.btn_close).setOnClickListener(v -> finish());
        
        // Restore Purchases Link
        View restoreLink = findViewById(R.id.tv_restore_purchases);
        if (restoreLink != null) {
            restoreLink.setOnClickListener(v -> {
                Toast.makeText(this, "Restoring purchases...", Toast.LENGTH_SHORT).show();
                iapManager.queryPurchases();
                applyPrices(); // Refresh UI
            });
        }
        
        // Privacy Policy Link
        View privacyLink = findViewById(R.id.tv_privacy_policy);
        if (privacyLink != null) {
            privacyLink.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                intent.setData(android.net.Uri.parse("https://your-privacy-policy-link.com"));
                startActivity(intent);
            });
        }

        btnBuyYearly.setOnClickListener(v -> {
            btnBuyYearly.setEnabled(false);
            btnBuyYearly.setText("Processing...");
            iapManager.launchPurchaseFlow(IAPManager.PRODUCT_ID_YEARLY, new IAPManager.OnPurchaseListener() {
                @Override
                public void onPurchaseSuccess() {
                    btnBuyYearly.setEnabled(true);
                    btnBuyYearly.setText("GET NOW");
                    showSuccessOverlay("Yearly Premium Activated Successfully!");
                }

                @Override
                public void onPurchasePending() {
                    btnBuyYearly.setEnabled(true);
                    btnBuyYearly.setText("BUY NOW");
                    Toast.makeText(PremiumActivity.this, "Payment is pending.", Toast.LENGTH_LONG).show();
                }

                @Override
                public void onPurchaseFailed(String error) {
                    btnBuyYearly.setEnabled(true);
                    btnBuyYearly.setText("BUY NOW");
                    Toast.makeText(PremiumActivity.this, "Failed: " + error, Toast.LENGTH_SHORT).show();
                }
            });
        });

        btnBuyLifetime.setOnClickListener(v -> {
            btnBuyLifetime.setEnabled(false);
            btnBuyLifetime.setText("Processing...");
            iapManager.launchPurchaseFlow(IAPManager.PRODUCT_ID_LIFETIME, new IAPManager.OnPurchaseListener() {
                @Override
                public void onPurchaseSuccess() {
                    btnBuyLifetime.setEnabled(true);
                    btnBuyLifetime.setText("GET NOW");
                    showSuccessOverlay("Lifetime Premium Unlocked!");
                }

                @Override
                public void onPurchasePending() {
                    btnBuyLifetime.setEnabled(true);
                    btnBuyLifetime.setText("BUY NOW");
                    Toast.makeText(PremiumActivity.this, "Payment is pending.", Toast.LENGTH_LONG).show();
                }

                @Override
                public void onPurchaseFailed(String error) {
                    btnBuyLifetime.setEnabled(true);
                    btnBuyLifetime.setText("BUY NOW");
                    Toast.makeText(PremiumActivity.this, "Failed: " + error, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void updatePrices() {
        applyPrices();
        final int[] attempts = {0};
        android.os.Handler handler = new android.os.Handler();
        Runnable checkPricesRunnable = new Runnable() {
            @Override
            public void run() {
                if (applyPrices() || attempts[0] > 10) return;
                attempts[0]++;
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(checkPricesRunnable, 1000);
    }

    private boolean applyPrices() {
        ProductDetails yearlyBoundary = iapManager.getYearlyProduct();
        ProductDetails lifetimeBoundary = iapManager.getLifetimeProduct();
        boolean loaded = false;

        if (yearlyBoundary != null && yearlyBoundary.getSubscriptionOfferDetails() != null && !yearlyBoundary.getSubscriptionOfferDetails().isEmpty()) {
            List<ProductDetails.SubscriptionOfferDetails> offers = yearlyBoundary.getSubscriptionOfferDetails();
            if (!offers.isEmpty() && !offers.get(0).getPricingPhases().getPricingPhaseList().isEmpty()) {
                String price = offers.get(0).getPricingPhases().getPricingPhaseList().get(0).getFormattedPrice();
                tvYearlyPrice.setText(price + " / year");
                loaded = true;
            }
        }

        if (lifetimeBoundary != null) {
            String price = lifetimeBoundary.getOneTimePurchaseOfferDetails().getFormattedPrice();
            tvLifetimePrice.setText(price);
            loaded = true;
        }

        // Apply Strikethrough to old prices
        TextView tvYearlyOld = findViewById(R.id.tv_yearly_old_price);
        TextView tvLifetimeOld = findViewById(R.id.tv_lifetime_old_price);
        if (tvYearlyOld != null) tvYearlyOld.setPaintFlags(tvYearlyOld.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        if (tvLifetimeOld != null) tvLifetimeOld.setPaintFlags(tvLifetimeOld.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);

        // Check if already purchased
        if (IAPManager.isAdsRemoved(this)) {
            btnBuyYearly.setEnabled(false);
            btnBuyYearly.setText("Active");
            btnBuyLifetime.setEnabled(false);
            btnBuyLifetime.setText("Active");
        }

        return loaded;
    }

    private void showSuccessOverlay(String message) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.setContentView(R.layout.dialog_premium_success);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        
        TextView tvMsg = dialog.findViewById(R.id.tv_success_message);
        Button btnDone = dialog.findViewById(R.id.btn_success_done);
        
        tvMsg.setText(message);
        btnDone.setOnClickListener(v -> {
            dialog.dismiss();
            setResult(RESULT_OK);
            finish();
        });
        
        dialog.setCancelable(false);
        dialog.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (iapManager != null) {
            iapManager.destroy();
        }
    }
}

