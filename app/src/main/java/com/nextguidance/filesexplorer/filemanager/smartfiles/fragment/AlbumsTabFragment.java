package com.nextguidance.filesexplorer.filemanager.smartfiles.fragment;

import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.content.Intent;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.nextguidance.filesexplorer.filemanager.smartfiles.R;
import com.nextguidance.filesexplorer.filemanager.smartfiles.activities.ImagesActivity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import android.content.Context;
import android.widget.ImageView;
import android.widget.TextView;
import com.bumptech.glide.Glide;

public class AlbumsTabFragment extends Fragment {

    private RecyclerView recyclerView;
    private AlbumAdapter adapter;
    private List<AlbumInfo> albumList = new ArrayList<>();
    private boolean isGridView = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_videos_tab, container, false); // Reuse fragment layout
        recyclerView = view.findViewById(R.id.recycler_view);
        
        SharedPreferences prefs = getContext().getSharedPreferences(ImagesActivity.PREFS_NAME, Context.MODE_PRIVATE);
        isGridView = prefs.getBoolean(ImagesActivity.KEY_IS_GRID, true);

        if (isGridView) {
            recyclerView.setLayoutManager(new GridLayoutManager(getContext(), 2));
        } else {
            recyclerView.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(getContext()));
        }
        
        adapter = new AlbumAdapter(getContext(), albumList, isGridView);
        recyclerView.setAdapter(adapter);

        loadAlbums();
        return view;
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
                    long id = cursor.getLong(idIdx);
                    Uri uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(id));

                    AlbumInfo album = albumMap.get(bucketName);
                    if (album == null) {
                        album = new AlbumInfo();
                        album.name = bucketName;
                        album.previewUri = uri;
                        album.count = 1;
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

    private static class AlbumInfo {
        String name;
        int count;
        Uri previewUri;
    }

    private static class AlbumAdapter extends RecyclerView.Adapter<AlbumAdapter.ViewHolder> {
        private Context context;
        private List<AlbumInfo> albums;
        private boolean isGrid;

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

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(context, com.nextguidance.filesexplorer.filemanager.smartfiles.activities.AlbumImagesActivity.class);
                intent.putExtra("album_name", album.name);
                context.startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return albums.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivPreview;
            TextView tvName, tvCount;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivPreview = itemView.findViewById(R.id.iv_album_preview);
                tvName = itemView.findViewById(R.id.tv_album_name);
                tvCount = itemView.findViewById(R.id.tv_photo_count);
            }
        }
    }
}
