package vocsy.ads;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.common.util.IOUtils;

import java.io.IOException;

public class AdsHandler {
    /**
     * always remember to remove this test id's, after complete app.
     */
    public static AdsHandler instance;
    public static String bannerId = "";
    public static String nativeId = "";
    public static String interstitialId = "";
    public static String rewardedId = "";
    public static String openAds = "";

    public static SharedPreferences sharedPreferences;
    public static SharedPreferences.Editor editor;

    @SuppressLint("StaticFieldLeak")
    private static Activity activity;

    public AdsHandler() {
    }

    public static byte[] getByte (Context context, int i) throws IOException {
         return  IOUtils.toByteArray(context.getResources().openRawResource(i));
    }

    public static void setAdsOn(boolean switchAds) {
        editor.putBoolean("ads", switchAds);
        editor.apply();
    }

    public static boolean isAdsOn() {
        if (sharedPreferences == null) return false;
        
        // Default Google Ads switch
        boolean adsSwitch = sharedPreferences.getBoolean("ads", true);
        if (!adsSwitch) return false;

        // Force ads ON for testing, even if IAP says removed
        // boolean isIapAdsRemoved = sharedPreferences.getBoolean("is_ads_removed", false);
        // android.util.Log.d("AdsHandler", "isAdsOn() check: adsSwitch=" + adsSwitch + ", isIapAdsRemoved=" + isIapAdsRemoved);
        // return !isIapAdsRemoved;
        
        return true; 
    }

    @SuppressLint("CommitPrefEdits")
    public static synchronized AdsHandler getInstance(Activity activity) {
        AdsHandler.activity = activity;
        sharedPreferences = activity.getSharedPreferences("AdmobPref", Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();

        if (instance == null) {
            instance = new AdsHandler();
        }

        return instance;
    }

    @SuppressLint("CommitPrefEdits")
    public static synchronized AdsHandler getInstance(Context context) {
        sharedPreferences = context.getSharedPreferences("AdmobPref", Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();

        if (instance == null) {
            instance = new AdsHandler();
        }

        return instance;
    }
}
