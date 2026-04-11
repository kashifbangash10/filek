package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities.FilePickerActivity;

import java.io.File;
import java.util.ArrayList;

public class CopyMoveBottomSheet extends BottomSheetDialogFragment {

    private ArrayList<String> sourcePaths;
    private boolean isMove;

    public static CopyMoveBottomSheet newInstance(ArrayList<String> paths, boolean isMove) {
        CopyMoveBottomSheet fragment = new CopyMoveBottomSheet();
        Bundle args = new Bundle();
        args.putStringArrayList("paths", paths);
        args.putBoolean("isMove", isMove);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            sourcePaths = getArguments().getStringArrayList("paths");
            isMove = getArguments().getBoolean("isMove");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.layout_copy_move_bottom_sheet, container, false);

        TextView tvStorageInfo = view.findViewById(R.id.tv_storage_info);
        updateStorageInfo(tvStorageInfo);

        view.findViewById(R.id.btn_internal_storage).setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), FilePickerActivity.class);
            intent.putStringArrayListExtra("source_paths", sourcePaths);
            intent.putExtra("is_move", isMove);
            getActivity().startActivity(intent);
            dismiss();
        });

        return view;
    }

    private void updateStorageInfo(TextView tv) {
        File path = Environment.getExternalStorageDirectory();
        StatFs stat = new StatFs(path.getPath());
        long blockSize = stat.getBlockSizeLong();
        long totalBlocks = stat.getBlockCountLong();
        long availableBlocks = stat.getAvailableBlocksLong();

        String total = Formatter.formatFileSize(getContext(), totalBlocks * blockSize);
        String free = Formatter.formatFileSize(getContext(), availableBlocks * blockSize);

        tv.setText(free + " free / " + total + " total");
    }
}

