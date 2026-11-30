package android.support.car;

/* loaded from: classes.dex */
public class CarInfoManagerEmbedded extends CarInfoManager {
    public final android.car.CarInfoManager mManager;

    public CarInfoManagerEmbedded(Object obj) {
        this.mManager = (android.car.CarInfoManager) obj;
    }

    @Override // android.support.car.CarInfoManager
    public int getDriverPosition() {
        return 0;
    }

    @Override // android.support.car.CarInfoManager
    public float getEvBatteryCapacity() throws CarNotConnectedException {
        try {
            return this.mManager.getEvBatteryCapacity();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public int[] getEvConnectorTypes() throws CarNotConnectedException {
        try {
            return this.mManager.getEvConnectorTypes();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public float getFuelCapacity() throws CarNotConnectedException {
        try {
            return this.mManager.getFuelCapacity();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public int[] getFuelTypes() throws CarNotConnectedException {
        try {
            return this.mManager.getFuelTypes();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public String getHeadunitManufacturer() {
        return null;
    }

    @Override // android.support.car.CarInfoManager
    public String getHeadunitModel() {
        return null;
    }

    @Override // android.support.car.CarInfoManager
    public String getHeadunitSoftwareBuild() {
        return null;
    }

    @Override // android.support.car.CarInfoManager
    public String getHeadunitSoftwareVersion() {
        return null;
    }

    @Override // android.support.car.CarInfoManager
    public String getManufacturer() throws CarNotConnectedException {
        try {
            return this.mManager.getManufacturer();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public String getModel() throws CarNotConnectedException {
        try {
            return this.mManager.getModel();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public String getModelYear() throws CarNotConnectedException {
        try {
            return this.mManager.getModelYear();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarInfoManager
    public String getVehicleId() throws CarNotConnectedException {
        try {
            return this.mManager.getVehicleId();
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarManagerBase
    public void onCarDisconnected() {
    }
}
