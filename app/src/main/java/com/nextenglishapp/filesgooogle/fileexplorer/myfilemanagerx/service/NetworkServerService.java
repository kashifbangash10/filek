package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.service;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Process;
import android.text.TextUtils;


import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.CrashReportingManager;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.model.RootInfo;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.network.NetworkConnection;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.network.NetworkServiceHandler;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.NotificationUtils;
import android.app.Notification;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils;
import android.content.pm.ServiceInfo;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.ConnectionUtils.ACTION_FTPSERVER_FAILEDTOSTART;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.NotificationUtils.FTP_NOTIFICATION_ID;
import static com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.Utils.EXTRA_ROOT;

public abstract class NetworkServerService extends Service {

    private static final String TAG = NetworkServerService.class.getSimpleName();
    public static final int MSG_START = 1;
    public static final int MSG_STOP = 2;

    private Looper serviceLooper;
    private NetworkServiceHandler serviceHandler;
    private NetworkConnection networkConnection;
    private RootInfo root;

    protected abstract NetworkServiceHandler createServiceHandler(
            Looper serviceLooper,
            NetworkServerService service);

    public abstract Object getServer();

    public abstract boolean launchServer();

    public abstract void stopServer();

    protected void handleServerStartError(Exception e) {
        CrashReportingManager.logException(e);
        sendBroadcast(new Intent(ACTION_FTPSERVER_FAILEDTOSTART));
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        HandlerThread thread = new HandlerThread(
                "ServiceStartArguments",
                Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();

        serviceLooper = thread.getLooper();
        serviceHandler = createServiceHandler(serviceLooper, this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            return START_REDELIVER_INTENT;
        }


        Bundle extras = intent.getExtras();
        if(null != extras) {
            root = extras.getParcelable(EXTRA_ROOT);
        }
        if(null == root){
            networkConnection = NetworkConnection.getDefaultServer(getApplicationContext());
        } else {
            networkConnection = NetworkConnection.fromRootInfo(getApplicationContext(), root);
            if(null == networkConnection || TextUtils.isEmpty(networkConnection.getPath())){
                networkConnection = NetworkConnection.getDefaultServer(getApplicationContext());
            }
        }


        Message msg = serviceHandler.obtainMessage();
        msg.arg1 = MSG_START;
        serviceHandler.sendMessage(msg);

        Notification notification = NotificationUtils.getFtpNotification(getApplicationContext(), intent);
        if (notification != null) {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                startForeground(FTP_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(FTP_NOTIFICATION_ID, notification);
            }
        }

        return START_STICKY;
    }

    @Override
    public void onDestroy() {

        Message msg = serviceHandler.obtainMessage();
        msg.arg1 = MSG_STOP;
        serviceHandler.sendMessage(msg);
    }

    public RootInfo getRootInfo() {
        return root;
    }

    public NetworkConnection getNetworkConnection() {
        return networkConnection;
    }
}

