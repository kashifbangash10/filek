package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs;

import android.app.AlertDialog;
import android.content.Context;
import android.text.SpannableString;

/**
 * Transfer to PC (FTP) Usage Guide Dialog
 * Shows step-by-step instructions for using FTP feature
 */
public class TransferToPCGuideDialog {

    public static void show(Context context) {
        String message = buildGuideMessage();
        
        SpannableString spannableMessage = new SpannableString(message);
        
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("ðŸ’» Transfer to PC - Usage Guide");
        builder.setMessage(spannableMessage);
        builder.setPositiveButton("GOT IT", (dialog, which) -> dialog.dismiss());
        builder.setCancelable(true);
        
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private static String buildGuideMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("ðŸ“¡ How to Connect to PC:\n\n");
        
        sb.append("1ï¸âƒ£ Ensure Mobile & PC are on SAME WiFi\n\n");
        
        sb.append("2ï¸âƒ£ Click 'START' button to create server\n\n");
        
        sb.append("3ï¸âƒ£ Note the FTP Address shown (e.g., ftp://192.168...)\n\n");
        
        sb.append("4ï¸âƒ£ Open 'This PC' or 'File Explorer' on Computer\n\n");
        
        sb.append("5ï¸âƒ£ Type the FTP Address in address bar & Press Enter\n\n");
        
        sb.append("ðŸŽ‰ All your mobile files will appear on PC!\n\n");
        
        sb.append("âš ï¸ TIPS:\n");
        sb.append("â€¢ Don't close this screen while transferring\n");
        sb.append("â€¢ You can also use a Browser (Chrome/Edge)\n");
        sb.append("â€¢ Keep screen ON for large transfers");
        
        return sb.toString();
    }
}

