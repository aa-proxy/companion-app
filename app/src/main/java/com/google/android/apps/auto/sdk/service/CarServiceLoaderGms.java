package com.google.android.apps.auto.sdk.service;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.support.car.Car;
import android.support.car.CarServiceLoader;
import androidx.annotation.Keep;

import b.b.b.a.a.a.h.b.d;
import b.b.b.a.a.a.h.b.h;
import b.b.b.a.a.a.h.c;
import com.google.android.gms.car.CarApi;
import com.google.android.gms.car.CarApiConnection;
import com.google.android.gms.car.CarAudioManager;
import com.google.android.gms.car.CarInfoManager;
import com.google.android.gms.car.CarMessageManager;
import com.google.android.gms.car.CarNavigationStatusManager;
import com.google.android.gms.car.CarNotConnectedException;
import com.google.android.gms.car.CarNotSupportedException;
import com.google.android.gms.car.CarSensorManager;
import com.google.android.gms.car.i;

@Keep
/* loaded from: classes.dex */
public class CarServiceLoaderGms extends CarServiceLoader {
    public static final String TAG = "CAR.SVC.LOADER.GMS";
    public final ApiConnectionCallbackImpl mApiConnectionCallback;
    public final com.google.android.gms.car.b mApiFactory$9HHMUR9FCTNMUPRCCKNM2RJ4E9NMIP1FCTMN6BR3C5P2UGBGD5362ORKDTP7IEO_0;
    public CarApi mCarApi;
    public final CarConnectionCallbackImpl mCarApiCallback;
    public CarApiConnection mCarApiConnection;
    public final c mUtil;

    public class CarConnectionCallbackImpl implements CarApi.CarConnectionCallback {
        public CarConnectionCallbackImpl() {
        }

        @Override
        public final void onConnected(int i) {
            CarServiceLoaderGms.this.getConnectionCallback().onConnected();
        }

        @Override
        public final void onDisconnected() {
            CarServiceLoaderGms.this.getConnectionCallback().onDisconnected();
        }
    }

    public class ApiConnectionCallbackImpl implements CarApiConnection.ApiConnectionCallback {
        public ApiConnectionCallbackImpl() {
        }

        public final void a() {
            synchronized (CarServiceLoaderGms.this) {
                CarServiceLoaderGms.this.tearDownCarApi();
            }
            CarServiceLoaderGms.this.getConnectionCallback().onDisconnected();
        }

        @Override
        public final void onConnected() {
            synchronized (CarServiceLoaderGms.this) {
                if (CarServiceLoaderGms.this.mCarApiConnection == null) {
                    return;
                }

                CarServiceLoaderGms.this.tearDownCarApi();
                CarServiceLoaderGms.this.mCarApi =
                        CarServiceLoaderGms.this.mCarApiConnection.getCarApi();

                if (!CarServiceLoaderGms.this.mCarApi.isConnectedToCar()) {
                    CarServiceLoaderGms.this.getConnectionCallback().onDisconnected();
                    return;
                }

                CarServiceLoaderGms.this.mCarApi.registerCarConnectionListener(
                        CarServiceLoaderGms.this.mCarApiCallback
                );
            }
        }

        @Override
        public final void onConnectionFailed() {
            a();
        }

        @Override
        public final void onConnectionSuspended() {
            a();
        }
    }

    public CarServiceLoaderGms(
            Context context,
            CarConnectionCallbackProxy carConnectionCallbackProxy,
            Handler handler
    ) {
        super(context, carConnectionCallbackProxy, handler);

        this.mApiConnectionCallback = new ApiConnectionCallbackImpl();
        this.mApiFactory$9HHMUR9FCTNMUPRCCKNM2RJ4E9NMIP1FCTMN6BR3C5P2UGBGD5362ORKDTP7IEO_0 =
                new com.google.android.gms.car.b();
        this.mCarApiCallback = new CarConnectionCallbackImpl();
        this.mUtil = new c();

        try {
            i.a(context);
        } catch (Exception e) {
            throw new IllegalArgumentException("A valid Android Auto package must be installed", e);
        }
    }

    private synchronized void createApiConnectionInstance() {
        tearDownCarApiConnection();
        try {
            this.mCarApiConnection = this.mApiFactory$9HHMUR9FCTNMUPRCCKNM2RJ4E9NMIP1FCTMN6BR3C5P2UGBGD5362ORKDTP7IEO_0.a(getContext(), this.mApiConnectionCallback, getEventHandler().getLooper());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /* JADX WARN: Failed to restore switch over string. Please report as a decompilation issue */
    private synchronized Object getCarManagerInternal(String str) throws android.support.car.CarNotConnectedException {
        char c2 = 65535;
        try {
            switch (str.hashCode()) {
                case -1853877803:
                    if (str.equals("car_navigation_service")) {
                        c2 = 4;
                        break;
                    }
                    break;
                case -1527548130:
                    if (str.equals("vec_loader")) {
                        c2 = 5;
                        break;
                    }
                    break;
                case -905948230:
                    if (str.equals(Car.SENSOR_SERVICE)) {
                        c2 = 2;
                        break;
                    }
                    break;
                case 3237038:
                    if (str.equals(Car.INFO_SERVICE)) {
                        c2 = 0;
                        break;
                    }
                    break;
                case 93166550:
                    if (str.equals(Car.AUDIO_SERVICE)) {
                        c2 = 1;
                        break;
                    }
                    break;
                case 1830376762:
                    if (str.equals(Car.APP_FOCUS_SERVICE)) {
                        c2 = 3;
                        break;
                    }
                    break;
            }
            if (c2 == 0) {
                return new d((CarInfoManager) this.mCarApi.getCarManager(str));
            }
            if (c2 == 1) {
                return new b.b.b.a.a.a.h.b.a.a((AudioManager) getContext().getSystemService(Car.AUDIO_SERVICE), (CarAudioManager) this.mCarApi.getCarManager(str));
            }
            if (c2 == 2) {
                return new h((CarSensorManager) this.mCarApi.getCarManager(str));
            }
            if (c2 == 3) {
                return new b.b.b.a.a.a.h.b.b((CarMessageManager) this.mCarApi.getCarManager(str));
            }
            if (c2 == 4) {
                return new b.b.b.a.a.a.h.b.c.a((CarNavigationStatusManager) this.mCarApi.getCarManager(str));
            }
            if (c2 != 5) {
                return this.mUtil.a();
            }
            return new b.b.b.a.a.a.h.a(this.mCarApi);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        } catch (CarNotSupportedException unused) {
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public synchronized void tearDownCarApi() {
        if (this.mCarApi != null && this.mCarApiCallback != null) {
            try {
                this.mCarApi.unregisterCarConnectionListener(this.mCarApiCallback);
            } catch (IllegalArgumentException | IllegalStateException unused) {
            }
        }
        this.mCarApi = null;
    }

    private synchronized void tearDownCarApiConnection() {
        if (this.mCarApiConnection != null) {
            this.mCarApiConnection.disconnect();
        }
        this.mCarApiConnection = null;
    }

    @Override // android.support.car.CarServiceLoader
    public synchronized void connect() {
        if (isConnected()) {
            return;
        }
        createApiConnectionInstance();
        this.mCarApiConnection.connect();
    }

    @Override // android.support.car.CarServiceLoader
    public synchronized void disconnect() {
        tearDownCarApi();
        tearDownCarApiConnection();
    }

    @Override // android.support.car.CarServiceLoader
    public synchronized int getCarConnectionType() throws android.support.car.CarNotConnectedException {
        int i;
        if (!isConnected()) {
            throw new android.support.car.CarNotConnectedException();
        }
        try {
            int carConnectionType = this.mCarApi.getCarConnectionType();
            if (carConnectionType == 0) {
                i = 0;
            } else {
                if (carConnectionType == 1) {
                    return 1;
                }
                if (carConnectionType == 2) {
                    return 2;
                }
                if (carConnectionType == 3) {
                    return 3;
                }
                if (carConnectionType == 4) {
                    return 4;
                }
                i = -1;
            }
            return i;
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarServiceLoader
    public synchronized Object getCarManager(String str) throws android.support.car.CarNotConnectedException {
        if (!isConnected()) {
            throw new android.support.car.CarNotConnectedException();
        }
        Object value = null;
        try {
            value = getCarManagerInternal(str);
        } catch (android.support.car.CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
        return value;
    }

    public synchronized boolean isApiNull() {
        return this.mCarApi == null;
    }

    @Override // android.support.car.CarServiceLoader
    public synchronized boolean isConnected() {
        boolean z = false;
        if (this.mCarApi != null) {
            z = this.mCarApi.isConnectedToCar();
        }
        return z;
    }
}
