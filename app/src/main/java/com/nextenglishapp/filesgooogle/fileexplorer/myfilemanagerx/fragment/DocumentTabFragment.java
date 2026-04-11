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
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.FileDocumentsActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.CopyMoveBottomSheet;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.FileUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class DocumentTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private DocumentAdapter adapter;
    private List<DocumentInfo> documentList = new ArrayList<>();
    private List<DocumentInfo> filteredList = new ArrayList<>();
    private boolean isGridView = true;
    private String iconSize = "large";
    private String category = "All";
    private ActionMode actionMode;

    public static DocumentTabFragment newInstance(String category) {
        DocumentTabFragment fragment = new DocumentTabFragment();
        Bundle args = new Bundle();
        args.putString("category", category);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            category = getArguments().getString("category", "All");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false);
        recyclerView = view.findViewById(R.id.recycler_view);

        SharedPreferences prefs = getContext().getSharedPreferences(FileDocumentsActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(FileDocumentsActivity.KEY_IS_GRID, true);
        iconSize = prefs.getString(FileDocumentsActivity.KEY_ICON_SIZE, "large");

        updateLayoutManager();

        adapter = new DocumentAdapter(getContext(), filteredList, isGridView, iconSize);
        
        adapter.setOnItemClickListener(new DocumentAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (actionMode != null) {
                    toggleSelection(position);
                } else {
                    DocumentInfo doc = filteredList.get(position);
                    adapter.openDocument(doc);
                }
            }
        });

        adapter.setOnItemLongClickListener(new DocumentAdapter.OnItemLongClickListener() {
            @Override
            public void onItemLongClick(int position) {
                if (actionMode == null) {
                    if (getActivity() instanceof FileDocumentsActivity) {
                        actionMode = ((FileDocumentsActivity) getActivity()).startSupportActionMode(actionModeCallback);
                    }
                }
                toggleSelection(position);
            }
        });

        recyclerView.setAdapter(adapter);

        loadDocuments();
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

    private void updateLayoutManager() {
        if (isGridView) {
            int spanCount = iconSize.equals("small") ? 3 : 2;
            recyclerView.setLayoutManager(new GridLayoutManager(getContext(), spanCount));
        } else {
            recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        }
    }

    public void onSearch(String query) {
        if (adapter == null) return;
        List<DocumentInfo> searchResults = new ArrayList<>();
        if (query.isEmpty()) {
            searchResults.addAll(documentList);
        } else {
            for (DocumentInfo doc : documentList) {
                if (doc.displayName.toLowerCase().contains(query.toLowerCase())) {
                    searchResults.add(doc);
                }
            }
        }
        filteredList.clear();
        filteredList.addAll(searchResults);
        adapter.notifyDataSetChanged();
    }

    private void loadDocuments() {
        Context context = getContext();
        if (context == null) return;
        
        new Thread(() -> {
            List<DocumentInfo> loadedList = new ArrayList<>();
            ContentResolver cr = context.getContentResolver();
            
            Uri uri = MediaStore.Files.getContentUri("external");
            String[] projection = {
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.DATA,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.MIME_TYPE
            };

            String selection = MediaStore.Files.FileColumns.SIZE + " > 0";
            Cursor cursor = cr.query(uri, projection, selection, null, MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC");

            if (cursor != null) {
                int nameIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME);
                int dataIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA);
                int mimeIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE);
                int sizeIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE);
                int dateIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED);
                int idIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID);

                while (cursor.moveToNext()) {
                    String name = nameIndex != -1 ? cursor.getString(nameIndex) : null;
                    String path = dataIndex != -1 ? cursor.getString(dataIndex) : null;
                    String mime = mimeIndex != -1 ? cursor.getString(mimeIndex) : null;
                    long size = sizeIndex != -1 ? cursor.getLong(sizeIndex) : 0;
                    long date = dateIndex != -1 ? cursor.getLong(dateIndex) : 0;
                    String id = idIndex != -1 ? cursor.getString(idIndex) : "0";

                    if (name == null && path != null) {
                        name = new File(path).getName();
                    }

                    if (isDocumentFile(name, mime)) {
                        DocumentInfo doc = new DocumentInfo();
                        doc.documentId = id;
                        doc.displayName = name != null ? name : "Unknown";
                        doc.path = path;
                        doc.size = size;
                        doc.lastModified = date * 1000;
                        doc.mimeType = mime;
                        doc.derivedUri = Uri.withAppendedPath(uri, id);
                        
                        if (matchesCategory(doc)) {
                            loadedList.add(doc);
                        }
                    }
                }
                cursor.close();
            }

            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    documentList.clear();
                    documentList.addAll(loadedList);
                    filteredList.clear();
                    filteredList.addAll(documentList);
                    if (adapter != null) {
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        }).start();
    }

    private boolean isDocumentFile(String name, String mime) {
        if (mime != null) {
            String lowerMime = mime.toLowerCase();
            if (lowerMime.startsWith("text/") || 
                lowerMime.contains("pdf") || 
                lowerMime.contains("msword") || 
                lowerMime.contains("vnd.ms-excel") || 
                lowerMime.contains("vnd.ms-powerpoint") ||
                lowerMime.contains("officedocument") ||
                lowerMime.contains("epub") ||
                lowerMime.contains("opendocument") ||
                lowerMime.contains("rtf") ||
                lowerMime.contains("abiword") ||
                lowerMime.contains("kword")) {
                return true;
            }
        }
        if (name != null) {
            String lower = name.toLowerCase();
            return lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx") ||
                   lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".ppt") ||
                   lower.endsWith(".pptx") || lower.endsWith(".txt") || lower.endsWith(".xml") ||
                   lower.endsWith(".json") || lower.endsWith(".conf") || lower.endsWith(".cfg") ||
                   lower.endsWith(".csv") || lower.endsWith(".rtf") || lower.endsWith(".odt") ||
                   lower.endsWith(".ods") || lower.endsWith(".odp") || lower.endsWith(".html") ||
                   lower.endsWith(".htm") || lower.endsWith(".log") || lower.endsWith(".epub") ||
                   lower.endsWith(".dot") || lower.endsWith(".dotx") || lower.endsWith(".xlsb") ||
                   lower.endsWith(".xlsm") || lower.endsWith(".xlt") || lower.endsWith(".xltx") ||
                   lower.endsWith(".pps") || lower.endsWith(".ppsx") || lower.endsWith(".pot") ||
                   lower.endsWith(".potx") || lower.endsWith(".wps") || lower.endsWith(".wpt");
        }
        return false;
    }

    private boolean matchesCategory(DocumentInfo doc) {
        if (category.equals("All")) return true;
        return matchesCategory(doc, category);
    }

    private boolean matchesCategory(DocumentInfo doc, String cat) {
        String name = doc.displayName.toLowerCase();
        String mime = doc.mimeType != null ? doc.mimeType.toLowerCase() : "";
        switch (cat) {
            case "WORD": return name.endsWith(".doc") || name.endsWith(".docx") || mime.contains("msword") || mime.contains("wordprocessingml");
            case "EXCEL": return name.endsWith(".xls") || name.endsWith(".xlsx") || mime.contains("ms-excel") || mime.contains("spreadsheet");
            case "PPT": return name.endsWith(".ppt") || name.endsWith(".pptx") || mime.contains("ms-powerpoint") || mime.contains("presentation");
            case "PDF": return name.endsWith(".pdf") || mime.contains("pdf");
            case "TXT": return name.endsWith(".txt") || mime.contains("text/plain");
            case "Others": return !matchesCategory(doc, "WORD") && !matchesCategory(doc, "EXCEL") && !matchesCategory(doc, "PPT") && !matchesCategory(doc, "PDF") && !matchesCategory(doc, "TXT");
            default: return true;
        }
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
            if (getActivity() instanceof FileDocumentsActivity) {
                ((FileDocumentsActivity) getActivity()).setActionMode(true);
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
            if (getActivity() instanceof FileDocumentsActivity) {
                ((FileDocumentsActivity) getActivity()).setActionMode(false);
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
        if (!(getActivity() instanceof FileDocumentsActivity)) return;
        View bottomBar = ((FileDocumentsActivity) getActivity()).getSelectionBar();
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
        shareIntent.setType("*/*");
        startActivity(Intent.createChooser(shareIntent, "Share documents to.."));
    }

    private void showDetailsDialog() {
         if (adapter.getSelectedCount() != 1) return;
         DocumentInfo doc = adapter.getSelectedItems().get(0);
         String details = "Name: " + doc.displayName + "\n" + "Size: " + FileUtils.convertToHumanReadableSize(getContext(), doc.size) + "\n" + "Path: " + doc.path;
         new AlertDialog.Builder(getContext()).setTitle("Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void deleteSelectedFiles() {
        List<DocumentInfo> selected = adapter.getSelectedItems();
        new AlertDialog.Builder(getContext())
            .setTitle("Delete " + selected.size() + " documents?")
            .setPositiveButton("Delete", (dialog, which) -> {
                for (DocumentInfo doc : selected) {
                    File file = new File(doc.path);
                    if (FileUtils.deleteFile(file)) {
                         filteredList.remove(doc);
                         documentList.remove(doc);
                    }
                    FileUtils.removeMediaStore(getContext(), file);
                }
                adapter.clearSelection();
                adapter.notifyDataSetChanged();
                loadDocuments();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showRenameDialog(DocumentInfo doc) {
        android.widget.EditText input = new android.widget.EditText(getContext());
        input.setText(doc.displayName);
        new AlertDialog.Builder(getContext())
            .setTitle("Rename").setView(input)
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
                        loadDocuments();
                    } else Toast.makeText(getContext(), "Rename failed", Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Cancel", null).show();
    }

    private static class DocumentAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private Context context;
        private List<DocumentInfo> items;
        private boolean isGrid;
        private String iconSize;
        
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
        public List<DocumentInfo> getSelectedItems() {
            List<DocumentInfo> selected = new ArrayList<>();
            for (int i : selectedItems) if (i < items.size()) selected.add(items.get(i));
            return selected;
        }

        public void setSelectionMode(boolean selectionMode) { isSelectionMode = selectionMode; }

        public DocumentAdapter(Context context, List<DocumentInfo> items, boolean isGrid, String iconSize) {
            this.context = context;
            this.items = items;
            this.isGrid = isGrid;
            this.iconSize = iconSize;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = isGrid ? R.layout.item_document_grid : R.layout.item_document_list;
            View view = LayoutInflater.from(context).inflate(layout, parent, false);
            return isGrid ? new GridViewHolder(view) : new ListViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            DocumentInfo doc = items.get(position);
            String filename = doc.displayName;
            String dateStr = isGrid ? DateFormat.format("d MMM", doc.lastModified).toString() : DateFormat.format("dd/MM/yyyy", doc.lastModified).toString();
            String sizeStr = Formatter.formatFileSize(context, doc.size);
            boolean isSelected = selectedItems.contains(position);

            if (holder instanceof GridViewHolder) {
                GridViewHolder h = (GridViewHolder) holder;
                h.tvName.setText(filename);
                h.tvDate.setText(dateStr);
                h.tvSize.setText(sizeStr);
                h.ivThumbnail.setImageResource(getTypeIcon(doc));
                
                if (h.ivCheck != null) h.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
                h.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);
                
            } else {
                ListViewHolder h = (ListViewHolder) holder;
                h.tvName.setText(filename);
                h.tvDate.setText(dateStr);
                h.tvSize.setText(sizeStr);
                h.ivTypeIcon.setImageResource(getTypeIcon(doc));
                
                if (h.cbSelect != null) {
                    h.cbSelect.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
                    h.cbSelect.setChecked(isSelected);
                }
                h.itemView.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);
            }

            holder.itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(position); });
            holder.itemView.setOnLongClickListener(v -> { if (longListener != null) longListener.onItemLongClick(position); return true; });
        }

        public void openDocument(DocumentInfo doc) {
             String name = doc.displayName != null ? doc.displayName.toLowerCase() : "";
             if (name.endsWith(".pdf")) {
                 android.content.Intent intent = new android.content.Intent(context, com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.PdfViewerActivity.class);
                 intent.putExtra("path", doc.path);
                 intent.putExtra("name", doc.displayName);
                 context.startActivity(intent);
             } else {
                 try {
                     android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                     intent.setDataAndType(doc.derivedUri, doc.mimeType);
                     intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                     context.startActivity(intent);
                 } catch (Exception e) {
                     android.widget.Toast.makeText(context, "No app found to open this file", android.widget.Toast.LENGTH_SHORT).show();
                 }
             }
        }

        private int getTypeIcon(DocumentInfo doc) {
            String name = doc.displayName != null ? doc.displayName.toLowerCase() : "";
            String mime = doc.mimeType != null ? doc.mimeType.toLowerCase() : "";

            if (name.endsWith(".pdf") || mime.contains("pdf")) return R.drawable.ic_file_pdf;
            if (name.endsWith(".doc") || name.endsWith(".docx") || mime.contains("msword")) return R.drawable.ic_file_word;
            if (name.endsWith(".xls") || name.endsWith(".xlsx") || mime.contains("ms-excel")) return R.drawable.ic_file_excel;
            if (name.endsWith(".ppt") || name.endsWith(".pptx") || mime.contains("ms-powerpoint")) return R.drawable.ic_file_ppt;
            if (name.endsWith(".txt") || mime.contains("text/plain")) return R.drawable.ic_file_txt;
            if (name.contains(".zip") || mime.contains("zip")) return R.drawable.ic_doc_archive;
            
            return R.drawable.ic_file_generic;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class GridViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDate, tvSize;
            ImageView ivThumbnail, ivCheck;

            public GridViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvDate = itemView.findViewById(R.id.tv_date);
                tvSize = itemView.findViewById(R.id.tv_size);
                ivThumbnail = itemView.findViewById(R.id.iv_thumbnail);
                ivCheck = itemView.findViewById(R.id.iv_check);
            }
        }

        static class ListViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDate, tvSize;
            ImageView ivTypeIcon;
            CheckBox cbSelect;

            public ListViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_filename);
                tvDate = itemView.findViewById(R.id.tv_date);
                tvSize = itemView.findViewById(R.id.tv_size);
                ivTypeIcon = itemView.findViewById(R.id.iv_type_icon);
                cbSelect = itemView.findViewById(R.id.cb_select);
            }
        }
    }
}

