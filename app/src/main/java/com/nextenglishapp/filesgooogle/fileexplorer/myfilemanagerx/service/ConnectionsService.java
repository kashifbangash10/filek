package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.service;

import android.os.Looper;
import android.text.TextUtils;

import org.apache.ftpserver.ConnectionConfigFactory;
import org.apache.ftpserver.DataConnectionConfigurationFactory;
import org.apache.ftpserver.filesystem.nativefs.NativeFileSystemFactory;


import org.apache.ftpserver.FtpServer;
import org.apache.ftpserver.FtpServerFactory;
import org.apache.ftpserver.ftplet.Authority;
import org.apache.ftpserver.ftplet.FtpException;
import org.apache.ftpserver.listener.ListenerFactory;
import org.apache.ftpserver.usermanager.impl.BaseUser;
import org.apache.ftpserver.usermanager.impl.ConcurrentLoginPermission;
import org.apache.ftpserver.usermanager.impl.TransferRatePermission;
import org.apache.ftpserver.usermanager.impl.WritePermission;

import java.util.ArrayList;
import java.util.List;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.ConnectionUtils;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.CrashReportingManager;
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.network.NetworkServiceHandler;


public class ConnectionsService extends NetworkServerService {

    private FtpServer ftpServer;

    @Override
    protected NetworkServiceHandler createServiceHandler(Looper serviceLooper, NetworkServerService service) {
        return new NetworkServiceHandler(serviceLooper, service);
    }

    @Override
    public Object getServer() {
        return ftpServer;
    }

    @Override
    public boolean launchServer() {
        ListenerFactory listenerFactory = new ListenerFactory();
        listenerFactory.setPort(ConnectionUtils.getAvailablePortForFTP());
        java.net.InetAddress localAddress = ConnectionUtils.getLocalInetAddress(getApplicationContext());
        if (localAddress != null) {
            listenerFactory.setServerAddress(localAddress.getHostAddress());
        }

        FtpServerFactory serverFactory = new FtpServerFactory();

        DataConnectionConfigurationFactory dataConnectionConfigFactory = new DataConnectionConfigurationFactory();
        dataConnectionConfigFactory.setPassivePorts("2221-2251");
        if (localAddress != null) {
            dataConnectionConfigFactory.setPassiveAddress(localAddress.getHostAddress());
            dataConnectionConfigFactory.setPassiveExternalAddress(localAddress.getHostAddress());
        }
        listenerFactory.setDataConnectionConfiguration(dataConnectionConfigFactory.createDataConnectionConfiguration());


        serverFactory.addListener("default", listenerFactory.createListener());
        serverFactory.setFileSystem(new NativeFileSystemFactory());



        ConnectionConfigFactory connectionConfigFactory = new ConnectionConfigFactory();
        connectionConfigFactory.setAnonymousLoginEnabled(getNetworkConnection().isAnonymousLogin());
        connectionConfigFactory.setMaxLoginFailures(5);
        connectionConfigFactory.setLoginFailureDelay(2000);
        serverFactory.setConnectionConfig(connectionConfigFactory.createConnectionConfig());

        BaseUser user = new BaseUser();
        String userName = getNetworkConnection().getUserName();
        String password = getNetworkConnection().getPassword();
        String homeDir = getNetworkConnection().getPath();

        if (TextUtils.isEmpty(userName)) {
            userName = "anonymous";
        }
        if (password == null) {
            password = "";
        }
        if (TextUtils.isEmpty(homeDir) || homeDir.equals("/")) {
            homeDir = android.os.Environment.getExternalStorageDirectory().getAbsolutePath();
        }
        android.util.Log.d("FTP_SERVER", "Home directory: " + homeDir);



        user.setName(userName);
        user.setPassword(password);
        user.setHomeDirectory(homeDir);

        List<Authority> list = new ArrayList<>();
        list.add(new WritePermission());
        list.add(new TransferRatePermission(0, 0));
        list.add(new ConcurrentLoginPermission(10, 10));
        user.setAuthorities(list);

        try {
            serverFactory.getUserManager().save(user);
        } catch (FtpException e) {
            CrashReportingManager.logException(e);
        }


        try{
            ftpServer = serverFactory.createServer();
            ftpServer.start();
            return true;
        }catch(Exception e){
            ftpServer = null;
            handleServerStartError(e);
        }
        return false;
    }

    @Override
    public void stopServer() {
        ftpServer.stop();
        ftpServer = null;
    }
}

