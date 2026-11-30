package android.support.car.content.pm;

import android.car.CarNotConnectedException;

/* loaded from: classes.dex */
public class CarPackageManagerEmbedded extends CarPackageManager {
    public final android.car.content.pm.CarPackageManager mManager;

    public CarPackageManagerEmbedded(Object obj) {
        this.mManager = (android.car.content.pm.CarPackageManager) obj;
    }

    public android.car.content.pm.CarPackageManager getManager() {
        return this.mManager;
    }

    @Override // android.support.car.content.pm.CarPackageManager
    public boolean isActivityAllowedWhileDriving(String str, String str2) throws android.support.car.CarNotConnectedException {
        try {
            return this.mManager.isActivityDistractionOptimized(str, str2);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.content.pm.CarPackageManager
    public boolean isServiceAllowedWhileDriving(String str, String str2) throws android.support.car.CarNotConnectedException {
        try {
            return this.mManager.isServiceDistractionOptimized(str, str2);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarManagerBase
    public void onCarDisconnected() {
    }
}
