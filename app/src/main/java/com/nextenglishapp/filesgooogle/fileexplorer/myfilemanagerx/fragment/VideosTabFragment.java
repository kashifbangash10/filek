package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ActionMode;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.content.SharedPreferences;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.VideoPlayerActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.VideosActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.VideoGridAdapter;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class VideosTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private VideoGridAdapter adapter;
    private List<DocumentInfo> videoList = new ArrayList<>();
    private boolean isGridView = true;
    private ActionMode actionMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);
        
        SharedPreferences prefs = getContext().getSharedPreferences("VideoPrefs", android.content.Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean("isGridView", true);

        if (isGridView) {
            recyclerView.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(getContext(), 3));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        }
        
        adapter = new VideoGridAdapter(getContext(), videoList);
        adapter.setGridView(isGridView);
        
        adapter.setOnItemClickListener(new VideoGridAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    DocumentInfo video = videoList.get(position);
                    Intent intent = new Intent(getContext(), VideoPlayerActivity.class);
                    intent.setData(video.derivedUri);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(intent);
                }
            }
        });

        adapter.setOnItemLongClickListener(new VideoGridAdapter.OnItemLongClickListener() {
            @Override
            public void onItemLongClick(int position) {
                if (actionMode == null) {
                    if (getActivity() instanceof VideosActivity) {
                        actionMode = ((VideosActivity) getActivity()).startSupportActionMode(actionModeCallback);
                    }
                }
                toggleSelection(position);
            }
        });

        recyclerView.setAdapter(adapter);

        loadVideos();
        
        return view;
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

    public void onSearch(String query) {
        if (adapter != null) {
            adapter.getFilter().filter(query);
        }
    }

    private void loadVideos() {
        android.content.Context context = getContext();
        if (context == null) return;

        new Thread(() -> {
            List<DocumentInfo> loadedList = new ArrayList<>();
            ContentResolver contentResolver = context.getContentResolver();
            Uri videoUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            
            String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.MIME_TYPE
            };

            Cursor cursor = contentResolver.query(videoUri, projection, null, null, MediaStore.Video.Media.DATE_MODIFIED + " DESC");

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
                    loadedList.add(doc);
                } while (cursor.moveToNext());
                cursor.close();
            }
            
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    videoList.clear();
                    videoList.addAll(loadedList);
                    if (adapter != null) {
                        adapter.updateList(videoList);
                    }
                });
            }
        }).start();
    }

    private String formatDuration(long duration) {
        long seconds = duration / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            mode.getMenuInflater().inflate(R.menu.menu_analysis_selection, menu);
            adapter.setSelectionMode(true);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            if (getActivity() instanceof VideosActivity) {
                ((VideosActivity) getActivity()).setActionMode(true);
                setupBottomBar(mode);
            }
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
                if (count == 0) {
                     mode.finish();
                } else {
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
            if (getActivity() instanceof VideosActivity) {
                ((VideosActivity) getActivity()).setActionMode(false);
            }
        }
    };

    private void updateSelectAllIconState(ActionMode mode) {
        MenuItem selectAll = mode.getMenu().findItem(R.id.action_select_all);
        if (selectAll != null && selectAll.getIcon() != null) {
            if (adapter.getSelectedCount() == adapter.getItemCount()) {
                selectAll.getIcon().setAlpha(255);
            } else {
                selectAll.getIcon().setAlpha(130);
            }
        }
    }

    private void setupBottomBar(ActionMode mode) {
        if (!(getActivity() instanceof VideosActivity)) return;
        View bottomBar = ((VideosActivity) getActivity()).getSelectionBar();
        if (bottomBar == null) return;

        View copy = bottomBar.findViewById(R.id.action_copy);
        View move = bottomBar.findViewById(R.id.action_move);
        View rename = bottomBar.findViewById(R.id.action_rename);
        View delete = bottomBar.findViewById(R.id.action_delete);
        View more = bottomBar.findViewById(R.id.action_more);

        View.OnClickListener listener = v -> {
            int id = v.getId();
            ArrayList<String> paths = new ArrayList<>();
            for (DocumentInfo doc : adapter.getSelectedItems()) paths.add(doc.path);

            if (id == R.id.action_copy) {
                CopyMoveBottomSheet.newInstance(paths, false).show(getParentFragmentManager(), "copy");
                mode.finish();
            } else if (id == R.id.action_move) {
                CopyMoveBottomSheet.newInstance(paths, true).show(getParentFragmentManager(), "move");
                mode.finish();
            } else if (id == R.id.action_rename) {
                if (adapter.getSelectedCount() == 1) {
                    showRenameDialog(adapter.getSelectedItems().get(0));
                } else {
                    Toast.makeText(getContext(), "Select only one file to rename", Toast.LENGTH_SHORT).show();
                }
                mode.finish();
            } else if (id == R.id.action_delete) {
                deleteSelectedFiles();
                mode.finish();
            } else if (id == R.id.action_more) {
                 // Implement more (share, details)
                 showMoreOptions(v);
            }
        };

        copy.setOnClickListener(listener);
        move.setOnClickListener(listener);
        rename.setOnClickListener(listener);
        delete.setOnClickListener(listener);
        more.setOnClickListener(listener);
        
        // Disable rename if multiple selected
        rename.setAlpha(adapter.getSelectedCount() == 1 ? 1.0f : 0.5f);
        rename.setEnabled(adapter.getSelectedCount() == 1);
    }
    
    private void showMoreOptions(View v) {
         androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(getContext(), v);
         popup.getMenu().add("Share");
         popup.getMenu().add("Details");
         
         popup.setOnMenuItemClickListener(item -> {
             if (item.getTitle().equals("Share")) {
                 shareSelectedFiles();
             } else if (item.getTitle().equals("Details")) {
                 showDetailsDialog();
             }
             if (actionMode != null) actionMode.finish();
             return true;
         });
         popup.show();
    }
    
    private void shareSelectedFiles() {
        if (adapter.getSelectedCount() == 0) return;
        
        ArrayList<Uri> uris = new ArrayList<>();
        for (DocumentInfo doc : adapter.getSelectedItems()) {
            uris.add(doc.derivedUri);
        }

        Intent shareIntent = new Intent();
        shareIntent.setAction(Intent.ACTION_SEND_MULTIPLE);
        shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        shareIntent.setType("video/*");
        startActivity(Intent.createChooser(shareIntent, "Share videos to.."));
    }

    private void showDetailsDialog() {
         if (adapter.getSelectedCount() != 1) return;
         DocumentInfo doc = adapter.getSelectedItems().get(0);
         String details = "Name: " + doc.displayName + "\n" +
                          "Size: " + FileUtils.convertToHumanReadableSize(getContext(), doc.size) + "\n" +
                          "Path: " + doc.path;
         
         new AlertDialog.Builder(getContext())
             .setTitle("Details")
             .setMessage(details)
             .setPositiveButton("OK", null)
             .show();
    }

    private void deleteSelectedFiles() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        new AlertDialog.Builder(getContext())
            .setTitle("Delete " + selected.size() + " videos?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (DocumentInfo doc : selected) {
                    File file = new File(doc.path);
                    if (FileUtils.deleteFile(file)) {
                         // Remove from list
                         videoList.remove(doc);
                    }
                    // Also delete from MediaStore
                    FileUtils.removeMediaStore(getContext(), file);
                }
                adapter.clearSelection();
                adapter.updateList(videoList);
                loadVideos(); // Reload to sync
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(DocumentInfo doc) {
        android.widget.EditText input = new android.widget.EditText(getContext());
        input.setText(doc.displayName);
        
        new AlertDialog.Builder(getContext())
            .setTitle("Rename")
            .setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File file = new File(doc.path);
                    File newFile = new File(file.getParent(), newName);
                    if (file.renameTo(newFile)) {
                        doc.displayName = newName;
                        doc.path = newFile.getAbsolutePath();
                        FileUtils.updateMediaStore(getContext(), newFile.getAbsolutePath());
                        FileUtils.removeMediaStore(getContext(), file); // Remove old
                        loadVideos();
                    } else {
                        Toast.makeText(getContext(), "Rename failed", Toast.LENGTH_SHORT).show();
                    }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
}

