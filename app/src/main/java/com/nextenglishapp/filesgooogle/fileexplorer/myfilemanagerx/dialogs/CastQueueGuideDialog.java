package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.dialogs;

import android.app.AlertDialog;
import android.content.Context;
import android.text.SpannableString;

/**
 * Cast Queue Usage Guide Dialog
 * Shows step-by-step instructions for casting media to TV/Chromecast
 */
public class CastQueueGuideDialog {

    public static void show(Context context) {
        String message = buildGuideMessage();
        
        SpannableString spannableMessage = new SpannableString(message);
        
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("ðŸ“º Cast to TV - Usage Guide");
        builder.setMessage(spannableMessage);
        builder.setPositiveButton("GOT IT", (dialog, which) -> dialog.dismiss());
        builder.setCancelable(true);
        
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private static String buildGuideMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("âœ¨ How to Cast to TV:\n\n");
        
        sb.append("1ï¸âƒ£ Ensure Phone & TV are on SAME WiFi\n\n");
        
        sb.append("2ï¸âƒ£ Click the Cast icon (top right) to connect\n\n");
        
        sb.append("3ï¸âƒ£ Go to any Video/Image folder\n\n");
        
        sb.append("4ï¸âƒ£ Select media files you want to watch\n\n");
        
        sb.append("5ï¸âƒ£ Choose 'Play' or 'Add to Queue' option\n\n");
        
        sb.append("ðŸŽ¬ Your media will start playing on the TV!\n\n");
        
        sb.append("âš ï¸ IMPORTANT:\n");
        sb.append("â€¢ Supports Chromecast, Android TV, Fire TV\n");
        sb.append("â€¢ Keep the app open for uninterrupted casting\n");
        sb.append("â€¢ Use volume buttons on phone to control TV volume");
        
        return sb.toString();
    }
}

