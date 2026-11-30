package android.support.car.hardware;

import android.location.Location;
import android.os.SystemClock;

/* loaded from: classes.dex */
public class CarSensorEvent {
    public static final int DRIVE_STATUS_FULLY_RESTRICTED = 31;
    public static final int DRIVE_STATUS_LIMIT_MESSAGE_LEN = 16;
    public static final int DRIVE_STATUS_NO_CONFIG = 8;
    public static final int DRIVE_STATUS_NO_KEYBOARD_INPUT = 2;
    public static final int DRIVE_STATUS_NO_VIDEO = 1;
    public static final int DRIVE_STATUS_NO_VOICE_INPUT = 4;
    public static final int DRIVE_STATUS_UNRESTRICTED = 0;
    public static final float[] EMPTY_FLOAT_ARRAY = new float[0];
    public static final int[] EMPTY_INT_ARRAY = new int[0];
    public static final long[] EMPTY_LONG_ARRAY = new long[0];
    public static final int GEAR_DRIVE = 100;
    public static final int GEAR_EIGHTH = 8;
    public static final int GEAR_FIFTH = 5;
    public static final int GEAR_FIRST = 1;
    public static final int GEAR_FOURTH = 4;
    public static final int GEAR_NEUTRAL = 0;
    public static final int GEAR_NINTH = 9;
    public static final int GEAR_PARK = 101;
    public static final int GEAR_REVERSE = 102;
    public static final int GEAR_SECOND = 2;
    public static final int GEAR_SEVENTH = 7;
    public static final int GEAR_SIXTH = 6;
    public static final int GEAR_TENTH = 10;
    public static final int GEAR_THIRD = 3;
    public static final int INDEX_ACCELEROMETER_X = 0;
    public static final int INDEX_ACCELEROMETER_Y = 1;
    public static final int INDEX_ACCELEROMETER_Z = 2;
    public static final int INDEX_COMPASS_BEARING = 0;
    public static final int INDEX_COMPASS_PITCH = 1;
    public static final int INDEX_COMPASS_ROLL = 2;
    public static final int INDEX_ENVIRONMENT_PRESSURE = 1;
    public static final int INDEX_ENVIRONMENT_TEMPERATURE = 0;
    public static final int INDEX_GPS_SATELLITE_ARRAY_FLOAT_INTERVAL = 4;
    public static final int INDEX_GPS_SATELLITE_ARRAY_FLOAT_OFFSET = 0;
    public static final int INDEX_GPS_SATELLITE_ARRAY_INT_INTERVAL = 1;
    public static final int INDEX_GPS_SATELLITE_ARRAY_INT_OFFSET = 2;
    public static final int INDEX_GPS_SATELLITE_AZIMUTH_OFFSET = 2;
    public static final int INDEX_GPS_SATELLITE_ELEVATION_OFFSET = 3;
    public static final int INDEX_GPS_SATELLITE_NUMBER_IN_USE = 0;
    public static final int INDEX_GPS_SATELLITE_NUMBER_IN_VIEW = 1;
    public static final int INDEX_GPS_SATELLITE_PRN_OFFSET = 0;
    public static final int INDEX_GPS_SATELLITE_SNR_OFFSET = 1;
    public static final int INDEX_GYROSCOPE_X = 0;
    public static final int INDEX_GYROSCOPE_Y = 1;
    public static final int INDEX_GYROSCOPE_Z = 2;
    public static final int INDEX_LOCATION_ACCURACY = 2;
    public static final int INDEX_LOCATION_ALTITUDE = 3;
    public static final int INDEX_LOCATION_BEARING = 5;
    public static final int INDEX_LOCATION_LATITUDE = 0;
    public static final int INDEX_LOCATION_LATITUDE_INTS = 1;
    public static final int INDEX_LOCATION_LONGITUDE = 1;
    public static final int INDEX_LOCATION_LONGITUDE_INTS = 2;
    public static final int INDEX_LOCATION_MAX = 5;
    public static final int INDEX_LOCATION_SPEED = 4;
    public static final int INDEX_WHEEL_DISTANCE_FRONT_LEFT = 1;
    public static final int INDEX_WHEEL_DISTANCE_FRONT_RIGHT = 2;
    public static final int INDEX_WHEEL_DISTANCE_REAR_LEFT = 4;
    public static final int INDEX_WHEEL_DISTANCE_REAR_RIGHT = 3;
    public static final int INDEX_WHEEL_DISTANCE_RESET_COUNT = 0;
    public static final long MILLI_IN_NANOS = 1000000;
    public final float[] floatValues;
    public final int[] intValues;
    public final long[] longValues;
    public final int sensorType;
    public final long timestamp;
    public final int intOffset = 2;
    public final int intInterval = 1;
    public final int floatOffset = 0;
    public final int floatInterval = 4;

    public static class AccelerometerData {
        public final long timestamp;
        public final float x;
        public final float y;
        public final float z;

        public AccelerometerData(long j, float f, float f2, float f3) {
            this.timestamp = j;
            this.x = f;
            this.y = f2;
            this.z = f3;
        }
    }

    public static class CarAbsActiveData {
        public final boolean absIsActive;
        public final long timestamp;

        public CarAbsActiveData(long j, boolean z) {
            this.timestamp = j;
            this.absIsActive = z;
        }
    }

    public static class CarEngineOilLevelData {
        public final int engineOilLevel;
        public final long timestamp;

        public CarEngineOilLevelData(long j, int i) {
            this.timestamp = j;
            this.engineOilLevel = i;
        }
    }

    public static class CarEvBatteryChargeRateData {
        public final float evChargeRate;
        public final long timestamp;

        public CarEvBatteryChargeRateData(long j, float f) {
            this.timestamp = j;
            this.evChargeRate = f;
        }
    }

    public static class CarEvBatteryLevelData {
        public final float evBatteryLevel;
        public final long timestamp;

        public CarEvBatteryLevelData(long j, float f) {
            this.timestamp = j;
            this.evBatteryLevel = f;
        }
    }

    public static class CarEvChargePortConnectedData {
        public final boolean evChargePortIsConnected;
        public final long timestamp;

        public CarEvChargePortConnectedData(long j, boolean z) {
            this.timestamp = j;
            this.evChargePortIsConnected = z;
        }
    }

    public static class CarEvChargePortOpenData {
        public final boolean evChargePortIsOpen;
        public final long timestamp;

        public CarEvChargePortOpenData(long j, boolean z) {
            this.timestamp = j;
            this.evChargePortIsOpen = z;
        }
    }

    public static class CarFuelDoorOpenData {
        public final boolean fuelDoorIsOpen;
        public final long timestamp;

        public CarFuelDoorOpenData(long j, boolean z) {
            this.timestamp = j;
            this.fuelDoorIsOpen = z;
        }
    }

    public static class CarSpeedData {
        public final float carSpeed;
        public final long timestamp;

        public CarSpeedData(long j, float f) {
            this.timestamp = j;
            this.carSpeed = f;
        }
    }

    public static class CarTractionControlActiveData {
        public final long timestamp;
        public final boolean tractionControlIsActive;

        public CarTractionControlActiveData(long j, boolean z) {
            this.timestamp = j;
            this.tractionControlIsActive = z;
        }
    }

    public static class CarWheelTickDistanceData {
        public final long frontLeftWheelDistanceMm;
        public final long frontRightWheelDistanceMm;
        public final long rearLeftWheelDistanceMm;
        public final long rearRightWheelDistanceMm;
        public final long sensorResetCount;
        public final long timestamp;

        public CarWheelTickDistanceData(long j, long j2, long j3, long j4, long j5, long j6) {
            this.timestamp = j;
            this.sensorResetCount = j2;
            this.frontLeftWheelDistanceMm = j3;
            this.frontRightWheelDistanceMm = j4;
            this.rearRightWheelDistanceMm = j5;
            this.rearLeftWheelDistanceMm = j6;
        }
    }

    public static class CompassData {
        public final float bearing;
        public final float pitch;
        public final float roll;
        public final long timestamp;

        public CompassData(long j, float f, float f2, float f3) {
            this.timestamp = j;
            this.bearing = f;
            this.pitch = f2;
            this.roll = f3;
        }
    }

    public static class DrivingStatusData {
        public final int status;
        public final long timestamp;

        public DrivingStatusData(long j, int i) {
            this.timestamp = j;
            this.status = i;
        }

        public boolean isConfigurationRestricted() {
            return 8 == (this.status & 8);
        }

        public boolean isFullyRestricted() {
            return 31 == (this.status & 31);
        }

        public boolean isKeyboardRestricted() {
            return 2 == (this.status & 2);
        }

        public boolean isMessageLengthRestricted() {
            return 16 == (this.status & 16);
        }

        public boolean isVideoRestricted() {
            return 1 == (this.status & 1);
        }

        public boolean isVoiceRestricted() {
            return 4 == (this.status & 4);
        }
    }

    public static class EnvironmentData {
        public final float pressure;
        public final float temperature;
        public final long timestamp;

        public EnvironmentData(long j, float f, float f2) {
            this.timestamp = j;
            this.temperature = f;
            this.pressure = f2;
        }
    }

    public static class FuelLevelData {
        public final float level;
        public final long timestamp;

        public FuelLevelData(long j, float f) {
            this.timestamp = j;
            this.level = f;
        }
    }

    public static class GearData {
        public final int gear;
        public final long timestamp;

        public GearData(long j, int i) {
            this.timestamp = j;
            this.gear = i;
        }
    }

    public static class GpsSatelliteData {
        public final float[] azimuth;
        public final float[] elevation;
        public final int numberInUse;
        public final int numberInView;
        public final int[] prn;
        public final float[] snr;
        public final long timestamp;
        public final boolean[] usedInFix;

        public GpsSatelliteData(long j, int i, int i2, boolean[] zArr, int[] iArr, float[] fArr, float[] fArr2, float[] fArr3) {
            this.timestamp = j;
            this.numberInUse = i;
            this.numberInView = i2;
            this.usedInFix = zArr;
            this.prn = iArr;
            this.snr = fArr;
            this.azimuth = fArr2;
            this.elevation = fArr3;
        }
    }

    public static class GyroscopeData {
        public final long timestamp;
        public final float x;
        public final float y;
        public final float z;

        public GyroscopeData(long j, float f, float f2, float f3) {
            this.timestamp = j;
            this.x = f;
            this.y = f2;
            this.z = f3;
        }
    }

    public static class NightData {
        public final boolean isNightMode;
        public final long timestamp;

        public NightData(long j, boolean z) {
            this.timestamp = j;
            this.isNightMode = z;
        }
    }

    public static class OdometerData {
        public final float kms;
        public final long timestamp;

        public OdometerData(long j, float f) {
            this.timestamp = j;
            this.kms = f;
        }
    }

    public static class ParkingBrakeData {
        public final boolean isEngaged;
        public final long timestamp;

        public ParkingBrakeData(long j, boolean z) {
            this.timestamp = j;
            this.isEngaged = z;
        }
    }

    public static class RpmData {
        public final float rpm;
        public final long timestamp;

        public RpmData(long j, float f) {
            this.timestamp = j;
            this.rpm = f;
        }
    }

    public CarSensorEvent(int i, long j, int i2, int i3, int i4) {
        this.sensorType = i;
        this.timestamp = j;
        this.floatValues = new float[i2];
        this.intValues = new int[i3];
        this.longValues = new long[i4];
    }

    public CarSensorEvent(int i, long j, float[] fArr, byte[] bArr, long[] jArr) {
        this.sensorType = i;
        this.timestamp = j;
        this.floatValues = fArr == null ? EMPTY_FLOAT_ARRAY : fArr;
        if (bArr == null) {
            this.intValues = EMPTY_INT_ARRAY;
        } else {
            this.intValues = new int[bArr.length];
            for (int i2 = 0; i2 < bArr.length; i2++) {
                this.intValues[i2] = bArr[i2];
            }
        }
        this.longValues = jArr == null ? EMPTY_LONG_ARRAY : jArr;
    }

    public CarSensorEvent(int i, long j, float[] fArr, int[] iArr, long[] jArr) {
        this.sensorType = i;
        this.timestamp = j;
        this.floatValues = fArr == null ? EMPTY_FLOAT_ARRAY : fArr;
        this.intValues = iArr == null ? EMPTY_INT_ARRAY : iArr;
        this.longValues = jArr == null ? EMPTY_LONG_ARRAY : jArr;
    }

    private void checkType(int i) {
        if (this.sensorType != i) {
            throw new UnsupportedOperationException(String.format("Invalid sensor type: expected %d, got %d", Integer.valueOf(i), Integer.valueOf(this.sensorType)));
        }
    }

    public AccelerometerData getAccelerometerData() {
        checkType(14);
        float[] fArr = this.floatValues;
        return new AccelerometerData(this.timestamp, fArr[0], fArr[1], fArr[2]);
    }

    public CarAbsActiveData getCarAbsActiveData() {
        checkType(24);
        return new CarAbsActiveData(this.timestamp, this.intValues[0] == 1);
    }

    public CarEngineOilLevelData getCarEngineOilLevelData() {
        checkType(32);
        int[] iArr = this.intValues;
        return new CarEngineOilLevelData(this.timestamp, iArr != null ? iArr[0] : 4);
    }

    public CarEvBatteryChargeRateData getCarEvBatteryChargeRateData() {
        checkType(31);
        float[] fArr = this.floatValues;
        return new CarEvBatteryChargeRateData(this.timestamp, fArr != null ? fArr[0] : 0.0f);
    }

    public CarEvBatteryLevelData getCarEvBatteryLevelData() {
        checkType(28);
        float[] fArr = this.floatValues;
        return new CarEvBatteryLevelData(this.timestamp, (fArr == null || fArr[0] < 0.0f) ? -1.0f : fArr[0]);
    }

    public CarEvChargePortConnectedData getCarEvChargePortConnectedData() {
        checkType(30);
        return new CarEvChargePortConnectedData(this.timestamp, this.intValues[0] == 1);
    }

    public CarEvChargePortOpenData getCarEvChargePortOpenData() {
        checkType(29);
        return new CarEvChargePortOpenData(this.timestamp, this.intValues[0] == 1);
    }

    public CarFuelDoorOpenData getCarFuelDoorOpenData() {
        checkType(27);
        return new CarFuelDoorOpenData(this.timestamp, this.intValues[0] == 1);
    }

    public CarSpeedData getCarSpeedData() {
        checkType(2);
        return new CarSpeedData(this.timestamp, this.floatValues[0]);
    }

    public CarTractionControlActiveData getCarTractionControlActiveData() {
        checkType(25);
        return new CarTractionControlActiveData(this.timestamp, this.intValues[0] == 1);
    }

    public CarWheelTickDistanceData getCarWheelTickDistanceData() {
        checkType(23);
        long[] jArr = this.longValues;
        return new CarWheelTickDistanceData(this.timestamp, jArr[0], jArr[1], jArr[2], jArr[3], jArr[4]);
    }

    public CompassData getCompassData() {
        checkType(1);
        float[] fArr = this.floatValues;
        return new CompassData(0L, fArr[0], fArr[1], fArr[2]);
    }

    public DrivingStatusData getDrivingStatusData() {
        checkType(11);
        return new DrivingStatusData(this.timestamp, this.intValues[0]);
    }

    public EnvironmentData getEnvironmentData() {
        checkType(12);
        float[] fArr = this.floatValues;
        return new EnvironmentData(this.timestamp, fArr[0], fArr[1]);
    }

    public FuelLevelData getFuelLevelData() {
        checkType(5);
        float[] fArr = this.floatValues;
        return new FuelLevelData(this.timestamp, (fArr == null || fArr[0] < 0.0f) ? -1.0f : fArr[0]);
    }

    public GearData getGearData() {
        checkType(7);
        return new GearData(this.timestamp, this.intValues[0]);
    }

    public GpsSatelliteData getGpsSatelliteData(boolean z) {
        boolean[] zArr;
        int[] iArr;
        float[] fArr;
        float[] fArr2;
        float[] fArr3;
        checkType(17);
        int[] iArr2 = this.intValues;
        int i = iArr2[0];
        int i2 = iArr2[1];
        if (!z || i2 < 0) {
            zArr = null;
            iArr = null;
            fArr = null;
            fArr2 = null;
            fArr3 = null;
        } else {
            int length = (this.floatValues.length - 0) / 4;
            boolean[] zArr2 = new boolean[length];
            int[] iArr3 = new int[length];
            float[] fArr4 = new float[length];
            float[] fArr5 = new float[length];
            float[] fArr6 = new float[length];
            for (int i3 = 0; i3 < length; i3++) {
                int i4 = (i3 * 4) + 0;
                zArr2[i3] = this.intValues[(i3 * 1) + 2] != 0;
                iArr3[i3] = Math.round(this.floatValues[i4 + 0]);
                float[] fArr7 = this.floatValues;
                fArr4[i3] = fArr7[i4 + 1];
                fArr5[i3] = fArr7[i4 + 2];
                fArr6[i3] = fArr7[i4 + 3];
            }
            fArr = fArr4;
            fArr2 = fArr5;
            fArr3 = fArr6;
            zArr = zArr2;
            iArr = iArr3;
        }
        return new GpsSatelliteData(this.timestamp, i, i2, zArr, iArr, fArr, fArr2, fArr3);
    }

    public GyroscopeData getGyroscopeData() {
        checkType(18);
        float[] fArr = this.floatValues;
        return new GyroscopeData(this.timestamp, fArr[0], fArr[1], fArr[2]);
    }

    public Location getLocation(Location location) {
        checkType(10);
        if (location == null) {
            location = new Location("Car-GPS");
        }
        int i = this.intValues[0];
        if ((i & 1) != 0) {
            location.setLatitude(this.intValues[1] * 1.0E-7d);
        }
        if ((i & 2) != 0) {
            location.setLongitude(this.intValues[2] * 1.0E-7d);
        }
        if ((i & 4) != 0) {
            location.setAccuracy(this.floatValues[2]);
        }
        if ((i & 8) != 0) {
            location.setAltitude(this.floatValues[3]);
        }
        if ((i & 16) != 0) {
            location.setSpeed(this.floatValues[4]);
        }
        if ((i & 32) != 0) {
            location.setBearing(this.floatValues[5]);
        }
        location.setElapsedRealtimeNanos(this.timestamp);
        location.setTime(System.currentTimeMillis() - ((SystemClock.elapsedRealtimeNanos() - this.timestamp) / MILLI_IN_NANOS));
        return location;
    }

    public NightData getNightData() {
        checkType(9);
        return new NightData(this.timestamp, this.intValues[0] == 1);
    }

    public OdometerData getOdometerData() {
        checkType(4);
        return new OdometerData(this.timestamp, this.floatValues[0]);
    }

    public ParkingBrakeData getParkingBrakeData() {
        checkType(6);
        return new ParkingBrakeData(this.timestamp, this.intValues[0] == 1);
    }

    public RpmData getRpmData() {
        checkType(3);
        return new RpmData(this.timestamp, this.floatValues[0]);
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(CarSensorEvent.class.getName() + "[");
        sb.append("type:" + Integer.toHexString(this.sensorType));
        float[] fArr = this.floatValues;
        if (fArr != null && fArr.length > 0) {
            sb.append(" float values:");
            for (float f : this.floatValues) {
                sb.append(" " + f);
            }
        }
        int[] iArr = this.intValues;
        if (iArr != null && iArr.length > 0) {
            sb.append(" int values:");
            for (int i : this.intValues) {
                sb.append(" " + i);
            }
        }
        long[] jArr = this.longValues;
        if (jArr != null && jArr.length > 0) {
            sb.append(" long values:");
            for (long j : this.longValues) {
                sb.append(" " + j);
            }
        }
        sb.append("]");
        return sb.toString();
    }
}
