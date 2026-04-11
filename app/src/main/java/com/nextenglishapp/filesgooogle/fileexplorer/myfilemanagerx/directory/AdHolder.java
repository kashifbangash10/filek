package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.directory;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import vocsy.ads.GoogleAds;

public class AdHolder extends BaseHolder {

    public AdHolder(Context context, ViewGroup parent) {
        super(createContainer(context));
    }

    private static FrameLayout createContainer(Context context) {
        FrameLayout layout = new FrameLayout(context);
        layout.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    public void loadAd(Context context) {
        if (vocsy.ads.AdsHandler.isAdsOn()) {
            vocsy.ads.GoogleAds.getInstance().addNativeView(context, itemView);
        } else {
            itemView.setVisibility(android.view.View.GONE);
            ViewGroup.LayoutParams params = itemView.getLayoutParams();
            if (params != null) {
                params.height = 0;
                itemView.setLayoutParams(params);
            }
        }
    }
}

