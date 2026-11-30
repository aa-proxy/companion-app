package android.support.car.navigation;

import android.car.CarNotConnectedException;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.support.car.navigation.CarNavigationStatusManager;

/* loaded from: classes.dex */
public class CarNavigationStatusManagerEmbedded extends CarNavigationStatusManager {
    //public final android.car.navigation.CarNavigationStatusManager mManager;
    public final Object mManager;

    public CarNavigationStatusManagerEmbedded(Object obj) {
        //this.mManager = (android.car.navigation.CarNavigationStatusManager) obj;
        this.mManager = obj;
    }

    //public static CarNavigationInstrumentCluster convert(android.car.navigation.CarNavigationInstrumentCluster carNavigationInstrumentCluster) {
    public static CarNavigationInstrumentCluster convert(Object carNavigationInstrumentCluster) {
        if (carNavigationInstrumentCluster == null) {
            return null;
        }
        //return new CarNavigationInstrumentCluster(carNavigationInstrumentCluster.getMinIntervalMillis(), carNavigationIn0carNavigationInstrumentCluster.getExtra());
        return null;
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void addListener(CarNavigationCallback carNavigationCallback) throws android.support.car.CarNotConnectedException {
        try {
            //carNavigationCallback.onInstrumentClusterStarted(this, convert(this.mManager.getInstrumentClusterInfo()));
            carNavigationCallback.onInstrumentClusterStarted(this, convert(new Object()));
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarManagerBase
    public void onCarDisconnected() {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void removeListener() {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void sendEvent(int i, Bundle bundle) throws android.support.car.CarNotConnectedException {
        try {
            //this.mManager.sendEvent(i, bundle);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void sendNavigationStatus(int i) {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void sendNavigationTurnDistanceEvent(int i, int i2, int i3, int i4) {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void sendNavigationTurnEvent(int i, CharSequence charSequence, int i2, int i3, int i4) {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public void sendNavigationTurnEvent(int i, CharSequence charSequence, int i2, int i3, Bitmap bitmap, int i4) {
    }
}
