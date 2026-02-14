package com.nextguidance.filesexplorer.filemanager.smartfiles.dialogs;

import android.app.AlertDialog;
import android.content.Context;
import android.text.SpannableString;

/**
 * Connections Usage Guide Dialog
 * Shows how to add and manage network and cloud storage connections
 */
public class ConnectionsGuideDialog {

    public static void show(Context context) {
        String message = buildGuideMessage();
        
        SpannableString spannableMessage = new SpannableString(message);
        
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("🌐 Connections - Usage Guide");
        builder.setMessage(spannableMessage);
        builder.setPositiveButton("GOT IT", (dialog, which) -> dialog.dismiss());
        builder.setCancelable(true);
        
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private static String buildGuideMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("🔗 How to Add Connections:\n\n");
        
        sb.append("1️⃣ Click the Floating (+) button or Menu\n\n");
        
        sb.append("2️⃣ Choose between Cloud (Google Drive, Dropbox) or Network (FTP, SMB)\n\n");
        
        sb.append("3️⃣ For FTP/SMB: Enter the server details (IP address, Port, Username)\n\n");
        
        sb.append("4️⃣ For Cloud: Sign in with your account to authorize access\n\n");
        
        sb.append("5️⃣ Once added, your remote files will appear in the list\n\n");
        
        sb.append("🚀 Manage Connections:\n\n");
        sb.append("• Tap once to open the connection\n");
        sb.append("• Tap the 'More' (3-dots) on any item to Edit or Delete\n");
        sb.append("• Pull down to refresh your connections list\n\n");
        
        sb.append("⚠️ NOTE:\n");
        sb.append("• Ensure you have an active internet connection\n");
        sb.append("• For local network (SMB/FTP), stay on the same WiFi");
        
        return sb.toString();
    }
}
