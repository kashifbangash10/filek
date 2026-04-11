package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment.FoldersTabFragment;
import java.util.List;

public class FolderListAdapter extends RecyclerView.Adapter<FolderListAdapter.ViewHolder> {

    private Context context;
    private List<FoldersTabFragment.FolderModel> folderList;
    private boolean isGrid;

    public FolderListAdapter(Context context, List<FoldersTabFragment.FolderModel> folderList, boolean isGrid) {
        this.context = context;
        this.folderList = folderList;
        this.isGrid = isGrid;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = isGrid ? R.layout.item_folder_grid : R.layout.item_folder_list;
        View view = LayoutInflater.from(context).inflate(layout, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FoldersTabFragment.FolderModel folder = folderList.get(position);
        holder.tvFolderName.setText(folder.name);
        
        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.FolderDetailActivity.class);
            intent.putExtra("folder_path", folder.path);
            intent.putExtra("folder_name", folder.name);
            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return folderList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivFolder;
        TextView tvFolderName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivFolder = itemView.findViewById(R.id.iv_folder);
            tvFolderName = itemView.findViewById(R.id.tv_folder_name);
        }
    }
}

