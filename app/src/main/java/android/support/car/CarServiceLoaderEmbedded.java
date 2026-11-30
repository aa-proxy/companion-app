package android.support.car;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.support.car.CarServiceLoader;
import android.support.car.content.pm.CarPackageManagerEmbedded;
import android.support.car.media.CarAudioManagerEmbedded;
import android.support.car.navigation.CarNavigationStatusManagerEmbedded;
//import android.support.car.navigation.CarNavigationStatusManagerEmbedded;

/* loaded from: classes.dex */
public class CarServiceLoaderEmbedded extends CarServiceLoader {
    public final android.car.Car mEmbeddedCar;
    public final ServiceConnection mServiceConnection;

    public CarServiceLoaderEmbedded(Context context, CarConnectionCallbackProxy carConnectionCallbackProxy, Handler handler) {
        super(context, carConnectionCallbackProxy, handler);
        this.mServiceConnection = new ServiceConnection() { // from class: android.support.car.CarServiceLoaderEmbedded.1
            @Override // android.content.ServiceConnection
            public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
                CarServiceLoaderEmbedded.this.getConnectionCallback().onConnected();
            }

            @Override // android.content.ServiceConnection
            public void onServiceDisconnected(ComponentName componentName) {
                CarServiceLoaderEmbedded.this.getConnectionCallback().onDisconnected();
            }
        };
        this.mEmbeddedCar = android.car.Car.createCar(context, this.mServiceConnection, handler);
    }

    @Override // android.support.car.CarServiceLoader
    public void connect() {
        this.mEmbeddedCar.connect();
    }

    @Override // android.support.car.CarServiceLoader
    public void disconnect() {
        this.mEmbeddedCar.disconnect();
    }

    @Override // android.support.car.CarServiceLoader
    public int getCarConnectionType() {
        return this.mEmbeddedCar.getCarConnectionType();
    }

    /* JADX WARN: Failed to restore switch over string. Please report as a decompilation issue */
    @Override // android.support.car.CarServiceLoader
    public Object getCarManager(String str) throws CarNotConnectedException {
        try {
            Object carManager = this.mEmbeddedCar.getCarManager(str);
            if (carManager == null) {
                return null;
            }
            char c2 = 65535;
            switch (str.hashCode()) {
                case -1853877803:
                    if (str.equals("car_navigation_service")) {
                        c2 = 4;
                        break;
                    }
                    break;
                case -807062458:
                    if (str.equals(Car.PACKAGE_SERVICE)) {
                        c2 = 3;
                        break;
                    }
                    break;
                case 3237038:
                    if (str.equals(Car.INFO_SERVICE)) {
                        c2 = 1;
                        break;
                    }
                    break;
                case 93166550:
                    if (str.equals(Car.AUDIO_SERVICE)) {
                        c2 = 0;
                        break;
                    }
                    break;
                case 1830376762:
                    if (str.equals(Car.APP_FOCUS_SERVICE)) {
                        c2 = 2;
                        break;
                    }
                    break;
            }
            return c2 != 0 ? c2 != 1 ? c2 != 2 ? c2 != 3 ? c2 != 4 ? carManager : new CarNavigationStatusManagerEmbedded(carManager) : new CarPackageManagerEmbedded(carManager) : new CarAppFocusManagerEmbedded(carManager) : new CarInfoManagerEmbedded(carManager) : new CarAudioManagerEmbedded(carManager);
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarServiceLoader
    public boolean isConnected() {
        return this.mEmbeddedCar.isConnected();
    }
}
