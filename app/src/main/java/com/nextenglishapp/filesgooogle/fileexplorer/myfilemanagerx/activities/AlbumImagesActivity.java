package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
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
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class AlbumImagesActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ImageGridAdapter adapter;
    private List<DocumentInfo> imageList = new ArrayList<>();
    private String albumName;
    private ActionMode actionMode;
    private View selectionBar;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.parseColor("#0288D1"));
        setContentView(R.layout.activity_album_images);

        albumName = getIntent().getStringExtra("album_name");

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_arrow_back);
            getSupportActionBar().setTitle(albumName);
        }

        recyclerView = findViewById(R.id.recycler_view);
        selectionBar = findViewById(R.id.selection_actions);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 3));
        
        adapter = new ImageGridAdapter(this, imageList);
        
        adapter.setOnItemClickListener(position -> {
            if (actionMode != null) {
                toggleSelection(position);
            } else {
                DocumentInfo img = imageList.get(position);
                Intent intent = new Intent(this, ImageViewerActivity.class);
                intent.setData(img.derivedUri);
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

        loadImagesFromAlbum();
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
            if (selectionBar != null) selectionBar.setVisibility(View.VISIBLE);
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
            if (selectionBar != null) selectionBar.setVisibility(View.GONE);
        }
    };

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
            for (DocumentInfo img : adapter.getSelectedItems()) paths.add(img.path);

            if (id == R.id.action_delete) {
                deleteSelectedImages();
                mode.finish();
            } else if (id == R.id.action_rename) {
                if (adapter.getSelectedCount() == 1) showRenameDialog(adapter.getSelectedItems().get(0));
                else Toast.makeText(this, "Select only one photo", Toast.LENGTH_SHORT).show();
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

    private void deleteSelectedImages() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        new AlertDialog.Builder(this)
            .setTitle("Delete " + selected.size() + " photo(s)?")
            .setMessage("Are you sure you want to delete these photos?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (DocumentInfo img : selected) {
                    File file = new File(img.path);
                    if (FileUtils.deleteFile(file)) {
                        FileUtils.removeMediaStore(this, file);
                    }
                }
                loadImagesFromAlbum();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(DocumentInfo img) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(img.displayName);
        new AlertDialog.Builder(this)
            .setTitle("Rename Photo").setView(input)
            .setPositiveButton("Rename", (dialog, which) -> {
                String newName = input.getText().toString();
                if (!newName.isEmpty()) {
                    File oldFile = new File(img.path);
                    File newFile = new File(oldFile.getParent(), newName);
                    if (oldFile.renameTo(newFile)) {
                        FileUtils.updateMediaStore(this, newFile.getAbsolutePath());
                        FileUtils.removeMediaStore(this, oldFile);
                        loadImagesFromAlbum();
                    }
                }
            }).setNegativeButton("Cancel", null).show();
    }

    private void showMoreOptions(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenu().add("Share");
        popup.getMenu().add("Details");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getTitle().equals("Share")) shareSelectedImages();
            else if (item.getTitle().equals("Details")) showDetailsDialog();
            if (actionMode != null) actionMode.finish();
            return true;
        });
        popup.show();
    }

    private void shareSelectedImages() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        ArrayList<Uri> uris = new ArrayList<>();
        for (DocumentInfo img : selected) uris.add(img.derivedUri);
        Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
        intent.setType("image/*");
        intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        startActivity(Intent.createChooser(intent, "Share Photos"));
    }

    private void showDetailsDialog() {
        if (adapter.getSelectedCount() != 1) return;
        DocumentInfo img = adapter.getSelectedItems().get(0);
        String details = "Name: " + img.displayName + "\n" + "Path: " + img.path + "\n" + "Size: " + Formatter.formatFileSize(this, img.size);
        new AlertDialog.Builder(this).setTitle("Photo Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void loadImagesFromAlbum() {
        imageList.clear();
        ContentResolver cr = getContentResolver();
        String[] projection = { MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATA, MediaStore.Images.Media.SIZE, MediaStore.Images.Media.DATE_MODIFIED, MediaStore.Images.Media.MIME_TYPE };
        String selection = MediaStore.Images.Media.BUCKET_DISPLAY_NAME + " = ?";
        String[] selectionArgs = new String[] { albumName };
        Cursor cursor = cr.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, selectionArgs, MediaStore.Images.Media.DATE_MODIFIED + " DESC");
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
                imageList.add(doc);
            } while (cursor.moveToNext());
            cursor.close();
        }
        adapter.notifyDataSetChanged();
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
        if (actionMode != null) {
            actionMode.finish();
        } else {
            super.onBackPressed();
        }
    }

    private static class ImageGridAdapter extends RecyclerView.Adapter<ImageGridAdapter.ViewHolder> {
        private Context context;
        private List<DocumentInfo> images;
        private boolean isSelectionMode = false;
        private ArrayList<Integer> selectedItems = new ArrayList<>();
        private OnItemClickListener clickListener;
        private OnItemLongClickListener longClickListener;

        public interface OnItemClickListener { void onItemClick(int position); }
        public interface OnItemLongClickListener { void onItemLongClick(int position); }

        public void setOnItemClickListener(OnItemClickListener l) { this.clickListener = l; }
        public void setOnItemLongClickListener(OnItemLongClickListener l) { this.longClickListener = l; }

        public ImageGridAdapter(Context context, List<DocumentInfo> images) {
            this.context = context;
            this.images = images;
        }

        public void toggleSelection(int position) {
            if (selectedItems.contains(position)) selectedItems.remove(Integer.valueOf(position));
            else selectedItems.add(position);
            notifyItemChanged(position);
        }

        public void selectAll() {
            selectedItems.clear();
            for (int i = 0; i < images.size(); i++) selectedItems.add(i);
            notifyDataSetChanged();
        }

        public void clearSelection() {
            selectedItems.clear();
            isSelectionMode = false;
            notifyDataSetChanged();
        }

        public int getSelectedCount() { return selectedItems.size(); }
        public List<DocumentInfo> getSelectedItems() {
            List<DocumentInfo> sel = new ArrayList<>();
            for (int i : selectedItems) if (i < images.size()) sel.add(images.get(i));
            return sel;
        }

        public void setSelectionMode(boolean mode) { this.isSelectionMode = mode; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_video_grid, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DocumentInfo img = images.get(position);
            holder.tvName.setText(img.displayName);
            String size = Formatter.formatFileSize(context, img.size);
            String date = DateFormat.format("dd MMM yyyy", img.lastModified).toString();
            holder.tvInfo.setText(date + " â€¢ " + size);
            holder.tvDuration.setVisibility(View.GONE);
            if (holder.ivPlay != null) holder.ivPlay.setVisibility(View.GONE);

            Glide.with(context).load(img.derivedUri).centerCrop().placeholder(R.drawable.ic_doc_image).into(holder.ivThumb);

            boolean isSelected = selectedItems.contains(position);
            if (holder.ivCheck != null) holder.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            
            if (isSelected) {
                holder.ivThumb.setColorFilter(0x88000000);
                holder.itemView.setBackgroundColor(0xFFE3F2FD);
            } else {
                holder.ivThumb.setColorFilter(null);
                holder.itemView.setBackgroundColor(0x00000000);
            }

            holder.itemView.setOnClickListener(v -> { if (clickListener != null) clickListener.onItemClick(position); });
            holder.itemView.setOnLongClickListener(v -> { if (longClickListener != null) longClickListener.onItemLongClick(position); return true; });
        }

        @Override
        public int getItemCount() { return images.size(); }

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

