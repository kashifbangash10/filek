package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter;

import android.content.Context;
import android.content.Intent;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.VideoPlayerActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.DocumentInfo;
import java.util.ArrayList;
import java.util.List;

public class VideoGridAdapter extends RecyclerView.Adapter<VideoGridAdapter.ViewHolder> implements Filterable {

    private Context context;
    private List<DocumentInfo> videoList;
    private List<DocumentInfo> videoListFull;
    private boolean isGridView = true;

    public VideoGridAdapter(Context context, List<DocumentInfo> videoList) {
        this.context = context;
        this.videoList = videoList;
        this.videoListFull = new ArrayList<>(videoList);
    }

    public void setGridView(boolean gridView) {
        isGridView = gridView;
    }

    public void updateList(List<DocumentInfo> newList) {
        this.videoList = newList;
        this.videoListFull = new ArrayList<>(newList);
        notifyDataSetChanged();
    }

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
        for (int i = 0; i < videoList.size(); i++) {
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
            if (i < videoList.size()) {
                items.add(videoList.get(i));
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
    
    public boolean isSelected(int position) {
        return selectedItems.contains(position);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = isGridView ? R.layout.item_video_grid : R.layout.item_video_list;
        View view = LayoutInflater.from(context).inflate(layout, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DocumentInfo video = videoList.get(position);
        
        holder.tvFilename.setText(video.displayName);
        String size = Formatter.formatFileSize(context, video.size);
        String date = DateFormat.format("dd MMM yyyy", video.lastModified).toString();
        holder.tvInfo.setText(date + " â€¢ " + size);
        holder.tvDuration.setText(video.summary);

        Glide.with(context)
                .load(video.derivedUri)
                .centerCrop()
                .placeholder(R.drawable.ic_doc_video)
                .into(holder.ivThumbnail);

        // Selection logic
        boolean isSelected = selectedItems.contains(position);
        
        if (holder.ivCheck != null) {
            holder.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
        }
        
        if (isSelected) {
            holder.ivThumbnail.setColorFilter(0x88000000); // Darken image
            holder.itemView.setBackgroundColor(0xFFE3F2FD); // Light blue background
        } else {
            holder.ivThumbnail.setColorFilter(null);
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
        return videoList.size();
    }

    @Override
    public Filter getFilter() {
        return videoFilter;
    }

    private Filter videoFilter = new Filter() {
        @Override
        protected FilterResults performFiltering(CharSequence constraint) {
            List<DocumentInfo> filteredList = new ArrayList<>();
            if (constraint == null || constraint.length() == 0) {
                filteredList.addAll(videoListFull);
            } else {
                String filterPattern = constraint.toString().toLowerCase().trim();
                for (DocumentInfo item : videoListFull) {
                    if (item.displayName.toLowerCase().contains(filterPattern)) {
                        filteredList.add(item);
                    }
                }
            }
            FilterResults results = new FilterResults();
            results.values = filteredList;
            return results;
        }

        @Override
        protected void publishResults(CharSequence constraint, FilterResults results) {
            videoList.clear();
            videoList.addAll((List) results.values);
            notifyDataSetChanged();
        }
    };

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumbnail, ivMore, ivCheck;
        TextView tvDuration, tvFilename, tvInfo;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumbnail = itemView.findViewById(R.id.iv_thumbnail);
            ivMore = itemView.findViewById(R.id.iv_more);
            ivCheck = itemView.findViewById(R.id.iv_check);
            tvDuration = itemView.findViewById(R.id.tv_duration);
            tvFilename = itemView.findViewById(R.id.tv_filename);
            tvInfo = itemView.findViewById(R.id.tv_info);
        }
    }
}

