package android.support.car;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/* loaded from: classes.dex */
public abstract class CarInfoManager implements CarManagerBase {
    public static final int DRIVER_SIDE_CENTER = 3;
    public static final int DRIVER_SIDE_LEFT = 1;
    public static final int DRIVER_SIDE_RIGHT = 2;
    public static final int DRIVER_SIDE_UNKNOWN = 0;

    @Retention(RetentionPolicy.SOURCE)
    public @interface DriverSide {
    }

    public abstract int getDriverPosition() throws CarNotConnectedException;

    public abstract float getEvBatteryCapacity() throws CarNotConnectedException;

    public abstract int[] getEvConnectorTypes() throws CarNotConnectedException;

    public abstract float getFuelCapacity() throws CarNotConnectedException;

    public abstract int[] getFuelTypes() throws CarNotConnectedException;

    public abstract String getHeadunitManufacturer() throws CarNotConnectedException;

    public abstract String getHeadunitModel() throws CarNotConnectedException;

    public abstract String getHeadunitSoftwareBuild() throws CarNotConnectedException;

    public abstract String getHeadunitSoftwareVersion() throws CarNotConnectedException;

    public abstract String getManufacturer() throws CarNotConnectedException;

    public abstract String getModel() throws CarNotConnectedException;

    public abstract String getModelYear() throws CarNotConnectedException;

    public abstract String getVehicleId() throws CarNotConnectedException;
}
