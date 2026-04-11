/*
 * Copyright (C) 2014 Hari Krishna Dulipudi
 * Copyright (C) 2013 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import static android.content.Context.RECEIVER_EXPORTED;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.BaseActivity.State.MODE_GRID;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.HomeAdapter.TYPE_MAIN;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.HomeAdapter.TYPE_RECENT;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.HomeAdapter.TYPE_SHORTCUT;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.AppsProvider.getRunningAppProcessInfo;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.BaseActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.DocumentsActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.DocumentsApplication;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.CommonInfo;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.HomeAdapter;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.common.DialogBuilder;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.common.RecyclerFragment;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.cursor.LimitCursorWrapper;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.loader.RecentLoader;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.AsyncTask;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IconHelper;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IconUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.RootsCache;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DirectoryResult;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.RootInfo;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.AppsProvider;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.setting.SettingsActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.MediaDocumentsProvider;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.ExtraDocumentsProvider;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.ExternalStorageProvider;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.provider.NonMediaDocumentsProvider;



/**
 * Display home.
 */
public class HomeFragment extends RecyclerFragment implements HomeAdapter.OnItemClickListener {
    public static final String TAG = "HomeFragment";
    public static final String ROOTS_CHANGED = "android.intent.action.ROOTS_CHANGED";
    private static final int MAX_RECENT_COUNT = 10;

    private final int mLoaderId = 42;
    private RootsCache roots;
    private LoaderManager.LoaderCallbacks<DirectoryResult> mCallbacks;
    private RootInfo mHomeRoot;
    private BaseActivity mActivity;
    private IconHelper mIconHelper;
    private ArrayList<CommonInfo> mainData;
    private static ArrayList<CommonInfo> sCachedShortcutsData;
    private ArrayList<CommonInfo> shortcutsData;
    private HomeAdapter mAdapter;
    private RootInfo processRoot;

    // Storage Cards ke liye Views
    private CardView internalStorageCard, sdCardCard;
    private TextView internalStorageTitle, internalStorageInfo, internalStoragePercentage;
    private TextView sdCardTitle, sdCardInfo, sdCardPercentage;
    private ProgressBar internalStorageProgress, sdCardProgress;

    // App Manager Card Views
    private CardView appManagerCard;
    private TextView tvAppmanSub, tvAppmanUserCount, tvAppmanSystemCount, tvAppmanSize, tvAppmanUpdates;
    private LinearLayout llMiniApps;

    private com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IAPManager iapManager;

    public static void show(FragmentManager fm) {
        final HomeFragment fragment = new HomeFragment();
        final FragmentTransaction ft = fm.beginTransaction();
        ft.replace(R.id.container_directory, fragment, TAG);
        ft.commitAllowingStateLoss();
    }

    public static HomeFragment get(FragmentManager fm) {
        return (HomeFragment) fm.findFragmentByTag(TAG);
    }

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);



        RecyclerView recyclerView = getListView();
        recyclerView.setLayoutManager(new GridLayoutManager(getActivity(), 3));

        // Storage Cards ke Views ko initialize karein
        internalStorageCard = view.findViewById(R.id.internal_storage_card);
        internalStorageTitle = view.findViewById(R.id.internal_storage_title);
        internalStorageInfo = view.findViewById(R.id.internal_storage_info);
        internalStoragePercentage = view.findViewById(R.id.internal_storage_percentage);
        internalStorageProgress = view.findViewById(R.id.internal_storage_progress);

        sdCardCard = view.findViewById(R.id.sd_card_card);
        sdCardTitle = view.findViewById(R.id.sd_card_title);
        sdCardInfo = view.findViewById(R.id.sd_card_info);
        sdCardPercentage = view.findViewById(R.id.sd_card_percentage);
        sdCardProgress = view.findViewById(R.id.sd_card_progress);

        // App Manager Views
        appManagerCard = view.findViewById(R.id.app_manager_card);
        tvAppmanSub = view.findViewById(R.id.tv_appman_sub);
        tvAppmanUserCount = view.findViewById(R.id.tv_appman_user_count);
        tvAppmanSystemCount = view.findViewById(R.id.tv_appman_system_count);
        tvAppmanSize = view.findViewById(R.id.tv_appman_size);
        tvAppmanUpdates = view.findViewById(R.id.tv_appman_updates);
        llMiniApps = view.findViewById(R.id.ll_mini_apps);

        mActivity = ((BaseActivity) getActivity());
        mIconHelper = new IconHelper(mActivity, MODE_GRID);
        ArrayList<CommonInfo> data = new ArrayList<>();
        if (null == mAdapter) {
            mAdapter = new HomeAdapter(getActivity(), data, mIconHelper);
            mAdapter.setOnItemClickListener(this);
        }
        setListShown(true);

        // Click Listeners for Storage Cards
        internalStorageCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AnalysisDetailFragment.showInternalStorage(getFragmentManager());
            }
        });
        sdCardCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (roots == null) roots = DocumentsApplication.getRootsCache(getActivity());
                RootInfo secondaryRoot = roots.getSecondaryRoot();
                if (secondaryRoot != null && mActivity instanceof DocumentsActivity) {
                    ((DocumentsActivity) mActivity).onRootPicked(secondaryRoot, mHomeRoot);
                }
            }
        });

        // Click Listener for App Manager Card â†’ Open new App Manager screen
        appManagerCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppManagerUserActivity.class);
                intent.putExtra("EXTRA_FILTER", "ALL");
                startActivity(intent);
            }
        });

        tvAppmanUserCount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppManagerUserActivity.class);
                intent.putExtra("EXTRA_FILTER", "USER");
                startActivity(intent);
            }
        });

        tvAppmanSystemCount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppManagerUserActivity.class);
                intent.putExtra("EXTRA_FILTER", "SYSTEM");
                startActivity(intent);
            }
        });

        tvAppmanUpdates.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppManagerUserActivity.class);
                intent.putExtra("EXTRA_FILTER", "UPDATES");
                startActivity(intent);
            }
        });

        // Initialize IAP and start connection
        iapManager = new com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IAPManager(getActivity());
        iapManager.startConnection();
    }

    @Override
    public void onResume() {
        super.onResume();
        showData();
        
        registerReceiver();
        if (getActivity() != null) {
            if (getActivity() instanceof DocumentsActivity) {
                DocumentsActivity activity = (DocumentsActivity) getActivity();
                activity.setAnalysisMode(false);
                // Force root back to Home if we are in HomeFragment
                if (roots == null) roots = DocumentsApplication.getRootsCache(activity);
                activity.getDisplayState().stack.root = roots.getHomeRoot();
                activity.updateActionBar();
            } else {
                getActivity().setTitle("Home");
            }
        }
    }

    @Override
    public void onPause() {
        unRegisterReceiver();
        super.onPause();
    }

    private void getMainData() {
        mHomeRoot = roots.getHomeRoot();
        mainData = new ArrayList<>();

        // Internal Storage
        final RootInfo primaryRoot = roots.getPrimaryRoot();
        if (primaryRoot != null) {
            internalStorageCard.setVisibility(View.VISIBLE);
            long totalBytes = primaryRoot.totalBytes;
            if (totalBytes > 0) {
                long availableBytes = primaryRoot.availableBytes;
                long usedBytes = totalBytes - availableBytes;
                int progress = (int) ((usedBytes * 100) / totalBytes);

                internalStorageTitle.setText("Internal Storage");
                internalStorageInfo.setText(
                        Formatter.formatFileSize(getActivity(), usedBytes) + " / " + 
                        Formatter.formatFileSize(getActivity(), totalBytes));
                internalStorageProgress.setProgress(progress);
                internalStoragePercentage.setText(progress + "%");
            }
        } else {
            internalStorageCard.setVisibility(View.GONE);
        }

        // SD Card
        final RootInfo secondaryRoot = roots.getSecondaryRoot();
        sdCardCard.setVisibility(View.VISIBLE);
        if (secondaryRoot != null) {
            long totalBytes = secondaryRoot.totalBytes;
            if (totalBytes > 0) {
                long availableBytes = secondaryRoot.availableBytes;
                long usedBytes = totalBytes - availableBytes;
                int progress = (int) ((usedBytes * 100) / totalBytes);

                sdCardTitle.setText(secondaryRoot.title);
                sdCardInfo.setText(
                        Formatter.formatFileSize(getActivity(), usedBytes) + " / " + 
                        Formatter.formatFileSize(getActivity(), totalBytes));
                sdCardProgress.setProgress(progress);
                sdCardPercentage.setText(progress + "%");
            }
        } else {
            sdCardTitle.setText("SD Card");
            sdCardInfo.setText("Not Found");
            sdCardProgress.setProgress(0);
            sdCardPercentage.setText("0%");
        }

        // Load App Manager Data
        new LoadAppManagerDataTask().executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    private class LoadAppManagerDataTask extends android.os.AsyncTask<Void, Void, Void> {
        private int userCount = 0;
        private int systemCount = 0;
        private long totalSize = 0;
        private int updatesCount = 0;
        private List<android.content.pm.ApplicationInfo> recentApps = new ArrayList<>();

        @Override
        protected Void doInBackground(Void... voids) {
            try {
                if (getActivity() == null) return null;
                android.content.pm.PackageManager pm = getActivity().getPackageManager();
                List<android.content.pm.PackageInfo> packages = pm.getInstalledPackages(android.content.pm.PackageManager.GET_META_DATA);
                
                for (android.content.pm.PackageInfo pack : packages) {
                    boolean isSystem = (pack.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
                    if (isSystem) {
                        systemCount++;
                    } else {
                        userCount++;
                        if (recentApps.size() < 10) {
                            recentApps.add(pack.applicationInfo);
                        }
                    }
                    
                    if (pack.lastUpdateTime > pack.firstInstallTime) {
                        updatesCount++;
                    }
                    
                    try {
                        File file = new File(pack.applicationInfo.sourceDir);
                        totalSize += file.length();
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP && pack.applicationInfo.splitSourceDirs != null) {
                            for (String split : pack.applicationInfo.splitSourceDirs) {
                                totalSize += new File(split).length();
                            }
                        }
                    } catch (Exception e) {}
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return null;
        }

        @Override
        protected void onPostExecute(Void aVoid) {
            if (getActivity() == null || !isAdded()) return;
            
            try {
                int totalApps = userCount + systemCount;
                String sizeStr = Formatter.formatFileSize(getActivity(), totalSize);
                tvAppmanSub.setText(totalApps + " apps installed Â· " + sizeStr + " used");
                
                tvAppmanUserCount.setText(String.valueOf(userCount));
                tvAppmanSystemCount.setText(String.valueOf(systemCount));
                tvAppmanSize.setText(sizeStr);
                tvAppmanUpdates.setText(String.valueOf(updatesCount));
                
                llMiniApps.removeAllViews();
                android.content.pm.PackageManager pm = getActivity().getPackageManager();
                LayoutInflater inflater = LayoutInflater.from(getActivity());
                
                int maxIcons = Math.min(5, recentApps.size());
                for (int i = 0; i < maxIcons; i++) {
                    View itemView = inflater.inflate(R.layout.item_mini_app, llMiniApps, false);
                    android.widget.ImageView icon = itemView.findViewById(R.id.iv_mini_app_icon);
                    TextView name = itemView.findViewById(R.id.tv_mini_app_name);
                    
                    final android.content.pm.ApplicationInfo app = recentApps.get(i);
                    icon.setImageDrawable(app.loadIcon(pm));
                    name.setText(app.loadLabel(pm));
                    
                    itemView.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppDetailsActivity.class);
                            intent.putExtra("package_name", app.packageName);
                            startActivity(intent);
                        }
                    });
                    
                    llMiniApps.addView(itemView);
                }
                
                if (userCount > 5) {
                    View moreView = inflater.inflate(R.layout.item_mini_app_more, llMiniApps, false);
                    TextView moreCount = moreView.findViewById(R.id.tv_mini_app_more_count);
                    moreCount.setText("+" + (userCount - 5));
                    
                    moreView.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            android.content.Intent intent = new android.content.Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AppManagerUserActivity.class);
                            intent.putExtra("EXTRA_FILTER", "USER");
                            startActivity(intent);
                        }
                    });
                    
                    llMiniApps.addView(moreView);
                }
            } catch (Exception e) {}
        }
    }

    private void getRecentsData() {
        final BaseActivity.State state = getDisplayState(this);
        mCallbacks = new LoaderManager.LoaderCallbacks<DirectoryResult>() {

            @Override
            public Loader<DirectoryResult> onCreateLoader(int id, Bundle args) {
                return new RecentLoader(getActivity(), roots, state);
            }

            @Override
            public void onLoadFinished(Loader<DirectoryResult> loader, DirectoryResult result) {
                if (!isAdded())
                    return;
                if (null != result.cursor && result.cursor.getCount() != 0) {
                    mAdapter.setRecentData(new LimitCursorWrapper(result.cursor, MAX_RECENT_COUNT));
                }
                setListShown(true);
            }

            @Override
            public void onLoaderReset(Loader<DirectoryResult> loader) {
                mAdapter.setRecentData(null);
                setListShown(true);
            }
        };
        LoaderManager.getInstance(getActivity()).restartLoader(mLoaderId, null, mCallbacks);
    }

    public void reloadData() {
        final Handler handler = new Handler();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                showData();
            }
        }, 500);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    @Override
    public void onItemClick(HomeAdapter.ViewHolder item, View view, int position) {
        try {
            switch (item.commonInfo.type) {
                case TYPE_MAIN:
                case TYPE_SHORTCUT:
                    if (null == item.commonInfo.rootInfo) {
                        return;
                    }
                    
                    if (item.commonInfo.rootInfo.rootId.equals("clean")) {
                        cleanRAM();
                    } else if (item.commonInfo.rootInfo.rootId.equals("more")) {
                        CategoryMoreFragment.show(getFragmentManager());
                    } else if (item.commonInfo.rootInfo.rootId.equals("videos_root")) {
                        Intent intent = new Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.VideosActivity.class);
                        startActivity(intent);
                    } else if (item.commonInfo.rootInfo.rootId.equals("images_root")) {
                        Intent intent = new Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.ImagesActivity.class);
                        startActivity(intent);
                    } else if (item.commonInfo.rootInfo.rootId.equals("audio_root")) {
                        Intent intent = new Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AudioActivity.class);
                        startActivity(intent);
                    } else if (item.commonInfo.rootInfo.rootId.equals("documents_root") || 
                               item.commonInfo.rootInfo.rootId.equals("documents") ||
                               item.commonInfo.rootInfo.title.toLowerCase().equals("documents")) {
                        Intent intent = new Intent(getActivity(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.FileDocumentsActivity.class);
                        startActivity(intent);
                    } else {
                        // Proper root ko open karein
                        DocumentsActivity activity = ((DocumentsActivity) getActivity());
                        if (activity != null) {
                            RootInfo rootToOpen = item.commonInfo.rootInfo;
                            activity.onRootPicked(rootToOpen, mHomeRoot);
                            
                            // Analytics (optional)
                            Bundle params = new Bundle();
                            params.putString("root_id", rootToOpen.rootId);
                            params.putString("root_title", rootToOpen.title);
                        }
                    }
                    break;
                    
                case TYPE_RECENT:
                    try {
                        final DocumentInfo documentInfo = ((HomeAdapter.GalleryViewHolder) item).getItem(position);
                        openDocument(documentInfo);
                    } catch (Exception ignore) {
                    }
                    break;
            }
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "Item Click Error", e);
        }
    }

    @Override
    public void onItemLongClick(HomeAdapter.ViewHolder item, View view, int position) {

    }

    @Override
    public void onItemViewClick(HomeAdapter.ViewHolder item, View view, int position) {
        switch (view.getId()) {
            case R.id.recents:
                DocumentsActivity activity = ((DocumentsActivity) getActivity());
                if (activity != null) {
                    activity.onRootPicked(roots.getRecentsRoot(), mHomeRoot);
                }
                break;
            case R.id.action:
                Bundle params = new Bundle();
                if (item.commonInfo.rootInfo.isAppProcess()) {
                    cleanRAM();
                } else {
                    Intent intent = new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
                    if (Utils.isIntentAvailable(getActivity(), intent)) {
                        getActivity().startActivity(intent);
                    } else {
                        Utils.showSnackBar(getActivity(), "Coming Soon!");
                    }
                }
                break;
        }
    }

    public void cleanRAM() {
        RootInfo processRoot = roots.getProcessRoot();
        if (processRoot != null) {
            new OperationTask(processRoot).execute();
        }
    }

    private class OperationTask extends AsyncTask<Void, Void, Boolean> {

        private Dialog progressDialog;
        private RootInfo root;
        private long currentAvailableBytes;

        public OperationTask(RootInfo root) {
            DialogBuilder builder = new DialogBuilder(getActivity());
            builder.setMessage("Cleaning up RAM...");
            builder.setIndeterminate(true);
            progressDialog = builder.create();
            this.root = root;
            currentAvailableBytes = root.availableBytes;
        }

        @Override
        protected void onPreExecute() {
            progressDialog.show();
            super.onPreExecute();
        }

        @Override
        protected Boolean doInBackground(Void... params) {
            boolean result = false;
            cleanupMemory(getActivity());
            return result;
        }

        @Override
        protected void onPostExecute(Boolean result) {
            super.onPostExecute(result);
            if (!Utils.isActivityAlive(getActivity())) {
                return;
            }
            AppsProvider.notifyDocumentsChanged(getActivity(), root.rootId);
            AppsProvider.notifyRootsChanged(getActivity());
            RootsCache.updateRoots(getActivity(), AppsProvider.AUTHORITY);
            roots = DocumentsApplication.getRootsCache(getActivity());
            final Handler handler = new Handler();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (currentAvailableBytes != 0) {
                        long availableBytes = processRoot.availableBytes - currentAvailableBytes;
                        String summaryText = availableBytes <= 0 ? "Already cleaned up!" :
                                getActivity().getString(R.string.root_available_bytes,
                                        Formatter.formatFileSize(getActivity(), availableBytes));
                        Utils.showSnackBar(getActivity(), summaryText);
                    }
                    progressDialog.dismiss();
                }
            }, 500);
        }
    }

    private static BaseActivity.State getDisplayState(Fragment fragment) {
        return ((BaseActivity) fragment.getActivity()).getDisplayState();
    }

    public void cleanupMemory(Context context) {
        ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        List<ActivityManager.RunningAppProcessInfo> runningProcessesList = getRunningAppProcessInfo(context);
        for (ActivityManager.RunningAppProcessInfo processInfo : runningProcessesList) {
            try {
                activityManager.killBackgroundProcesses(processInfo.processName);
            } catch (Exception e) {
            }
        }
    }

    private void openDocument(DocumentInfo doc) {
        ((BaseActivity) getActivity()).onDocumentPicked(doc);
        Bundle params = new Bundle();
        String type = IconUtils.getTypeNameFromMimeType(doc.mimeType);
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        setListAdapter(mAdapter);

        final GridLayoutManager layoutManager = (GridLayoutManager) getListView().getLayoutManager();
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                switch (mAdapter.getItemViewType(position)) {
                    case HomeAdapter.TYPE_SHORTCUT:
                        return 1; // Har shortcut item 1 column lega

                    case HomeAdapter.TYPE_MAIN:
                    case HomeAdapter.TYPE_RECENT:
                    default:
                        return 3; // Baaki sab poori width lenge
                }
            }
        });
    }

    @SuppressLint("NewApi")
    private void registerReceiver() {
        getActivity().registerReceiver(broadcastReceiver, new IntentFilter(ROOTS_CHANGED), RECEIVER_EXPORTED);
    }

    private void unRegisterReceiver() {
        if (null != broadcastReceiver) {
            getActivity().unregisterReceiver(broadcastReceiver);
        }
    }

    private BroadcastReceiver broadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            showData();
        }
    };

    /**
     * Background task jo har category ka size calculate karega
     */
    @SuppressLint("StaticFieldLeak")
    private class LoadCategorySizesTask extends AsyncTask<Void, Void, ArrayList<CommonInfo>> {

        private final Context mContext;

        LoadCategorySizesTask(Context context) {
            this.mContext = context;
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            if (sCachedShortcutsData == null || sCachedShortcutsData.isEmpty()) {
                setListShown(false);
            }
        }

        @Override
        protected ArrayList<CommonInfo> doInBackground(Void... voids) {
            ArrayList<CommonInfo> calculatedShortcuts = new ArrayList<>();
            if (mContext == null || roots == null) return calculatedShortcuts;

            try {
                // Optimized single query for all media categories
                long downloadsSize = 0, videoSize = 0, audioSize = 0, imageSize = 0, documentsSize = 0, archivesSize = 0;
                
                Uri externalUri = MediaStore.Files.getContentUri("external");
                String[] projection = {
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.MIME_TYPE,
                    MediaStore.Files.FileColumns.DATA
                };
                
                Cursor cursor = mContext.getContentResolver().query(externalUri, projection, null, null, null);
                if (cursor != null) {
                    int sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE);
                    int mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE);
                    int dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA);
                    
                    String downloadPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).getAbsolutePath();
                    
                    while (cursor.moveToNext()) {
                        long size = cursor.getLong(sizeIdx);
                        String mime = cursor.getString(mimeIdx);
                        String path = cursor.getString(dataIdx);
                        
                        if (size <= 0) continue;
                        
                        if (path != null && path.startsWith(downloadPath)) {
                            downloadsSize += size;
                        }
                        
                        if (mime != null) {
                            if (mime.startsWith("video/")) videoSize += size;
                            else if (mime.startsWith("audio/")) audioSize += size;
                            else if (mime.startsWith("image/")) imageSize += size;
                            else if (isDocumentMimeType(mime)) documentsSize += size;
                            else if (isArchiveMimeType(mime)) archivesSize += size;
                        }
                    }
                    cursor.close();
                }

                // 1. Analysis
                RootInfo internalRoot = roots.getPrimaryRoot();
                if (internalRoot != null) {
                    RootInfo analysisRoot = copyRootInfo(internalRoot);
                    analysisRoot.title = "Analysis";
                    calculatedShortcuts.add(CommonInfo.from(analysisRoot, TYPE_SHORTCUT));
                }

                // 2. Downloads
                RootInfo downloadsRoot = roots.getDownloadRoot();
                if (downloadsRoot != null) {
                    downloadsRoot = copyRootInfo(downloadsRoot);
                    downloadsRoot.title = "Downloads";
                    downloadsRoot.totalBytes = downloadsSize;
                    calculatedShortcuts.add(CommonInfo.from(downloadsRoot, TYPE_SHORTCUT));
                }

                // 3. Videos
                RootInfo videosRoot = roots.getRootInfo("videos_root", MediaDocumentsProvider.AUTHORITY);
                if (videosRoot != null) {
                    videosRoot = copyRootInfo(videosRoot);
                    videosRoot.title = "Video";
                    videosRoot.totalBytes = videoSize;
                    calculatedShortcuts.add(CommonInfo.from(videosRoot, TYPE_SHORTCUT));
                }

                // 4. Audio
                RootInfo audioRoot = roots.getRootInfo("audio_root", MediaDocumentsProvider.AUTHORITY);
                if (audioRoot != null) {
                    audioRoot = copyRootInfo(audioRoot);
                    audioRoot.title = "Audio";
                    audioRoot.totalBytes = audioSize;
                    calculatedShortcuts.add(CommonInfo.from(audioRoot, TYPE_SHORTCUT));
                }

                // 5. Images
                RootInfo imagesRoot = roots.getRootInfo("images_root", MediaDocumentsProvider.AUTHORITY);
                if (imagesRoot != null) {
                    imagesRoot = copyRootInfo(imagesRoot);
                    imagesRoot.title = "Images";
                    imagesRoot.totalBytes = imageSize;
                    calculatedShortcuts.add(CommonInfo.from(imagesRoot, TYPE_SHORTCUT));
                }

                // 6. Apps
                RootInfo appsRoot = roots.getAppRoot();
                if (appsRoot != null) {
                    appsRoot = copyRootInfo(appsRoot);
                    appsRoot.title = "Apps";
                    appsRoot.totalBytes = getAppsSize();
                    calculatedShortcuts.add(CommonInfo.from(appsRoot, TYPE_SHORTCUT));
                }

                // 7. Documents
                RootInfo documentsRoot = roots.getRootInfo("document_root", NonMediaDocumentsProvider.AUTHORITY);
                if (documentsRoot != null) {
                    documentsRoot = copyRootInfo(documentsRoot);
                    documentsRoot.title = "Documents";
                    documentsRoot.totalBytes = documentsSize;
                    calculatedShortcuts.add(CommonInfo.from(documentsRoot, TYPE_SHORTCUT));
                }

                // 8. Archives
                RootInfo archivesRoot = roots.getRootInfo("archive_root", NonMediaDocumentsProvider.AUTHORITY);
                if (archivesRoot != null) {
                    archivesRoot = copyRootInfo(archivesRoot);
                    archivesRoot.title = "Archives";
                    archivesRoot.totalBytes = archivesSize;
                    calculatedShortcuts.add(CommonInfo.from(archivesRoot, TYPE_SHORTCUT));
                }

                // 9. More
                RootInfo moreRoot = new RootInfo();
                moreRoot.rootId = "more";
                moreRoot.title = "More";
                calculatedShortcuts.add(CommonInfo.from(moreRoot, TYPE_SHORTCUT));

            } catch (Exception e) {
                e.printStackTrace();
            }

            return calculatedShortcuts;
        }

        private boolean isDocumentMimeType(String mime) {
            if (mime == null) return false;
            return mime.contains("pdf") || mime.contains("word") || mime.contains("excel") || 
                   mime.contains("powerpoint") || mime.contains("text/plain") || 
                   mime.contains("rtf") || mime.contains("opendocument");
        }

        private boolean isArchiveMimeType(String mime) {
            if (mime == null) return false;
            return mime.contains("zip") || mime.contains("rar") || mime.contains("tar") || 
                   mime.contains("7z") || mime.contains("gzip") || mime.contains("archive");
        }

        @Override
        protected void onPostExecute(ArrayList<CommonInfo> result) {
            super.onPostExecute(result);
            if (!Utils.isActivityAlive(getActivity())) return;

            sCachedShortcutsData = result;
            shortcutsData = result;

            // Adapter ko data dein
            ArrayList<CommonInfo> data = new ArrayList<>();
            // data.addAll(mainData);
            data.addAll(shortcutsData);
            
            mAdapter.setData(data);

            // Recent media load karein
            if (SettingsActivity.getDisplayRecentMedia()) {
                getRecentsData();
            } else {
                mAdapter.setRecentData(null);
                setListShown(true);
            }
        }

        /**
         * MediaStore se category ka size calculate karta hai
         */
        private long getCategorySize(Uri uri) {
            long totalSize = 0;
            String[] projection = {MediaStore.MediaColumns.SIZE};
            Cursor cursor = null;
            
            try {
                cursor = mContext.getContentResolver().query(
                    uri, 
                    projection, 
                    null, 
                    null, 
                    null
                );
                
                if (cursor != null) {
                    int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
                    while (cursor.moveToNext()) {
                        long size = cursor.getLong(sizeColumn);
                        if (size > 0) {
                            totalSize += size;
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
            
            return totalSize;
        }

        private long getAppsSize() {
             long totalSize = 0;
             android.content.pm.PackageManager pm = mContext.getPackageManager();
             java.util.List<android.content.pm.ApplicationInfo> installedApplications = pm.getInstalledApplications(0);
             
             for (android.content.pm.ApplicationInfo appInfo : installedApplications) {
                 // Include only User Apps and Updated System Apps
                 if ((appInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 ||
                     (appInfo.flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                     File file = new File(appInfo.sourceDir);
                     totalSize += file.length();
                     
                     // Also check for split APKs if available (Android 5.0+)
                     if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                         if (appInfo.splitSourceDirs != null) {
                             for (String splitPath : appInfo.splitSourceDirs) {
                                  File splitFile = new File(splitPath);
                                  totalSize += splitFile.length();
                             }
                         }
                     }
                 }
             }
             return totalSize;
        }

        /**
         * Folder ka size recursively calculate karta hai
         */
        private long getFolderSize(File directory) {
            long size = 0;
            
            if (directory.exists() && directory.isDirectory()) {
                File[] files = directory.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile()) {
                            size += file.length();
                        } else if (file.isDirectory()) {
                            size += getFolderSize(file);
                        }
                    }
                }
            }
            
            return size;
        }
    }

    public void showData() {
        if (!Utils.isActivityAlive(getActivity())) {
            return;
        }
        roots = DocumentsApplication.getRootsCache(getActivity());
        if (null == roots) {
            return;
        }
        mIconHelper.setThumbnailsEnabled(mActivity.getDisplayState().showThumbnail);

        // Storage Cards ka data set karein
        getMainData();

        // Use cached data for immediate display if available
        if (sCachedShortcutsData != null && !sCachedShortcutsData.isEmpty()) {
            mAdapter.setData(sCachedShortcutsData);
            setListShown(true);
        }

        // Background task shuru karein jo sizes calculate karega
        new LoadCategorySizesTask(getActivity()).execute();
    }
    private static RootInfo copyRootInfo(RootInfo root) {
        android.os.Parcel parcel = android.os.Parcel.obtain();
        root.writeToParcel(parcel, 0);
        parcel.setDataPosition(0);
        RootInfo copy = RootInfo.CREATOR.createFromParcel(parcel);
        parcel.recycle();
        return copy;
    }
}

