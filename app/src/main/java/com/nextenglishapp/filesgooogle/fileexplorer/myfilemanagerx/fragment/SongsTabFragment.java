package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ActionMode;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.AudioActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.AudioInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class SongsTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private AudioAdapter adapter;
    private List<AudioInfo> audioList = new ArrayList<>();
    private List<AudioInfo> filteredList = new ArrayList<>();
    private boolean isGridView = false;
    private String iconSize = "large";
    private ActionMode actionMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);

        SharedPreferences prefs = getContext().getSharedPreferences(AudioActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(AudioActivity.KEY_IS_GRID, false);
        iconSize = prefs.getString(AudioActivity.KEY_ICON_SIZE, "large");

        if (isGridView) {
            int spanCount = iconSize.equals("small") ? 3 : 2;
            recyclerView.setLayoutManager(new GridLayoutManager(getContext(), spanCount));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        }

        adapter = new AudioAdapter(getContext(), filteredList, isGridView);
        
        adapter.setOnItemClickListener(new AudioAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    AudioInfo audio = filteredList.get(position);
                    com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.AudioPlayerBottomSheet playerSheet = 
                        new com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.AudioPlayerBottomSheet(audio);
                    playerSheet.show(((androidx.appcompat.app.AppCompatActivity)getContext()).getSupportFragmentManager(), "AudioPlayer");
                }
            }
        });

        adapter.setOnItemLongClickListener(new AudioAdapter.OnItemLongClickListener() {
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

        loadSongs();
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
        filteredList.clear();
        if (query.isEmpty()) {
            filteredList.addAll(audioList);
        } else {
            for (AudioInfo audio : audioList) {
                if (audio.displayName.toLowerCase().contains(query.toLowerCase())) {
                    filteredList.add(audio);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void loadSongs() {
        Context context = getContext();
        if (context == null) return;

        new Thread(() -> {
            List<AudioInfo> loadedList = new ArrayList<>();
            ContentResolver cr = context.getContentResolver();
            String[] projection = {
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.DURATION
            };

            Cursor cursor = cr.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Audio.Media.DATE_MODIFIED + " DESC");

            if (cursor != null && cursor.moveToFirst()) {
                do {
                    AudioInfo audio = new AudioInfo();
                    audio.documentId = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID));
                    audio.displayName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME));
                    audio.path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA));
                    audio.size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE));
                    audio.lastModified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)) * 1000;
                    audio.duration = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION));
                    audio.derivedUri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, audio.documentId);
                    loadedList.add(audio);
                } while (cursor.moveToNext());
                cursor.close();
            }
            
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    audioList.clear();
                    audioList.addAll(loadedList);
                    filteredList.clear();
                    filteredList.addAll(audioList);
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
            for (AudioInfo audio : adapter.getSelectedItems()) paths.add(audio.path);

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
        for (AudioInfo audio : adapter.getSelectedItems()) {
            uris.add(audio.derivedUri);
        }
        Intent shareIntent = new Intent();
        shareIntent.setAction(Intent.ACTION_SEND_MULTIPLE);
        shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        shareIntent.setType("audio/*");
        startActivity(Intent.createChooser(shareIntent, "Share audio to.."));
    }

    private void showDetailsDialog() {
         if (adapter.getSelectedCount() != 1) return;
         AudioInfo audio = adapter.getSelectedItems().get(0);
         String details = "Name: " + audio.displayName + "\n" + "Size: " + Formatter.formatFileSize(getContext(), audio.size) + "\n" + "Path: " + audio.path;
         new AlertDialog.Builder(getContext()).setTitle("Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void deleteSelectedFiles() {
        List<AudioInfo> selected = adapter.getSelectedItems();
        new AlertDialog.Builder(getContext())
            .setTitle("Delete " + selected.size() + " songs?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (AudioInfo audio : selected) {
                    File file = new File(audio.path);
                    if (FileUtils.deleteFile(file)) {
                         filteredList.remove(audio);
                         audioList.remove(audio);
                    }
                    FileUtils.removeMediaStore(getContext(), file);
                }
                adapter.clearSelection();
                adapter.notifyDataSetChanged();
                loadSongs();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(AudioInfo audio) {
        android.widget.EditText input = new android.widget.EditText(getContext());
        input.setText(audio.displayName);
        new AlertDialog.Builder(getContext())
            .setTitle("Rename").setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File file = new File(audio.path);
                    File newFile = new File(file.getParent(), newName);
                    if (file.renameTo(newFile)) {
                        audio.displayName = newName;
                        audio.path = newFile.getAbsolutePath();
                        FileUtils.updateMediaStore(getContext(), newFile.getAbsolutePath());
                        FileUtils.removeMediaStore(getContext(), file);
                        loadSongs();
                    } else Toast.makeText(getContext(), "Rename failed", Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Cancel", null).show();
    }

    private static class AudioAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private Context context;
        private List<AudioInfo> items;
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
            for (int i = 0; i < items.size(); i++) selectedItems.add(i);
            notifyDataSetChanged();
        }

        public void clearSelection() {
            selectedItems.clear();
            isSelectionMode = false;
            notifyDataSetChanged();
        }

        public int getSelectedCount() { return selectedItems.size(); }
        public List<AudioInfo> getSelectedItems() {
            List<AudioInfo> selected = new ArrayList<>();
            for (int i : selectedItems) if (i < items.size()) selected.add(items.get(i));
            return selected;
        }

        public void setSelectionMode(boolean selectionMode) { isSelectionMode = selectionMode; }

        public AudioAdapter(Context context, List<AudioInfo> items, boolean isGrid) {
            this.context = context;
            this.items = items;
            this.isGrid = isGrid;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = isGrid ? R.layout.item_audio_grid : R.layout.item_audio_list;
            View view = LayoutInflater.from(context).inflate(layout, parent, false);
            return isGrid ? new GridViewHolder(view) : new ListViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            AudioInfo audio = items.get(position);
            String sizeStr = Formatter.formatFileSize(context, audio.size);
            String dateStr = isGrid ? DateFormat.format("d MMM", audio.lastModified).toString() 
                                   : DateFormat.format("dd/MM/yyyy", audio.lastModified).toString();

            boolean isSelected = selectedItems.contains(position);

            if (holder instanceof GridViewHolder) {
                GridViewHolder h = (GridViewHolder) holder;
                h.tvName.setText(audio.displayName);
                h.tvDate.setText(dateStr);
                h.tvSize.setText(sizeStr);
                if (h.ivCheck != null) h.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
                h.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);
            } else {
                ListViewHolder h = (ListViewHolder) holder;
                h.tvName.setText(audio.displayName);
                h.tvDate.setText(dateStr);
                h.tvSize.setText(sizeStr);
                if (h.cbSelect != null) {
                    h.cbSelect.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
                    h.cbSelect.setChecked(isSelected);
                }
                h.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);
            }

            holder.itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(position); });
            holder.itemView.setOnLongClickListener(v -> { if (longListener != null) longListener.onItemLongClick(position); return true; });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class GridViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDate, tvSize;
            ImageView ivCheck;
            public GridViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvDate = itemView.findViewById(R.id.tv_date);
                tvSize = itemView.findViewById(R.id.tv_size);
                ivCheck = itemView.findViewById(R.id.iv_check);
            }
        }

        static class ListViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDate, tvSize;
            CheckBox cbSelect;
            public ListViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvDate = itemView.findViewById(R.id.tv_date);
                tvSize = itemView.findViewById(R.id.tv_size);
                cbSelect = itemView.findViewById(R.id.cb_select);
            }
        }
    }
}

