package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs;

import android.app.AlertDialog;
import android.content.Context;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;

import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R;

/**
 * WiFi Share Usage Guide Dialog
 * Shows step-by-step instructions for using WiFi Share feature
 */
public class WiFiShareGuideDialog {

    public static void show(Context context) {
        String message = buildGuideMessage();
        
        SpannableString spannableMessage = new SpannableString(message);
        
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("ðŸ“¡ WiFi Share - Usage Guide");
        builder.setMessage(spannableMessage);
        builder.setPositiveButton("GOT IT", (dialog, which) -> dialog.dismiss());
        builder.setCancelable(true);
        
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private static String buildGuideMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("ðŸ“± How to Use WiFi Share:\n\n");
        
        sb.append("1ï¸âƒ£ Open Home screen and click 'More' icon\n\n");
        
        sb.append("2ï¸âƒ£ Select 'WiFi Share' from the menu\n\n");
        
        sb.append("3ï¸âƒ£ Click 'START' button to activate the service\n\n");
        
        sb.append("4ï¸âƒ£ Both devices must be on the SAME WiFi network\n\n");
        
        sb.append("5ï¸âƒ£ Select files and choose 'Transfer' option\n\n");
        
        sb.append("6ï¸âƒ£ Pick the nearby device from the list\n\n");
        
        sb.append("âš ï¸ IMPORTANT:\n");
        sb.append("â€¢ Both sender and receiver must have WiFi Share running\n");
        sb.append("â€¢ Devices must be connected to the same WiFi network\n");
        sb.append("â€¢ Make sure WiFi is enabled on both devices");
        
        return sb.toString();
    }
}

