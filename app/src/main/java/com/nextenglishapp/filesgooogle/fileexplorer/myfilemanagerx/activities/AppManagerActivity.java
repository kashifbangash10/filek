package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class AppManagerActivity extends AppCompatActivity {

    private RecyclerView rvApps;
    private AppManagerAdapter adapter;
    private List<PackageInfo> allUserApps = new ArrayList<>();
    private List<PackageInfo> filteredApps = new ArrayList<>();
    private EditText etSearch;
    private TextView tvQueriedApps, tvInternalStorage, tvExternalStorage;
    private ProgressBar pbQueriedApps, pbInternalStorage, pbExternalStorage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(androidx.core.content.ContextCompat.getColor(this, R.color.primaryDarkColor));
        }
        setContentView(R.layout.activity_app_manager);

        Toolbar toolbar = findViewById(R.id.toolbar_app_manager);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("App Manager # USER");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rvApps = findViewById(R.id.rv_apps);
        rvApps.setLayoutManager(new LinearLayoutManager(this));
        
        adapter = new AppManagerAdapter(filteredApps, getPackageManager());
        rvApps.setAdapter(adapter);

        etSearch = findViewById(R.id.et_search);
        tvQueriedApps = findViewById(R.id.tv_queried_apps_count);
        tvInternalStorage = findViewById(R.id.tv_internal_storage_val);
        tvExternalStorage = findViewById(R.id.tv_external_storage_val);
        
        pbQueriedApps = findViewById(R.id.pb_queried_apps);
        pbInternalStorage = findViewById(R.id.pb_internal_storage);
        pbExternalStorage = findViewById(R.id.pb_external_storage);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Load apps
        new LoadAppsTask().executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    private void filterApps(String query) {
        filteredApps.clear();
        String q = query.toLowerCase();
        for (PackageInfo pack : allUserApps) {
            String label = getPackageManager().getApplicationLabel(pack.applicationInfo).toString().toLowerCase();
            if (label.contains(q)) {
                filteredApps.add(pack);
            }
        }
        adapter.updateList(filteredApps);
        updateQueriedStats();
    }

    private void updateQueriedStats() {
        int queried = filteredApps.size();
        int total = allUserApps.size();
        tvQueriedApps.setText(queried + "/" + total);
        if (total > 0) {
            pbQueriedApps.setProgress((int) ((queried * 100f) / total));
        } else {
            pbQueriedApps.setProgress(0);
        }
    }

    private class LoadAppsTask extends AsyncTask<Void, Void, Void> {
        private long totalStorageBytes = 0;
        private long freeStorageBytes = 0;

        @Override
        protected Void doInBackground(Void... voids) {
            PackageManager pm = getPackageManager();
            List<PackageInfo> packages = pm.getInstalledPackages(PackageManager.GET_META_DATA);
            allUserApps.clear();

            for (PackageInfo pack : packages) {
                if ((pack.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                    allUserApps.add(pack);
                }
            }

            Collections.sort(allUserApps, new Comparator<PackageInfo>() {
                @Override
                public int compare(PackageInfo o1, PackageInfo o2) {
                    String n1 = pm.getApplicationLabel(o1.applicationInfo).toString().toLowerCase();
                    String n2 = pm.getApplicationLabel(o2.applicationInfo).toString().toLowerCase();
                    return n1.compareTo(n2);
                }
            });

            // Storage stats
            try {
                File path = android.os.Environment.getDataDirectory();
                totalStorageBytes = path.getTotalSpace();
                freeStorageBytes = path.getUsableSpace();
            } catch (Exception e){}

            return null;
        }

        @Override
        protected void onPostExecute(Void aVoid) {
            filteredApps.addAll(allUserApps);
            adapter.updateList(filteredApps);
            updateQueriedStats();

            long usedStorage = totalStorageBytes - freeStorageBytes;
            if (totalStorageBytes > 0) {
                pbInternalStorage.setProgress((int)((usedStorage * 100f) / totalStorageBytes));
            }
            tvInternalStorage.setText(Formatter.formatFileSize(AppManagerActivity.this, usedStorage) + "/" + 
                                      Formatter.formatFileSize(AppManagerActivity.this, totalStorageBytes));
                                      
            // External storage (mock if not present)
            pbExternalStorage.setProgress(0);
            tvExternalStorage.setText("0 B/0 B");
        }
    }
}

