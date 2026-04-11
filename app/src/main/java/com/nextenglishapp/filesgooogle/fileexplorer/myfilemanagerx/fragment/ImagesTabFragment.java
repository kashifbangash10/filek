package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.content.Intent;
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

import com.bumptech.glide.Glide;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.ImagesActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ImagesTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private ImageAdapter adapter;
    private List<DocumentInfo> imageList = new ArrayList<>();
    private boolean isGridView = true;
    private String iconSize = "large";
    private ActionMode actionMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);
        
        SharedPreferences prefs = getContext().getSharedPreferences(ImagesActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(ImagesActivity.KEY_IS_GRID, true);
        iconSize = prefs.getString(ImagesActivity.KEY_ICON_SIZE, "large");

        if (isGridView) {
            int spanCount = iconSize.equals("small") ? 4 : 3;
            recyclerView.setLayoutManager(new GridLayoutManager(getContext(), spanCount));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        }
        
        adapter = new ImageAdapter(getContext(), imageList, isGridView);
        
        adapter.setOnItemClickListener(new ImageAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    DocumentInfo img = imageList.get(position);
                    Intent intent = new Intent(getContext(), com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.ImageViewerActivity.class);
                    intent.setData(img.derivedUri);
                    startActivity(intent);
                }
            }
        });

        adapter.setOnItemLongClickListener(new ImageAdapter.OnItemLongClickListener() {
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

        loadImages();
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

    private void loadImages() {
        Context context = getContext();
        if (context == null) return;

        new Thread(() -> {
            List<DocumentInfo> loadedList = new ArrayList<>();
            ContentResolver cr = context.getContentResolver();
            String[] projection = {
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.MIME_TYPE
            };

            Cursor cursor = cr.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Images.Media.DATE_MODIFIED + " DESC");

            if (cursor != null && cursor.moveToFirst()) {
                do {
                    DocumentInfo doc = new DocumentInfo();
                    doc.documentId = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                    doc.displayName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME));
                    doc.path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA));
                    doc.size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE));
                    doc.lastModified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)) * 1000;
                    doc.mimeType = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE));
                    doc.derivedUri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, doc.documentId);
                    loadedList.add(doc);
                } while (cursor.moveToNext());
                cursor.close();
            }
            
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    imageList.clear();
                    imageList.addAll(loadedList);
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
        for (DocumentInfo doc : adapter.getSelectedItems()) {
            uris.add(doc.derivedUri);
        }

        Intent shareIntent = new Intent();
        shareIntent.setAction(Intent.ACTION_SEND_MULTIPLE);
        shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        shareIntent.setType("image/*");
        startActivity(Intent.createChooser(shareIntent, "Share images to.."));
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
            .setTitle("Delete " + selected.size() + " images?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (DocumentInfo doc : selected) {
                    File file = new File(doc.path);
                    if (FileUtils.deleteFile(file)) {
                         imageList.remove(doc);
                    }
                    FileUtils.removeMediaStore(getContext(), file);
                }
                adapter.clearSelection();
                adapter.notifyDataSetChanged();
                loadImages();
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
                        FileUtils.removeMediaStore(getContext(), file);
                        loadImages();
                    } else {
                        Toast.makeText(getContext(), "Rename failed", Toast.LENGTH_SHORT).show();
                    }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private static class ImageAdapter extends RecyclerView.Adapter<ImageAdapter.ViewHolder> {
        private Context context;
        private List<DocumentInfo> images;
        private boolean isGrid;
        
        private boolean isSelectionMode = false;
        private ArrayList<Integer> selectedItems = new ArrayList<>();
        private OnItemClickListener listener;
        private OnItemLongClickListener longListener;

        public interface OnItemClickListener {
            void onItemClick(int position);
        }

        public interface OnItemLongClickListener {
            void onItemLongClick(int position);
        }

        public void setOnItemClickListener(OnItemClickListener listener) {
            this.listener = listener;
        }

        public void setOnItemLongClickListener(OnItemLongClickListener listener) {
            this.longListener = listener;
        }

        public void toggleSelection(int position) {
            if (selectedItems.contains(position)) {
                selectedItems.remove(Integer.valueOf(position));
            } else {
                selectedItems.add(position);
            }
            notifyItemChanged(position);
        }

        public void selectAll() {
            selectedItems.clear();
            for (int i = 0; i < images.size(); i++) {
                selectedItems.add(i);
            }
            notifyDataSetChanged();
        }

        public void clearSelection() {
            selectedItems.clear();
            isSelectionMode = false;
            notifyDataSetChanged();
        }

        public int getSelectedCount() {
            return selectedItems.size();
        }

        public List<DocumentInfo> getSelectedItems() {
            List<DocumentInfo> items = new ArrayList<>();
            for (int i : selectedItems) {
                if (i < images.size()) {
                    items.add(images.get(i));
                }
            }
            return items;
        }

        public void setSelectionMode(boolean selectionMode) {
            isSelectionMode = selectionMode;
        }

        public boolean isSelectionMode() {
            return isSelectionMode;
        }

        public ImageAdapter(Context context, List<DocumentInfo> images, boolean isGrid) {
            this.context = context;
            this.images = images;
            this.isGrid = isGrid;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = isGrid ? R.layout.item_video_grid : R.layout.item_video_list;
            View view = LayoutInflater.from(context).inflate(layout, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DocumentInfo img = images.get(position);
            holder.tvName.setText(img.displayName);
            String size = Formatter.formatFileSize(context, img.size);
            String date = DateFormat.format("dd MMM yyyy", img.lastModified).toString();
            holder.tvInfo.setText(date + " â€¢ " + size);
            
            if (holder.tvDuration != null) holder.tvDuration.setVisibility(View.GONE);
            if (holder.ivPlay != null) holder.ivPlay.setVisibility(View.GONE);

            Glide.with(context)
                .load(img.derivedUri)
                .centerCrop()
                .placeholder(R.drawable.ic_doc_image)
                .into(holder.ivThumb);
                
            // Selection logic
            boolean isSelected = selectedItems.contains(position);
            
            if (holder.ivCheck != null) {
                holder.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            }
            
            if (isSelected) {
                holder.ivThumb.setColorFilter(0x88000000); // Darken image
                holder.itemView.setBackgroundColor(0xFFE3F2FD); // Light blue background
            } else {
                holder.ivThumb.setColorFilter(null);
                holder.itemView.setBackgroundColor(0xFFFFFFFF); // White background
            }
            
            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onItemClick(position);
                }
            });

            holder.itemView.setOnLongClickListener(v -> {
                if (longListener != null) {
                    longListener.onItemLongClick(position);
                    return true;
                }
                return false;
            });
        }

        @Override
        public int getItemCount() {
            return images.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivThumb, ivPlay, ivCheck;
            TextView tvName, tvInfo, tvDuration;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.iv_thumbnail);
                ivPlay = itemView.findViewById(R.id.iv_play);
                ivCheck = itemView.findViewById(R.id.iv_check);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvInfo = itemView.findViewById(R.id.tv_info);
                tvDuration = itemView.findViewById(R.id.tv_duration);
            }
        }
    }
}

