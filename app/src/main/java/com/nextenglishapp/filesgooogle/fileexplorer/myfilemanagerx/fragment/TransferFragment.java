package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.fragment;

import static android.content.Context.RECEIVER_NOT_EXPORTED;
import static android.widget.LinearLayout.VERTICAL;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper.ACTION_REMOVE_TRANSFER;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper.EXTRA_STATUS;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper.EXTRA_TRANSFER;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper.TRANSFER_UPDATED;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;

import java.util.ArrayList;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.tabs.TabLayout;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.ShareDeviceActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.adapter.TransferAdapter;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.common.RecyclerFragment;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs.WiFiShareGuideDialog;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.directory.DividerItemDecoration;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.IconUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.service.TransferService;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.setting.SettingsActivity;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.model.TransferStatus;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.ui.CircleImage;

public class TransferFragment extends RecyclerFragment
        implements TransferAdapter.OnItemClickListener {

    private static final String TAG = "TransferFragment";
    private static final String PREFS_NAME = "AppPrefs";
    private static final String KEY_GUIDE_SEEN = "wifi_share_guide_seen";

    private TransferAdapter mAdapter;
    private String emptyText;
    private TransferHelper mTransferHelper;

    private View headerTop;
    private View headerCenter;
    private View emptyContainer;
    private View sendContent;
    private View receiveContent;
    private TabLayout tabLayout;

    public static void show(FragmentManager fm) {
        final TransferFragment fragment = new TransferFragment();
        final FragmentTransaction ft = fm.beginTransaction();
        ft.replace(R.id.container_directory, fragment, TAG);
        ft.addToBackStack(null);
        ft.commitAllowingStateLoss();
    }

    public static TransferFragment get(FragmentManager fm) {
        return (TransferFragment) fm.findFragmentByTag(TAG);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        emptyText = getString(R.string.activity_transfer_empty_text);
        mTransferHelper = new TransferHelper(getActivity(), null);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_transfer, container, false);
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        final Resources res = getActivity().getResources();

        headerTop = view.findViewById(R.id.header_layout_top);
        emptyContainer = view.findViewById(R.id.empty_container);
        sendContent = view.findViewById(R.id.sendContent);
        receiveContent = view.findViewById(R.id.receiveContent);
        tabLayout = view.findViewById(R.id.tabSelection);

        initHeader(headerTop);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    sendContent.setVisibility(View.VISIBLE);
                    receiveContent.setVisibility(View.GONE);
                } else {
                    sendContent.setVisibility(View.GONE);
                    receiveContent.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        view.findViewById(R.id.cardSendToIos).setOnClickListener(v -> pickFilesToShare());
        view.findViewById(R.id.cardSendToAndroid).setOnClickListener(v -> pickFilesToShare());

        final boolean insetLeft = res.getBoolean(R.bool.list_divider_inset_left);
        final int insetSize = res.getDimensionPixelSize(R.dimen.list_divider_inset);
        DividerItemDecoration decoration = new DividerItemDecoration(getActivity(), VERTICAL);
        if (insetLeft) {
            decoration.setInset(insetSize, 0);
        } else {
            decoration.setInset(0, insetSize);
        }

        getListView().addItemDecoration(decoration);


        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(createItemTouchHelper());
        itemTouchHelper.attachToRecyclerView(getListView());
        
        // Show guide on first launch
        showGuideOnFirstLaunch();
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        final Context context = getActivity();

        mAdapter = new TransferAdapter(requireActivity());
        mAdapter.setOnItemClickListener(this);
        mAdapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {

                super.onChanged();
            }
        });
        setListAdapter(mAdapter);
        showRecyclerView();
        
        // Update action bar to show proper title and back arrow
        if (getActivity() instanceof com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.DocumentsActivity) {
            ((com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.DocumentsActivity) getActivity()).updateActionBar();
        }

    }

    @SuppressLint("NewApi")
    @Override
    public void onStart() {
        super.onStart();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TRANSFER_UPDATED);
        getActivity().registerReceiver(mBroadcastReceiver, intentFilter,RECEIVER_NOT_EXPORTED);
        updateHeaders();




    }

    @Override
    public void onStop() {
        super.onStop();
        getActivity().unregisterReceiver(mBroadcastReceiver);
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_transfer, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.action_show_devices:
                Intent shareIntent = new Intent(getContext(), ShareDeviceActivity.class);
                getActivity().startActivity(shareIntent);
                break;
            case R.id.action_transfer_help:
                showHelp();
                break;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001 && resultCode == getActivity().RESULT_OK && data != null) {
            ArrayList<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count; i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }

            if (!uris.isEmpty()) {
                com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.transfer.TransferHelper.sendFiles(getActivity(), uris);
            }
        }
    }

    private void pickFilesToShare() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Select Files to Share"), 1001);
    }

    public void showRecyclerView() {
        setListShown(true);
        if (mAdapter.getItemCount() == 0) {
            emptyContainer.setVisibility(View.VISIBLE);
            setEmptyText(emptyText);
        } else {
            emptyContainer.setVisibility(View.GONE);
            setEmptyText("");
        }
        if (headerTop != null) {
            headerTop.setVisibility(View.VISIBLE);
        }
        updateHeaders();
    }

    @Override
    public void onItemClick(RecyclerView.ViewHolder item, View view, int position) {

    }

    @Override
    public void onItemLongClick(RecyclerView.ViewHolder item, View view, int position) {

    }

    @Override
    public void onItemViewClick(RecyclerView.ViewHolder item, View view, int position) {
        // No longer used via adapter
    }

    private void initHeader(View headerView) {
        if (headerView == null) return;
        
        CircleImage iconBackground = headerView.findViewById(R.id.icon_mime_background);
        if (iconBackground != null) {
            iconBackground.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.teal_primary));
        }
        ImageView icon = headerView.findViewById(android.R.id.icon);
        if (icon != null) {
            icon.setImageDrawable(IconUtils.applyTint(getContext(), R.drawable.ic_root_transfer, Color.WHITE));
        }

        Button action = headerView.findViewById(R.id.action);
        if (action != null) {
            action.setOnClickListener(v -> toggleServer());
        }
    }

    private void toggleServer() {
        boolean isRunning = TransferHelper.isServerRunning(getActivity());
        TransferService.startStopService(getActivity(), !isRunning);
        
        if (getView() != null) {
            getView().postDelayed(() -> updateHeaders(), 500);
        }
    }

    private void updateHeaders() {
        if (headerTop == null) return;
        boolean running = TransferHelper.isServerRunning(getActivity());
        updateHeaderStatus(headerTop, running);
    }

    private void updateHeaderStatus(View headerView, boolean running) {
        if (headerView == null) return;
        TextView status = headerView.findViewById(R.id.status);
        View statusDot = headerView.findViewById(R.id.status_dot);
        Button action = headerView.findViewById(R.id.action);
        Context context = getContext();
        if (context == null) return;

        if (running) {
            status.setTextColor(Color.parseColor("#4CAF50")); // Green
            status.setText("Running");
            statusDot.setBackgroundResource(R.drawable.bg_status_dot_green);
            action.setText("STOP");
            action.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#F44336"))); // Red
        } else {
            status.setTextColor(Color.parseColor("#F44336")); // Red
            status.setText("Stopped");
            statusDot.setBackgroundResource(R.drawable.bg_status_dot_red);
            action.setText("START");
            action.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#00BFA5"))); // Teal
        }
    }

    private ItemTouchHelper.Callback createItemTouchHelper() {
        ItemTouchHelper.Callback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.START | ItemTouchHelper.END) {

            @Override
            public int getSwipeDirs(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
                return super.getSwipeDirs(recyclerView, viewHolder);
            }

            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                TransferStatus transferStatus = mAdapter.getItem(position);
                mAdapter.remove(position);
                showRecyclerView();


                Intent removeIntent = new Intent(getActivity(), TransferService.class);
                removeIntent.setAction(ACTION_REMOVE_TRANSFER);
                removeIntent.putExtra(EXTRA_TRANSFER, transferStatus.getId());
                getActivity().startService(removeIntent);
            }
        };
        return simpleCallback;
    }

    private BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            TransferStatus transferStatus = intent.getParcelableExtra(EXTRA_STATUS);
            mAdapter.update(transferStatus);
            showRecyclerView();
        }
    };

    /**
     * Shows the WiFi Share usage guide dialog
     */
    public void showHelp() {
        WiFiShareGuideDialog.show(getActivity());
    }
    
    /**
     * Shows the guide dialog automatically on first launch
     */
    private void showGuideOnFirstLaunch() {
        SharedPreferences prefs = getActivity().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean hasSeenGuide = prefs.getBoolean(KEY_GUIDE_SEEN, false);
        
        if (!hasSeenGuide && getView() != null) {
            // Show dialog after a short delay for better UX
            getView().postDelayed(() -> {
                if (isAdded() && getActivity() != null) {
                    WiFiShareGuideDialog.show(getActivity());
                    // Mark as seen
                    prefs.edit().putBoolean(KEY_GUIDE_SEEN, true).apply();
                }
            }, 800);
        }
    }
}
