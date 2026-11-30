package com.google.android.gms.car;

import com.google.android.gms.common.internal.ShowFirstParty;

@ShowFirstParty
/* loaded from: classes.dex */
public class CarNotSupportedException extends Exception {
    public CarNotSupportedException() {
    }

    public CarNotSupportedException(Exception exc) {
        super(exc);
    }

    public CarNotSupportedException(String str) {
        super(str);
    }

    public CarNotSupportedException(String str, Throwable th) {
        super(str, th);
    }
}
