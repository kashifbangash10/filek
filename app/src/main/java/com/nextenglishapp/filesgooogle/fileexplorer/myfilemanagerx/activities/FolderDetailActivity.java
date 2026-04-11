package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.content.SharedPreferences;
import android.content.Intent;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.AboutActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.DocumentsActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.SplashActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.setting.SettingsActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.VideoGridAdapter;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FolderDetailActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private VideoGridAdapter adapter;
    private List<DocumentInfo> videoList = new ArrayList<>();
    private String folderPath;
    private boolean isGridView = true;
    private View toolbarContent;
    private SearchView searchView;
    private static final String PREFS_NAME = "VideoPrefs";
    private static final String KEY_IS_GRID = "isGridView";
    private ActionMode actionMode;
    private View selectionBar;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.parseColor("#0288D1"));
        setContentView(R.layout.activity_folder_detail);

        folderPath = getIntent().getStringExtra("folder_path");
        String folderName = getIntent().getStringExtra("folder_name");

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        TextView title = findViewById(R.id.toolbar_title);
        if (title != null) {
            title.setText(folderName);
        }

        recyclerView = findViewById(R.id.recycler_view);
        selectionBar = findViewById(R.id.selection_actions);
        
        loadPrefs();

        if (isGridView) {
            recyclerView.setLayoutManager(new GridLayoutManager(this, 3));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(this));
        }

        adapter = new VideoGridAdapter(this, videoList);
        adapter.setGridView(isGridView);
        
        adapter.setOnItemClickListener(position -> {
            if (actionMode != null) {
                toggleSelection(position);
            } else {
                DocumentInfo video = videoList.get(position);
                Intent intent = new Intent(this, VideoPlayerActivity.class);
                intent.putExtra("video_path", video.path);
                intent.putExtra("video_title", video.displayName);
                startActivity(intent);
            }
        });

        adapter.setOnItemLongClickListener(position -> {
            if (actionMode == null) {
                actionMode = startSupportActionMode(actionModeCallback);
            }
            toggleSelection(position);
        });

        recyclerView.setAdapter(adapter);

        toolbarContent = findViewById(R.id.toolbar_content);
        searchView = findViewById(R.id.search_view);
        findViewById(R.id.menu_search).setOnClickListener(v -> showSearch());
        findViewById(R.id.menu_grid_list).setOnClickListener(v -> toggleGridList());
        findViewById(R.id.menu_more).setOnClickListener(v -> showMoreMenu(v));
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        
        BottomNavigationView bottomNavigation = findViewById(R.id.bottom_navigation);
        bottomNavigation.setSelectedItemId(R.id.nav_home);
        bottomNavigation.setOnNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                finishAffinity();
                startActivity(new Intent(this, SplashActivity.class));
                return true;
            } else if (id == R.id.nav_files) {
                finish();
                return true;
            }
            return true;
        });

        setupSearch();
        updateLayoutIcon();
        loadVideosInFolder();
    }

    private void toggleSelection(int position) {
        adapter.toggleSelection(position);
        int count = adapter.getSelectedCount();
        if (count == 0) {
            actionMode.finish();
        } else {
            actionMode.setTitle(count + " Selected");
            actionMode.invalidate();
        }
    }

    private ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            mode.getMenuInflater().inflate(R.menu.menu_analysis_selection, menu);
            adapter.setSelectionMode(true);
            setSelectionModeUI(true);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            setupBottomBar(mode);
            updateSelectAllIconState(mode);
            return true;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            if (item.getItemId() == R.id.action_select_all) {
                if (adapter.getSelectedCount() == adapter.getItemCount()) {
                    adapter.clearSelection();
                } else {
                    adapter.selectAll();
                }
                int count = adapter.getSelectedCount();
                if (count == 0) mode.finish();
                else {
                    mode.setTitle(count + " Selected");
                    updateSelectAllIconState(mode);
                }
                return true;
            }
            return false;
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {
            adapter.clearSelection();
            actionMode = null;
            setSelectionModeUI(false);
        }
    };

    private void setSelectionModeUI(boolean active) {
        BottomNavigationView bn = findViewById(R.id.bottom_navigation);
        if (bn != null) bn.setVisibility(active ? View.GONE : View.VISIBLE);
        if (selectionBar != null) selectionBar.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private void updateSelectAllIconState(ActionMode mode) {
        MenuItem selectAll = mode.getMenu().findItem(R.id.action_select_all);
        if (selectAll != null && selectAll.getIcon() != null) {
            if (adapter.getSelectedCount() == adapter.getItemCount()) selectAll.getIcon().setAlpha(255);
            else selectAll.getIcon().setAlpha(130);
        }
    }

    private void setupBottomBar(ActionMode mode) {
        if (selectionBar == null) return;
        View copy = selectionBar.findViewById(R.id.action_copy);
        View move = selectionBar.findViewById(R.id.action_move);
        View rename = selectionBar.findViewById(R.id.action_rename);
        View delete = selectionBar.findViewById(R.id.action_delete);
        View more = selectionBar.findViewById(R.id.action_more);

        View.OnClickListener listener = v -> {
            int id = v.getId();
            ArrayList<String> paths = new ArrayList<>();
            for (DocumentInfo doc : adapter.getSelectedItems()) paths.add(doc.path);

            if (id == R.id.action_delete) {
                deleteSelectedVideos();
                mode.finish();
            } else if (id == R.id.action_rename) {
                if (adapter.getSelectedCount() == 1) showRenameDialog(adapter.getSelectedItems().get(0));
                else Toast.makeText(this, "Select only one video", Toast.LENGTH_SHORT).show();
            } else if (id == R.id.action_copy) {
                CopyMoveBottomSheet.newInstance(paths, false).show(getSupportFragmentManager(), "copy");
                mode.finish();
            } else if (id == R.id.action_move) {
                CopyMoveBottomSheet.newInstance(paths, true).show(getSupportFragmentManager(), "move");
                mode.finish();
            } else if (id == R.id.action_more) {
                showMoreOptions(v);
            }
        };

        copy.setOnClickListener(listener);
        move.setOnClickListener(listener);
        rename.setOnClickListener(listener);
        delete.setOnClickListener(listener);
        more.setOnClickListener(listener);
        
        rename.setAlpha(adapter.getSelectedCount() == 1 ? 1.0f : 0.5f);
        rename.setEnabled(adapter.getSelectedCount() == 1);
    }

    private void deleteSelectedVideos() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        new AlertDialog.Builder(this)
            .setTitle("Delete " + selected.size() + " video(s)?")
            .setMessage("Are you sure you want to delete these videos?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (DocumentInfo video : selected) {
                    File file = new File(video.path);
                    if (FileUtils.deleteFile(file)) {
                        FileUtils.removeMediaStore(this, file);
                    }
                }
                loadVideosInFolder();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(DocumentInfo video) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(video.displayName);
        new AlertDialog.Builder(this)
            .setTitle("Rename Video").setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File oldFile = new File(video.path);
                    File newFile = new File(oldFile.getParent(), newName);
                    if (oldFile.renameTo(newFile)) {
                        FileUtils.updateMediaStore(this, newFile.getAbsolutePath());
                        FileUtils.removeMediaStore(this, oldFile);
                        loadVideosInFolder();
                    }
                }
            }).setNegativeButton("Cancel", null).show();
    }

    private void showMoreOptions(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenu().add("Share");
        popup.getMenu().add("Details");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getTitle().equals("Share")) shareSelectedVideos();
            else if (item.getTitle().equals("Details")) showDetailsDialog();
            if (actionMode != null) actionMode.finish();
            return true;
        });
        popup.show();
    }

    private void shareSelectedVideos() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        ArrayList<Uri> uris = new ArrayList<>();
        for (DocumentInfo video : selected) uris.add(video.derivedUri);
        Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
        intent.setType("video/*");
        intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        startActivity(Intent.createChooser(intent, "Share Videos"));
    }

    private void showDetailsDialog() {
        if (adapter.getSelectedCount() != 1) return;
        DocumentInfo video = adapter.getSelectedItems().get(0);
        String details = "Name: " + video.displayName + "\n" + "Path: " + video.path + "\n" + "Size: " + android.text.format.Formatter.formatFileSize(this, video.size);
        new AlertDialog.Builder(this).setTitle("Video Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void loadPrefs() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        isGridView = prefs.getBoolean(KEY_IS_GRID, true);
    }

    private void showSearch() {
        toolbarContent.setVisibility(View.GONE);
        searchView.setVisibility(View.VISIBLE);
        searchView.setIconified(false);
    }

    private void setupSearch() {
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) { return false; }
            @Override
            public boolean onQueryTextChange(String newText) {
                if (adapter != null) adapter.getFilter().filter(newText);
                return true;
            }
        });

        searchView.setOnCloseListener(() -> {
            toolbarContent.setVisibility(View.VISIBLE);
            searchView.setVisibility(View.GONE);
            return false;
        });
    }

    private void toggleGridList() {
        isGridView = !isGridView;
        updateLayoutIcon();
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        editor.putBoolean(KEY_IS_GRID, isGridView);
        editor.apply();

        if (isGridView) recyclerView.setLayoutManager(new GridLayoutManager(this, 3));
        else recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter.setGridView(isGridView);
        recyclerView.setAdapter(adapter);
    }

    private void updateLayoutIcon() {
        ImageView gridListIcon = findViewById(R.id.menu_grid_list);
        if (gridListIcon != null) {
            gridListIcon.setImageResource(isGridView ? R.drawable.ic_menu_view_list : R.drawable.ic_menu_view_grid);
        }
    }

    private void showMoreMenu(View v) {
        ContextThemeWrapper wrapper = new ContextThemeWrapper(this, R.style.CustomPopupMenuDark);
        PopupMenu popup = new PopupMenu(wrapper, v);
        popup.getMenu().add("Sort by");
        popup.getMenu().add("Settings");
        popup.getMenu().add("About");
        popup.getMenu().add("Exit");

        popup.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            switch (title) {
                case "Sort by": showSortMenu(v); break;
                case "Settings": startActivity(new Intent(this, SettingsActivity.class)); break;
                case "About": startActivity(new Intent(this, AboutActivity.class)); break;
                case "Exit": finishAffinity(); break;
            }
            return true;
        });
        popup.show();
    }

    private void showSortMenu(View v) {
        ContextThemeWrapper wrapper = new ContextThemeWrapper(this, R.style.CustomPopupMenuDark);
        PopupMenu sortPopup = new PopupMenu(wrapper, v);
        sortPopup.getMenu().add("Name (A-Z)");
        sortPopup.getMenu().add("Date (Newest)");
        sortPopup.getMenu().add("Size (Largest)");

        sortPopup.setOnMenuItemClickListener(item -> {
            Toast.makeText(this, "Sorting by: " + item.getTitle(), Toast.LENGTH_SHORT).show();
            return true;
        });
        sortPopup.show();
    }

    private void loadVideosInFolder() {
        videoList.clear();
        if (folderPath == null) return;
        ContentResolver contentResolver = getContentResolver();
        Uri videoUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = { MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DATA, MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_MODIFIED, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.MIME_TYPE };
        String selection = MediaStore.Video.Media.DATA + " LIKE ?";
        String[] selectionArgs = new String[] { folderPath + "/%" };
        Cursor cursor = contentResolver.query(videoUri, projection, selection, selectionArgs, MediaStore.Video.Media.DATE_MODIFIED + " DESC");
        if (cursor != null && cursor.moveToFirst()) {
            do {
                DocumentInfo doc = new DocumentInfo();
                doc.documentId = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID));
                doc.displayName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME));
                doc.path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA));
                doc.size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE));
                doc.lastModified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)) * 1000;
                doc.mimeType = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE));
                doc.summary = formatDuration(cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)));
                doc.derivedUri = Uri.withAppendedPath(videoUri, doc.documentId);
                videoList.add(doc);
            } while (cursor.moveToNext());
            cursor.close();
        }
        adapter.updateList(videoList);
    }

    private String formatDuration(long duration) {
        long seconds = duration / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
    @Override
    public void onBackPressed() {
        if (actionMode != null) {
            actionMode.finish();
        } else {
            super.onBackPressed();
        }
    }
}

