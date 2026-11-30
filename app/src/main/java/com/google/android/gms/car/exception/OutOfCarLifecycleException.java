package com.google.android.gms.car.exception;

import com.google.android.gms.car.CarNotConnectedException;

/* loaded from: classes.dex */
public final class OutOfCarLifecycleException extends CarNotConnectedException {
    public OutOfCarLifecycleException() {
    }

    public OutOfCarLifecycleException(Exception exc) {
        super(exc);
    }

    public OutOfCarLifecycleException(String str) {
        super(str);
    }

    public OutOfCarLifecycleException(String str, Throwable th) {
        super(str, th);
    }
}
