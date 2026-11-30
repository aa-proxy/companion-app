package b.b.b.a.a.a.h.b;

import android.support.car.CarInfoManager;
import com.google.android.gms.car.CarNotConnectedException;

/* loaded from: classes.dex */
public final class d extends CarInfoManager {

    /* renamed from: a, reason: collision with root package name */
    public com.google.android.gms.car.CarInfoManager.CarInfo f5677a;

    public d(com.google.android.gms.car.CarInfoManager carInfoManager) throws android.support.car.CarNotConnectedException {
        if (carInfoManager == null) {
            throw new IllegalArgumentException("carInfoManager must be non-null.");
        }
        try {
            this.f5677a = carInfoManager.loadCarInfo();
            carInfoManager.loadCarUiInfo();
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public final int getDriverPosition() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo == null) {
            throw new android.support.car.CarNotConnectedException();
        }
        int driverPosition = carInfo.getDriverPosition();
        if (driverPosition == 0) {
            return 1;
        }
        if (driverPosition != 1) {
            return driverPosition != 2 ? 0 : 3;
        }
        return 2;
    }

    @Override // android.support.car.CarInfoManager
    public final float getEvBatteryCapacity() throws android.support.car.CarNotConnectedException {
        if (this.f5677a != null) {
            return 0.0f;
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final int[] getEvConnectorTypes() throws android.support.car.CarNotConnectedException {
        if (this.f5677a != null) {
            return new int[0];
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final float getFuelCapacity() throws android.support.car.CarNotConnectedException {
        if (this.f5677a != null) {
            return 0.0f;
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final int[] getFuelTypes() throws android.support.car.CarNotConnectedException {
        if (this.f5677a != null) {
            return new int[0];
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getHeadunitManufacturer() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getManufacturer();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getHeadunitModel() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getHeadUnitModel();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getHeadunitSoftwareBuild() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getHeadUnitSoftwareBuild();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getHeadunitSoftwareVersion() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getHeadUnitSoftwareVersion();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getManufacturer() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getManufacturer();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getModel() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getModel();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getModelYear() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getModelYear();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarInfoManager
    public final String getVehicleId() throws android.support.car.CarNotConnectedException {
        com.google.android.gms.car.CarInfoManager.CarInfo carInfo = this.f5677a;
        if (carInfo != null) {
            return carInfo.getVehicleId();
        }
        throw new android.support.car.CarNotConnectedException();
    }

    @Override // android.support.car.CarManagerBase
    public final void onCarDisconnected() {
        this.f5677a = null;
    }
}
