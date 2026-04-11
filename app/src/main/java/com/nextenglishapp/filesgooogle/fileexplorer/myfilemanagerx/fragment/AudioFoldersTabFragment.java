package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ActionMode;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AudioActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AudioFoldersTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private FolderAdapter adapter;
    private List<AudioFolderInfo> folderList = new ArrayList<>();
    private boolean isGridView = false;
    private ActionMode actionMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);
        
        android.content.SharedPreferences prefs = getContext().getSharedPreferences(AudioActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(AudioActivity.KEY_IS_GRID, false);

        if (isGridView) {
            recyclerView.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(getContext(), 3));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        }

        adapter = new FolderAdapter(getContext(), folderList, isGridView);
        
        adapter.setOnItemClickListener(new FolderAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    AudioFolderInfo folder = folderList.get(position);
                    Intent intent = new Intent(getContext(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AlbumAudioActivity.class);
                    intent.putExtra("folder_path", folder.path);
                    intent.putExtra("folder_name", folder.name);
                    startActivity(intent);
                }
            }
        });

        adapter.setOnItemLongClickListener(new FolderAdapter.OnItemLongClickListener() {
            @Override
            public void onItemLongClick(int position) {
                if (actionMode == null) {
                    if (getActivity() instanceof AudioActivity) {
                        actionMode = ((AudioActivity) getActivity()).startSupportActionMode(actionModeCallback);
                    }
                }
                toggleSelection(position);
            }
        });

        recyclerView.setAdapter(adapter);

        loadFolders();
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

    private void loadFolders() {
        Context context = getContext();
        if (context == null) return;
        
        new Thread(() -> {
            Map<String, AudioFolderInfo> folderMap = new HashMap<>();
            ContentResolver cr = context.getContentResolver();

            String[] projection = {
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.BUCKET_DISPLAY_NAME
            };

            Cursor cursor = cr.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null);

            if (cursor != null && cursor.moveToFirst()) {
                do {
                    String path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA));
                    File file = new File(path);
                    String parentPath = file.getParent();
                    if (parentPath == null) continue;
                    
                    String bucketName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME));
                    String folderName = (bucketName != null) ? bucketName : file.getParentFile().getName();

                    AudioFolderInfo folder = folderMap.get(parentPath);
                    if (folder == null) {
                        folder = new AudioFolderInfo();
                        folder.name = folderName;
                        folder.path = parentPath;
                        folder.count = 1;
                        folderMap.put(parentPath, folder);
                    } else {
                        folder.count++;
                    }
                } while (cursor.moveToNext());
                cursor.close();
            }
            
            List<AudioFolderInfo> loadedList = new ArrayList<>(folderMap.values());
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    folderList.clear();
                    folderList.addAll(loadedList);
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
            if (getActivity() instanceof AudioActivity) {
                ((AudioActivity) getActivity()).setActionMode(true);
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
            if (getActivity() instanceof AudioActivity) {
                ((AudioActivity) getActivity()).setActionMode(false);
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
        if (!(getActivity() instanceof AudioActivity)) return;
        View bottomBar = ((AudioActivity) getActivity()).getSelectionBar();
        if (bottomBar == null) return;

        View copy = bottomBar.findViewById(R.id.action_copy);
        View move = bottomBar.findViewById(R.id.action_move);
        View rename = bottomBar.findViewById(R.id.action_rename);
        View delete = bottomBar.findViewById(R.id.action_delete);
        View more = bottomBar.findViewById(R.id.action_more);

        View.OnClickListener listener = v -> {
            int id = v.getId();
            ArrayList<String> paths = new ArrayList<>();
            for (AudioFolderInfo folder : adapter.getSelectedItems()) paths.add(folder.path);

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
                    Toast.makeText(getContext(), "Select only one folder to rename", Toast.LENGTH_SHORT).show();
                }
                mode.finish();
            } else if (id == R.id.action_delete) {
                deleteSelectedFolders();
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
         AudioFolderInfo folder = adapter.getSelectedItems().get(0);
         String details = "Name: " + folder.name + "\n" + "Path: " + folder.path + "\n" + "Songs: " + folder.count;
         new AlertDialog.Builder(getContext()).setTitle("Folder Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void deleteSelectedFolders() {
        List<AudioFolderInfo> selected = adapter.getSelectedItems();
        int totalFiles = 0;
        for (AudioFolderInfo folder : selected) {
            totalFiles += folder.count;
        }
        
        final int fileCount = totalFiles;
        new AlertDialog.Builder(getContext())
            .setTitle("Delete " + selected.size() + " folder(s)?")
            .setMessage("This will delete " + fileCount + " song(s) inside the folder(s). Continue?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (AudioFolderInfo folder : selected) {
                    File dir = new File(folder.path);
                    if (dir.exists() && dir.isDirectory()) {
                        deleteRecursive(dir);
                    }
                }
                adapter.clearSelection();
                loadFolders();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(AudioFolderInfo folder) {
        android.widget.EditText input = new android.widget.EditText(getContext());
        input.setText(folder.name);
        new AlertDialog.Builder(getContext())
            .setTitle("Rename Folder").setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File oldDir = new File(folder.path);
                    File newDir = new File(oldDir.getParent(), newName);
                    if (oldDir.renameTo(newDir)) {
                        folder.name = newName;
                        folder.path = newDir.getAbsolutePath();
                        loadFolders();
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

    private static class AudioFolderInfo {
        String name;
        String path;
        int count;
    }

    private static class FolderAdapter extends RecyclerView.Adapter<FolderAdapter.ViewHolder> {
        private Context context;
        private List<AudioFolderInfo> folders;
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
            for (int i = 0; i < folders.size(); i++) selectedItems.add(i);
            notifyDataSetChanged();
        }

        public void clearSelection() {
            selectedItems.clear();
            isSelectionMode = false;
            notifyDataSetChanged();
        }

        public int getSelectedCount() { return selectedItems.size(); }
        public List<AudioFolderInfo> getSelectedItems() {
            List<AudioFolderInfo> selected = new ArrayList<>();
            for (int i : selectedItems) if (i < folders.size()) selected.add(folders.get(i));
            return selected;
        }

        public void setSelectionMode(boolean selectionMode) { isSelectionMode = selectionMode; }

        public FolderAdapter(Context context, List<AudioFolderInfo> folders, boolean isGrid) {
            this.context = context;
            this.folders = folders;
            this.isGrid = isGrid;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = isGrid ? R.layout.item_folder_grid : R.layout.item_audio_folder;
            View view = LayoutInflater.from(context).inflate(layout, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            AudioFolderInfo folder = folders.get(position);
            holder.tvName.setText(folder.name);
            if (holder.tvCount != null) {
                holder.tvCount.setText(folder.count + (folder.count == 1 ? " song" : " songs"));
            }
            
            boolean isSelected = selectedItems.contains(position);
            if (holder.cbSelect != null) {
                holder.cbSelect.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
                holder.cbSelect.setChecked(isSelected);
            }
            holder.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);

            holder.itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(position); });
            holder.itemView.setOnLongClickListener(v -> { if (longListener != null) longListener.onItemLongClick(position); return true; });
        }

        @Override
        public int getItemCount() {
            return folders.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvCount;
            CheckBox cbSelect;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_folder_name);
                tvCount = itemView.findViewById(R.id.tv_song_count);
                cbSelect = itemView.findViewById(R.id.cb_select);
            }
        }
    }
}

