package com.google.android.gms.car;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.IBinder;
import com.google.android.gms.car.CarActivityServiceProxy;
import com.google.android.gms.common.internal.ShowFirstParty;
import java.io.FileDescriptor;
import java.io.PrintWriter;

@ShowFirstParty
/* loaded from: classes.dex */
public abstract class d extends Service implements CarActivityServiceProxy.ServiceCallbacks {

    /* renamed from: a, reason: collision with root package name */
    public CarActivityServiceProxy f6701a;

    @Override // android.app.Service
    public void dump(FileDescriptor fileDescriptor, PrintWriter printWriter, String[] strArr) {
        this.f6701a.dump(fileDescriptor, printWriter, strArr);
    }

    @Override // com.google.android.gms.car.CarActivityServiceProxy.ServiceCallbacks
    public abstract Class<? extends c> getCarActivity();

    @Override // com.google.android.gms.car.CarActivityServiceProxy.ServiceCallbacks
    public int getHandledConfigChanges() {
        return 0;
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return this.f6701a.onBind(intent);
    }

    @Override // android.app.Service, android.content.ComponentCallbacks
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        this.f6701a.onConfigurationChanged(configuration);
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        if (this.f6701a == null) {
            try {
                this.f6701a = new b().m1329a((Context) this);
            } catch (a e) {
                throw new RuntimeException(e);
            }
        }
        this.f6701a.onCreate(this, this);
    }

    @Override // android.app.Service
    public void onDestroy() {
        this.f6701a.onDestroy();
        super.onDestroy();
    }

    @Override // android.app.Service, android.content.ComponentCallbacks
    public void onLowMemory() {
        this.f6701a.onLowMemory();
    }

    @Override // android.app.Service
    public boolean onUnbind(Intent intent) {
        return this.f6701a.onUnbind(intent);
    }
}
