package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ActionMode;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.ImagesActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AlbumsTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private AlbumAdapter adapter;
    private List<AlbumInfo> albumList = new ArrayList<>();
    private boolean isGridView = true;
    private ActionMode actionMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);
        
        SharedPreferences prefs = getContext().getSharedPreferences(ImagesActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(ImagesActivity.KEY_IS_GRID, true);

        if (isGridView) {
            recyclerView.setLayoutManager(new GridLayoutManager(getContext(), 2));
        } else {
            recyclerView.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(getContext()));
        }
        
        adapter = new AlbumAdapter(getContext(), albumList, isGridView);
        
        adapter.setOnItemClickListener(new AlbumAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    AlbumInfo album = albumList.get(position);
                    Intent intent = new Intent(getContext(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AlbumImagesActivity.class);
                    intent.putExtra("album_name", album.name);
                    startActivity(intent);
                }
            }
        });

        adapter.setOnItemLongClickListener(new AlbumAdapter.OnItemLongClickListener() {
            @Override
            public void onItemLongClick(int position) {
                if (actionMode == null) {
                    if (getActivity() instanceof ImagesActivity) {
                        actionMode = ((ImagesActivity) getActivity()).startSupportActionMode(actionModeCallback);
                    }
                }
                toggleSelection(position);
            }
        });

        recyclerView.setAdapter(adapter);

        loadAlbums();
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

    private void loadAlbums() {
        Context context = getContext();
        if (context == null) return;
        
        new Thread(() -> {
            Map<String, AlbumInfo> albumMap = new HashMap<>();
            ContentResolver cr = context.getContentResolver();
            
            String[] projection = {
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media._ID
            };

            Cursor cursor = cr.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Images.Media.DATE_MODIFIED + " DESC");

            if (cursor != null && cursor.moveToFirst()) {
                int bucketIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME);
                int dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA);
                int idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);

                do {
                    String bucketName = cursor.getString(bucketIdx);
                    String path = cursor.getString(dataIdx);
                    long id = cursor.getLong(idIdx);
                    Uri uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(id));

                    AlbumInfo album = albumMap.get(bucketName);
                    if (album == null) {
                        album = new AlbumInfo();
                        album.name = bucketName;
                        album.previewUri = uri;
                        album.count = 1;
                        
                        // Get folder path from first image
                        File file = new File(path);
                        album.path = file.getParent();
                        
                        albumMap.put(bucketName, album);
                    } else {
                        album.count++;
                    }
                } while (cursor.moveToNext());
                cursor.close();
            }
            
            List<AlbumInfo> loadedList = new ArrayList<>(albumMap.values());
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    albumList.clear();
                    albumList.addAll(loadedList);
                    if (adapter != null) {
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        }).start();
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
            if (getActivity() instanceof ImagesActivity) {
                ((ImagesActivity) getActivity()).setActionMode(true);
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
            if (getActivity() instanceof ImagesActivity) {
                ((ImagesActivity) getActivity()).setActionMode(false);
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
        if (!(getActivity() instanceof ImagesActivity)) return;
        View bottomBar = ((ImagesActivity) getActivity()).getSelectionBar();
        if (bottomBar == null) return;

        View copy = bottomBar.findViewById(R.id.action_copy);
        View move = bottomBar.findViewById(R.id.action_move);
        View rename = bottomBar.findViewById(R.id.action_rename);
        View delete = bottomBar.findViewById(R.id.action_delete);
        View more = bottomBar.findViewById(R.id.action_more);

        View.OnClickListener listener = v -> {
            int id = v.getId();
            ArrayList<String> paths = new ArrayList<>();
            for (AlbumInfo album : adapter.getSelectedItems()) paths.add(album.path);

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
                    Toast.makeText(getContext(), "Select only one album to rename", Toast.LENGTH_SHORT).show();
                }
                mode.finish();
            } else if (id == R.id.action_delete) {
                deleteSelectedAlbums();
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
    
    private void showMoreOptions(View v) {
         androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(getContext(), v);
         popup.getMenu().add("Details");
         
         popup.setOnMenuItemClickListener(item -> {
             if (item.getTitle().equals("Details")) {
                 showDetailsDialog();
             }
             if (actionMode != null) actionMode.finish();
             return true;
         });
         popup.show();
    }

    private void showDetailsDialog() {
         if (adapter.getSelectedCount() != 1) return;
         AlbumInfo album = adapter.getSelectedItems().get(0);
         String details = "Name: " + album.name + "\n" + "Path: " + album.path + "\n" + "Photos: " + album.count;
         new AlertDialog.Builder(getContext()).setTitle("Album Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void deleteSelectedAlbums() {
        List<AlbumInfo> selected = adapter.getSelectedItems();
        int totalFiles = 0;
        for (AlbumInfo album : selected) {
            totalFiles += album.count;
        }
        
        final int fileCount = totalFiles;
        new AlertDialog.Builder(getContext())
            .setTitle("Delete " + selected.size() + " album(s)?")
            .setMessage("This will delete " + fileCount + " photo(s) inside the album(s). Continue?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (AlbumInfo album : selected) {
                    File dir = new File(album.path);
                    if (dir.exists() && dir.isDirectory()) {
                        deleteRecursive(dir);
                    }
                }
                adapter.clearSelection();
                loadAlbums();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(AlbumInfo album) {
        android.widget.EditText input = new android.widget.EditText(getContext());
        input.setText(album.name);
        new AlertDialog.Builder(getContext())
            .setTitle("Rename Album").setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File oldDir = new File(album.path);
                    File newDir = new File(oldDir.getParent(), newName);
                    if (oldDir.renameTo(newDir)) {
                        album.name = newName;
                        album.path = newDir.getAbsolutePath();
                        loadAlbums();
                    } else Toast.makeText(getContext(), "Rename failed", Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Cancel", null).show();
    }
    
    private void deleteRecursive(File fileOrDirectory) {
        if (fileOrDirectory.isDirectory()) {
            File[] children = fileOrDirectory.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        fileOrDirectory.delete();
    }

    private static class AlbumInfo {
        String name;
        int count;
        Uri previewUri;
        String path;
    }

    private static class AlbumAdapter extends RecyclerView.Adapter<AlbumAdapter.ViewHolder> {
        private Context context;
        private List<AlbumInfo> albums;
        private boolean isGrid;
        
        private boolean isSelectionMode = false;
        private ArrayList<Integer> selectedItems = new ArrayList<>();
        private OnItemClickListener listener;
        private OnItemLongClickListener longListener;

        public interface OnItemClickListener { void onItemClick(int position); }
        public interface OnItemLongClickListener { void onItemLongClick(int position); }

        public void setOnItemClickListener(OnItemClickListener listener) { this.listener = listener; }
        public void setOnItemLongClickListener(OnItemLongClickListener listener) { this.longListener = listener; }

        public void toggleSelection(int position) {
            if (selectedItems.contains(position)) selectedItems.remove(Integer.valueOf(position));
            else selectedItems.add(position);
            notifyItemChanged(position);
        }

        public void selectAll() {
            selectedItems.clear();
            for (int i = 0; i < albums.size(); i++) selectedItems.add(i);
            notifyDataSetChanged();
        }

        public void clearSelection() {
            selectedItems.clear();
            isSelectionMode = false;
            notifyDataSetChanged();
        }

        public int getSelectedCount() { return selectedItems.size(); }
        public List<AlbumInfo> getSelectedItems() {
            List<AlbumInfo> selected = new ArrayList<>();
            for (int i : selectedItems) if (i < albums.size()) selected.add(albums.get(i));
            return selected;
        }

        public void setSelectionMode(boolean selectionMode) { isSelectionMode = selectionMode; }

        public AlbumAdapter(Context context, List<AlbumInfo> albums, boolean isGrid) {
            this.context = context;
            this.albums = albums;
            this.isGrid = isGrid;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = isGrid ? R.layout.item_album_grid : R.layout.item_album_list;
            View view = LayoutInflater.from(context).inflate(layout, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            AlbumInfo album = albums.get(position);
            holder.tvName.setText(album.name);
            holder.tvCount.setText(album.count + (album.count == 1 ? " photo" : " photos"));
            
            // Load album thumbnail
            Glide.with(context)
                .load(album.previewUri)
                .centerCrop()
                .placeholder(R.drawable.ic_doc_image)
                .into(holder.ivPreview);
            
            boolean isSelected = selectedItems.contains(position);
            if (holder.ivCheck != null) holder.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            holder.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);

            holder.itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(position); });
            holder.itemView.setOnLongClickListener(v -> { if (longListener != null) longListener.onItemLongClick(position); return true; });
        }

        @Override
        public int getItemCount() {
            return albums.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivPreview, ivCheck;
            TextView tvName, tvCount;
            
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivPreview = itemView.findViewById(R.id.iv_album_preview);
                tvName = itemView.findViewById(R.id.tv_album_name);
                tvCount = itemView.findViewById(R.id.tv_photo_count);
                ivCheck = itemView.findViewById(R.id.iv_check);
            }
        }
    }
}

