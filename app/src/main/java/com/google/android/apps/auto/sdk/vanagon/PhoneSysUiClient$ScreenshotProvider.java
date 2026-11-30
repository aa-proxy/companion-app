package com.google.android.apps.auto.sdk.vanagon;

import android.graphics.Bitmap;
import androidx.annotation.Keep;

@Keep
/* loaded from: classes.dex */
public interface PhoneSysUiClient$ScreenshotProvider {

    @Keep
    public interface OnCompleteListener {
        void onScreenshotComplete(Bitmap bitmap);
    }

    void getScreenshot(OnCompleteListener onCompleteListener);
}
