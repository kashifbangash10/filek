package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class FilePickerActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private FilesAdapter adapter;
    private List<File> fileList = new ArrayList<>();
    private File currentFolder;
    private TextView tvBreadcrumb;
    private View btnPaste, btnCancel, progressContainer;
    private ProgressBar pbCircular;
    private TextView tvProgressPercent;
    
    private ArrayList<String> sourceFilePaths;
    private boolean isMoveMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_picker);

        sourceFilePaths = getIntent().getStringArrayListExtra("source_paths");
        isMoveMode = getIntent().getBooleanExtra("is_move", false);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_arrow_back);
            getSupportActionBar().setTitle(isMoveMode ? "Move to" : "Paste to");
        }

        tvBreadcrumb = findViewById(R.id.tv_breadcrumb);
        btnPaste = findViewById(R.id.btn_paste);
        btnCancel = findViewById(R.id.btn_cancel_operation);
        View btnCreate = findViewById(R.id.btn_create_folder);
        progressContainer = findViewById(R.id.progress_container);
        pbCircular = findViewById(R.id.pb_circular);
        tvProgressPercent = findViewById(R.id.tv_progress_percent);

        recyclerView = findViewById(R.id.recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FilesAdapter(this, fileList, file -> navigateTo(file));
        recyclerView.setAdapter(adapter);

        currentFolder = Environment.getExternalStorageDirectory();
        loadFiles();

        btnPaste.setOnClickListener(v -> startOperation());
        btnCancel.setOnClickListener(v -> finish());
        btnCreate.setOnClickListener(v -> createNewFolder());
    }

    private void createNewFolder() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Folder name");
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Create New Folder")
            .setView(input)
            .setPositiveButton("Create", (dialog, which) -> {
                String name = input.getText().toString().trim();
                if (!name.isEmpty()) {
                    File newFolder = new File(currentFolder, name);
                    if (newFolder.exists()) {
                        Toast.makeText(this, "Folder already exists", Toast.LENGTH_SHORT).show();
                    } else if (newFolder.mkdirs()) {
                        Toast.makeText(this, "Folder created", Toast.LENGTH_SHORT).show();
                        loadFiles();
                    } else {
                        Toast.makeText(this, "Failed to create folder", Toast.LENGTH_SHORT).show();
                    }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void navigateTo(File folder) {
        currentFolder = folder;
        loadFiles();
    }

    private void loadFiles() {
        fileList.clear();
        File[] files = currentFolder.listFiles(f -> f.isDirectory() && !f.isHidden());
        if (files != null) {
            fileList.addAll(Arrays.asList(files));
            Collections.sort(fileList, (f1, f2) -> f1.getName().compareToIgnoreCase(f2.getName()));
        }
        
        String path = currentFolder.getAbsolutePath();
        String internalPrefix = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (path.equals(internalPrefix)) {
            tvBreadcrumb.setText("Home > Internal storage");
        } else {
            tvBreadcrumb.setText("Home > Internal storage > " + currentFolder.getName());
        }
        
        updateStorageUsage();
        adapter.notifyDataSetChanged();
    }

    private void updateStorageUsage() {
        try {
            android.os.StatFs stat = new android.os.StatFs(Environment.getExternalStorageDirectory().getPath());
            long total = stat.getBlockCountLong() * stat.getBlockSizeLong();
            long available = stat.getAvailableBlocksLong() * stat.getBlockSizeLong();
            long used = total - available;
            int percent = (total > 0) ? (int) ((used * 100) / total) : 0;
            
            pbCircular.setProgress(percent);
            tvProgressPercent.setText(percent + "% >");
            progressContainer.setVisibility(View.VISIBLE);
        } catch (Exception e) {}
    }

    private void startOperation() {
        if (sourceFilePaths == null || sourceFilePaths.isEmpty()) return;
        
        progressContainer.setVisibility(View.VISIBLE);
        btnPaste.setEnabled(false);
        btnCancel.setEnabled(false);

        new Thread(() -> {
            for (int i = 0; i < sourceFilePaths.size(); i++) {
                File src = new File(sourceFilePaths.get(i));
                File dest = new File(currentFolder, src.getName());
                
                final int progress = (int) (((float) (i + 1) / sourceFilePaths.size()) * 100);
                
                runOnUiThread(() -> {
                    pbCircular.setProgress(progress);
                    tvProgressPercent.setText(progress + "% >");
                });

                try {
                    if (isMoveMode) {
                        if (src.renameTo(dest)) {
                            FileUtils.removeMediaStore(this, src);
                            FileUtils.updateMediaStore(this, dest.getAbsolutePath());
                        } else {
                            copyRecursive(src, dest);
                            deleteRecursive(src);
                        }
                    } else {
                        copyRecursive(src, dest);
                    }
                } catch (IOException e) {
                    runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            }

            runOnUiThread(() -> {
                Toast.makeText(this, (isMoveMode ? "Moved" : "Copied") + " successfully", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            });
        }).start();
    }

    private void copyFile(File source, File dest) throws java.io.IOException {
        try (java.nio.channels.FileChannel sourceChannel = new java.io.FileInputStream(source).getChannel();
             java.nio.channels.FileChannel destChannel = new java.io.FileOutputStream(dest).getChannel()) {
            destChannel.transferFrom(sourceChannel, 0, sourceChannel.size());
        }
    }

    private void copyRecursive(File source, File dest) throws java.io.IOException {
        if (source.isDirectory()) {
            if (!dest.exists()) dest.mkdirs();
            String[] children = source.list();
            if (children != null) {
                for (String child : children) {
                    copyRecursive(new File(source, child), new File(dest, child));
                }
            }
        } else {
            copyFile(source, dest);
            FileUtils.updateMediaStore(this, dest.getAbsolutePath());
        }
    }

    private void deleteRecursive(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        if (file.delete()) {
            FileUtils.removeMediaStore(this, file);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        File internalRoot = Environment.getExternalStorageDirectory();
        if (currentFolder.equals(internalRoot)) {
            super.onBackPressed();
        } else {
            navigateTo(currentFolder.getParentFile());
        }
    }

    private static class FilesAdapter extends RecyclerView.Adapter<FilesAdapter.ViewHolder> {
        private List<File> files;
        private Context context;
        private OnFolderClickListener listener;

        public interface OnFolderClickListener { void onClick(File folder); }

        public FilesAdapter(Context context, List<File> files, OnFolderClickListener listener) {
            this.context = context;
            this.files = files;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_file_picker_row, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            File f = files.get(position);
            String name = f.getName();
            holder.tvName.setText(name);
            
            String date = android.text.format.DateFormat.format("dd/MM/yyyy", f.lastModified()).toString();
            File[] contents = f.listFiles();
            int count = (contents != null) ? contents.length : 0;
            String countStr = (count == 1) ? "1 item" : count + " items";
            
            holder.tvSubtitle.setText(countStr + " | " + date);
            
            holder.ivIcon.setImageResource(R.drawable.ic_root_folder);
            holder.ivIcon.setColorFilter(0xFF4285F4, android.graphics.PorterDuff.Mode.SRC_IN);
            
            String lower = name.toLowerCase();
            boolean isPinned = lower.equals("dcim") || lower.equals("documents") || lower.equals("download") || lower.equals("pictures");
            holder.ivPin.setVisibility(isPinned ? View.VISIBLE : View.GONE);
            
            holder.itemView.setOnClickListener(v -> listener.onClick(f));
        }

        @Override
        public int getItemCount() { return files.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvSubtitle;
            ImageView ivIcon, ivPin;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvSubtitle = itemView.findViewById(R.id.tv_subtitle);
                ivIcon = itemView.findViewById(R.id.iv_thumbnail);
                ivPin = itemView.findViewById(R.id.iv_pin);
            }
        }
    }
}

