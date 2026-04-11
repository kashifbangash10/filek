/*
 * Copyright (C) 2014 Hari Krishna Dulipudi
 * Copyright (C) 2013 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http:
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ContentProviderClient;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Point;
import android.net.Uri;
import android.os.RemoteException;
import android.text.format.DateUtils;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.collection.ArrayMap;

import com.cloudrail.si.CloudRail;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.cast.Casty;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.AnalyticsManager;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.ContentProviderClientCompat;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.CrashReportingManager;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.NotificationUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.RootsCache;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.SAFManager;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.ThumbnailCache;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.server.SimpleWebServer;

import android.app.Application;
import android.os.Bundle;
import android.util.Log;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.firebase.FirebaseApp;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.AdError;
import androidx.annotation.NonNull;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import android.os.Handler;
import android.os.Looper;
import java.util.Arrays;
import java.util.Date;

public class DocumentsApplication extends Application {
    private static final long PROVIDER_ANR_TIMEOUT = 20 * DateUtils.SECOND_IN_MILLIS;
    private static DocumentsApplication sInstance;

    static {
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);
    }

    private RootsCache mRoots;
    private ArrayMap<Integer, Long> mSizes = new ArrayMap<Integer, Long>();
    private SAFManager mSAFManager;
    private Point mThumbnailsSize;
    private ThumbnailCache mThumbnailCache;

    private SimpleWebServer simpleWebServer;
    private boolean isStarted;
    private AppOpenAd appOpenAd = null;
    private Activity currentActivity;
    private static boolean isShowingAd = false;
    private boolean shouldShowNextAd = true;
    private long loadTime = 0;
    private Casty mCasty;

    public static RootsCache getRootsCache(Context context) {
        return ((DocumentsApplication) context.getApplicationContext()).mRoots;
    }

    public static RootsCache getRootsCache() {
        return ((DocumentsApplication) DocumentsApplication.getInstance().getApplicationContext()).mRoots;
    }

    public static ArrayMap<Integer, Long> getFolderSizes() {
        return getInstance().mSizes;
    }

    public static SAFManager getSAFManager(Context context) {
        return ((DocumentsApplication) context.getApplicationContext()).mSAFManager;
    }

    public static ThumbnailCache getThumbnailCache(Context context) {
        final DocumentsApplication app = (DocumentsApplication) context.getApplicationContext();
        return app.mThumbnailCache;
    }

    public static ThumbnailCache getThumbnailsCache(Context context, Point size) {
        return getThumbnailCache(context);
    }

    public static ContentProviderClient acquireUnstableProviderOrThrow(
            ContentResolver resolver, String authority) throws RemoteException {
        if (authority == null) {
            throw new RemoteException("Authority is null");
        }
        final ContentProviderClient client = ContentProviderClientCompat.acquireUnstableContentProviderClient(resolver, authority);
        if (client == null) {
            throw new RemoteException("Failed to acquire provider for " + authority);
        }
        ContentProviderClientCompat.setDetectNotResponding(client, PROVIDER_ANR_TIMEOUT);
        return client;
    }

    @Override
    public void onCreate() {
        Utils.setAppThemeStyle(getBaseContext());
        super.onCreate();
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this);
        }

        // Configure WebView data directory for multi-process compatibility
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            String processName = getProcessName();
            if (!getPackageName().equals(processName)) {
                android.webkit.WebView.setDataDirectorySuffix(processName);
            }
        }
        
        // Initialize Ad Handler early to check status
        vocsy.ads.AdsHandler.getInstance(this);

        // Initialize AdMob
        initializeAdMob();

        if (!BuildConfig.DEBUG) {
            AnalyticsManager.intialize(getApplicationContext());
        }

        sInstance = this;
        final ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        final int memoryClassBytes = am.getMemoryClass() * 1024 * 1024;
        CloudRail.setAppKey(BuildConfig.LICENSE_KEY);
        CrashReportingManager.enable(getApplicationContext(), !BuildConfig.DEBUG);

        mRoots = new RootsCache(this);
        mRoots.updateAsync();

        mSAFManager = new SAFManager(this);

        mThumbnailCache = new ThumbnailCache(memoryClassBytes / 4);

        final IntentFilter packageFilter = new IntentFilter();
        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_DATA_CLEARED);
        packageFilter.addDataScheme("package");
        registerReceiver(mCacheReceiver, packageFilter);

        final IntentFilter localeFilter = new IntentFilter();
        localeFilter.addAction(Intent.ACTION_LOCALE_CHANGED);
        registerReceiver(mCacheReceiver, localeFilter);

        if (Utils.hasOreo()) {
            NotificationUtils.createNotificationChannels(this);
        }
    }

    public static synchronized DocumentsApplication getInstance() {
        return sInstance;
    }

    public void initCasty(Activity activity) {
        mCasty = Casty.create(activity);
    }

    public Casty getCasty() {
        return mCasty;
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        mThumbnailCache.onTrimMemory(level);
    }

    private BroadcastReceiver mCacheReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            final Uri data = intent.getData();
            if (data != null) {
                final String authority = data.getAuthority();
                mRoots.updateAuthorityAsync(authority);
            } else {
                mRoots.updateAsync();
            }
        }
    };
    
    private void initializeAppOpenAds() {
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, Bundle savedInstanceState) {}
            
            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                currentActivity = activity;
            }
            
            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                currentActivity = activity;
            }
            
            @Override
            public void onActivityPaused(@NonNull Activity activity) {}
            
            @Override
            public void onActivityStopped(@NonNull Activity activity) {}
            
            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
            
            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
                if (currentActivity == activity) {
                    currentActivity = null;
                }
            }
        });
        
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                // Short delay to ensure the activity is fully in foreground and ready
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    showAppOpenAd();
                }, 500);
            }
        });
        
        fetchAppOpenAd();
    }
    
    public void fetchAppOpenAd() {
        if (isAdAvailable() || !vocsy.ads.AdsHandler.isAdsOn()) {
            return;
        }
        
        AppOpenAd.AppOpenAdLoadCallback loadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd ad) {
                appOpenAd = ad;
                loadTime = (new Date()).getTime();
                Log.d("AppOpenAd", "SUCCESS: App Open Ad loaded successfully");
            }
            
            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.e("AppOpenAd", "ERROR: Failed to load App Open Ad: " + loadAdError.getMessage() + " Code: " + loadAdError.getCode());
                Log.e("AppOpenAd", "Check if real ID is being used in debug or if account is ready.");
            }
        };
        
        AdRequest request = new AdRequest.Builder().build();
        String adUnitId = getString(R.string.admob_app_open);
        Log.d("AppOpenAd", "Fetching App Open Ad with ID: " + adUnitId);
        
        AppOpenAd.load(
            this,
            adUnitId,
            request,
            AppOpenAd.APP_OPEN_AD_ORIENTATION_PORTRAIT,
            loadCallback
        );
    }
    
    private boolean isAdAvailable() {
        return appOpenAd != null && wasLoadTimeLessThanNHoursAgo(4);
    }
    
    private boolean wasLoadTimeLessThanNHoursAgo(long numHours) {
        long dateDifference = (new Date()).getTime() - loadTime;
        long numMilliSecondsPerHour = 3600000;
        return (dateDifference < (numMilliSecondsPerHour * numHours));
    }
    
    public void showAppOpenAd() {
        Log.d("AppOpenAd", "showAppOpenAd called. isShowingAd: " + isShowingAd);
        
        // Check if ads are enabled for this user
        if (!vocsy.ads.AdsHandler.isAdsOn()) {
            Log.d("AppOpenAd", "Ads are OFF for this user. Skipping App Open Ad.");
            return;
        }

        if (isShowingAd) {
            Log.d("AppOpenAd", "Ad is already showing, returning.");
            return;
        }

        if (!isAdAvailable()) {
            Log.d("AppOpenAd", "Ad not available, fetching...");
            fetchAppOpenAd();
            return;
        }
        
        if (currentActivity == null) {
            Log.d("AppOpenAd", "currentActivity is null, returning.");
            return;
        }

        if (currentActivity instanceof SplashActivity) {
            Log.d("AppOpenAd", "Currently in SplashActivity, skipping ad show.");
            return;
        }

        if (!shouldShowNextAd) {
            shouldShowNextAd = true;
            Log.d("AppOpenAd", "Skipping ad this time based on 1-on-1 logic.");
            return;
        }

        Log.d("AppOpenAd", "Condition met, showing ad on activity: " + currentActivity.getClass().getSimpleName());
        shouldShowNextAd = false;
        
        appOpenAd.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                Log.d("AppOpenAd", "Ad dismissed");
                appOpenAd = null;
                isShowingAd = false;
                fetchAppOpenAd();
            }
            
            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull com.google.android.gms.ads.AdError adError) {
                Log.e("AppOpenAd", "Ad failed to show: " + adError.getMessage());
                appOpenAd = null;
                isShowingAd = false;
                fetchAppOpenAd();
            }
            
            @Override
            public void onAdShowedFullScreenContent() {
                isShowingAd = true;
                Log.d("AppOpenAd", "onAdShowedFullScreenContent callback received");
            }
        });
        
        appOpenAd.show(currentActivity);
    }

    private void initializeAdMob() {
        new Thread(() -> {
            try {
                if (!com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils.isGooglePlayServicesAvailable(this)) {
                    android.util.Log.e("AdMobInit", "Google Play Services not available, skipping AdMob initialization");
                    return;
                }
                // Configure Test Devices BEFORE initialization
                RequestConfiguration configuration = new RequestConfiguration.Builder()
                        .setTestDeviceIds(Arrays.asList(AdRequest.DEVICE_ID_EMULATOR, 
                            "7D47643F84F98DA4D58DBD367E3DD4D3",
                            "52828705723C3B259FBC6B738B3610A2"))
                        .build();
                MobileAds.setRequestConfiguration(configuration);

                MobileAds.initialize(this, initializationStatus -> {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        Log.d("AdMobInit", "MobileAds initialized successfully");
                        initializeAppOpenAds();
                    });
                });
            } catch (Exception e) {
                Log.e("AdMobInit", "Failed to start initialization", e);
            }
        }).start();
    }
}

