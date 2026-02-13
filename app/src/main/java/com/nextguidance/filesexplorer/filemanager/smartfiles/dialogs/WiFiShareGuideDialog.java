package com.nextguidance.filesexplorer.filemanager.smartfiles.dialogs;

import android.app.AlertDialog;
import android.content.Context;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;

import com.nextguidance.filesexplorer.filemanager.smartfiles.R;

/**
 * WiFi Share Usage Guide Dialog
 * Shows step-by-step instructions for using WiFi Share feature
 */
public class WiFiShareGuideDialog {

    public static void show(Context context) {
        String message = buildGuideMessage();
        
        SpannableString spannableMessage = new SpannableString(message);
        
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("📡 WiFi Share - Usage Guide");
        builder.setMessage(spannableMessage);
        builder.setPositiveButton("GOT IT", (dialog, which) -> dialog.dismiss());
        builder.setCancelable(true);
        
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private static String buildGuideMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("📱 How to Use WiFi Share:\n\n");
        
        sb.append("1️⃣ Open Home screen and click 'More' icon\n\n");
        
        sb.append("2️⃣ Select 'WiFi Share' from the menu\n\n");
        
        sb.append("3️⃣ Click 'START' button to activate the service\n\n");
        
        sb.append("4️⃣ Both devices must be on the SAME WiFi network\n\n");
        
        sb.append("5️⃣ Select files and choose 'Transfer' option\n\n");
        
        sb.append("6️⃣ Pick the nearby device from the list\n\n");
        
        sb.append("⚠️ IMPORTANT:\n");
        sb.append("• Both sender and receiver must have WiFi Share running\n");
        sb.append("• Devices must be connected to the same WiFi network\n");
        sb.append("• Make sure WiFi is enabled on both devices");
        
        return sb.toString();
    }
}
