package com.nextguidance.filesexplorer.filemanager.smartfiles.fragment;

import static android.content.Context.RECEIVER_NOT_EXPORTED;
import static android.widget.LinearLayout.VERTICAL;
import static com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.TransferHelper.ACTION_REMOVE_TRANSFER;
import static com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.TransferHelper.EXTRA_STATUS;
import static com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.TransferHelper.EXTRA_TRANSFER;
import static com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.TransferHelper.TRANSFER_UPDATED;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.nextguidance.filesexplorer.filemanager.smartfiles.R;
import com.nextguidance.filesexplorer.filemanager.smartfiles.ShareDeviceActivity;
import com.nextguidance.filesexplorer.filemanager.smartfiles.adapter.TransferAdapter;
import com.nextguidance.filesexplorer.filemanager.smartfiles.common.RecyclerFragment;
import com.nextguidance.filesexplorer.filemanager.smartfiles.dialogs.WiFiShareGuideDialog;
import com.nextguidance.filesexplorer.filemanager.smartfiles.directory.DividerItemDecoration;
import com.nextguidance.filesexplorer.filemanager.smartfiles.service.TransferService;
import com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.TransferHelper;
import com.nextguidance.filesexplorer.filemanager.smartfiles.transfer.model.TransferStatus;

public class TransferFragment extends RecyclerFragment
        implements TransferAdapter.OnItemClickListener {

    private static final String TAG = "TransferFragment";
    private static final String PREFS_NAME = "AppPrefs";
    private static final String KEY_GUIDE_SEEN = "wifi_share_guide_seen";

    private TransferAdapter mAdapter;
    private String emptyText;
    private TransferHelper mTransferHelper;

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
        if (getActivity() instanceof com.nextguidance.filesexplorer.filemanager.smartfiles.DocumentsActivity) {
            ((com.nextguidance.filesexplorer.filemanager.smartfiles.DocumentsActivity) getActivity()).updateActionBar();
        }

    }

    @SuppressLint("NewApi")
    @Override
    public void onStart() {
        super.onStart();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TRANSFER_UPDATED);
        getActivity().registerReceiver(mBroadcastReceiver, intentFilter,RECEIVER_NOT_EXPORTED);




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

    public void showRecyclerView() {
        setListShown(true);
        if (mAdapter.getItemCount() == 1) {
            setEmptyText(emptyText);
        } else {
            setEmptyText("");
        }
    }

    @Override
    public void onItemClick(RecyclerView.ViewHolder item, View view, int position) {

    }

    @Override
    public void onItemLongClick(RecyclerView.ViewHolder item, View view, int position) {

    }

    @Override
    public void onItemViewClick(RecyclerView.ViewHolder item, View view, int position) {
        if (!TransferHelper.isServerRunning(getActivity())) {
            ((TransferAdapter.HeaderViewHolder) item).setStatus(true);
            mTransferHelper.startTransferServer();
        } else {
            ((TransferAdapter.HeaderViewHolder) item).setStatus(false);
            mTransferHelper.stopTransferServer();
        }
    }

    private ItemTouchHelper.Callback createItemTouchHelper() {
        ItemTouchHelper.Callback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.START | ItemTouchHelper.END) {

            @Override
            public int getSwipeDirs(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
                if (viewHolder instanceof TransferAdapter.HeaderViewHolder) return 0;
                return super.getSwipeDirs(recyclerView, viewHolder);
            }

            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                if (position == 0) {
                    return;
                }
                TransferStatus transferStatus = mAdapter.getItem(position);
                mAdapter.remove(position - 1);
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