package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.text.format.Formatter;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;

public class AppManagerAdapter extends RecyclerView.Adapter<AppManagerAdapter.ViewHolder> {

    private List<android.content.pm.PackageInfo> apps;
    private PackageManager pm;

    public AppManagerAdapter(List<android.content.pm.PackageInfo> apps, PackageManager pm) {
        this.apps = apps != null ? apps : new ArrayList<>();
        this.pm = pm;
    }

    public void updateList(List<android.content.pm.PackageInfo> apps) {
        this.apps = apps;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_manager, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        android.content.pm.PackageInfo pack = apps.get(position);
        ApplicationInfo appInfo = pack.applicationInfo;

        holder.tvAppName.setText(pm.getApplicationLabel(appInfo));
        holder.ivAppIcon.setImageDrawable(pm.getApplicationIcon(appInfo));

        boolean isSystem = (appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        holder.tvAppType.setText(isSystem ? "System" : "User");

        long size = 0;
        try {
            size += new File(appInfo.sourceDir).length();
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP && appInfo.splitSourceDirs != null) {
                for (String split : appInfo.splitSourceDirs) size += new File(split).length();
            }
        } catch (Exception e){}

        holder.tvAppSize.setText(Formatter.formatFileSize(holder.itemView.getContext(), size));

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
        holder.tvInstallDate.setText("Install : " + sdf.format(new Date(pack.firstInstallTime)));
        holder.tvUpdateDate.setText("   ...date : " + sdf.format(new Date(pack.lastUpdateTime)));
        
        holder.cbSelect.setChecked(false);
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAppIcon;
        TextView tvAppName, tvAppType, tvAppSize, tvInstallDate, tvUpdateDate;
        CheckBox cbSelect;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAppIcon = itemView.findViewById(R.id.iv_app_icon);
            tvAppName = itemView.findViewById(R.id.tv_app_name);
            tvAppType = itemView.findViewById(R.id.tv_app_type);
            tvAppSize = itemView.findViewById(R.id.tv_app_size);
            tvInstallDate = itemView.findViewById(R.id.tv_app_install_date);
            tvUpdateDate = itemView.findViewById(R.id.tv_app_update_date);
            cbSelect = itemView.findViewById(R.id.cb_app_select);
        }
    }
}

