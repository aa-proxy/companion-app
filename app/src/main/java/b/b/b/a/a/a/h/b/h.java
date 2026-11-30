package b.b.b.a.a.a.h.b;

import android.support.car.hardware.CarSensorConfig;
import android.support.car.hardware.CarSensorEvent;
import android.support.car.hardware.CarSensorManager;
import b.b.b.a.a.a.h.b.e.c;
import com.google.android.gms.car.CarNotConnectedException;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public final class h extends CarSensorManager {

    /* renamed from: a, reason: collision with root package name */
    public c<android.support.car.hardware.CarSensorManager.OnSensorChangedListener, i> f5683a = new c(new g(this));

    /* renamed from: a, reason: collision with other field name */
    public final com.google.android.gms.car.CarSensorManager f2031a;

    /* renamed from: a, reason: collision with other field name */
    public ArrayList<Integer> f2032a;

    /* renamed from: a, reason: collision with other field name */
    public int[] f2033a;

    public h(com.google.android.gms.car.CarSensorManager carSensorManager) {
        this.f2031a = carSensorManager;
    }

    public final List<Integer> a() throws android.support.car.CarNotConnectedException {
        ArrayList<Integer> arrayList = this.f2032a;
        if (arrayList != null) {
            return arrayList;
        }
        this.f2032a = new ArrayList<>();
        try {
            int[] supportedSensors = this.f2031a.getSupportedSensors();
            if (supportedSensors != null) {
                for (int i : supportedSensors) {
                    this.f2032a.add(Integer.valueOf(i));
                }
            }
            return this.f2032a;
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final boolean addListener(OnSensorChangedListener onSensorChangedListener, int i, int i2) throws android.support.car.CarNotConnectedException {
        if (!isSensorSupported(i)) {
            return false;
        }
        try {
            return this.f2031a.registerListener((i) this.f5683a.a(Integer.valueOf(i), onSensorChangedListener), i, i2);
        } catch (CarNotConnectedException e) {
            this.f5683a.b(Integer.valueOf(i), onSensorChangedListener);
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final CarSensorEvent getLatestSensorEvent(int i) throws android.support.car.CarNotConnectedException {
        try {
            com.google.android.gms.car.CarSensorManager.RawEventData latestSensorEvent = this.f2031a.getLatestSensorEvent(i);
            return new CarSensorEvent(latestSensorEvent.sensorType, latestSensorEvent.timeStamp, latestSensorEvent.floatValues, latestSensorEvent.byteValues, (long[]) null);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final CarSensorConfig getSensorConfig(int i) {
        throw new UnsupportedOperationException("getSensorConfig not supported in projection");
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final int[] getSupportedSensors() throws android.support.car.CarNotConnectedException {
        if (this.f2033a == null) {
            List<Integer> a2 = a();
            this.f2033a = new int[a2.size()];
            for (int i = 0; i < a2.size(); i++) {
                this.f2033a[i] = a2.get(i).intValue();
            }
        }
        return this.f2033a;
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final boolean isSensorSupported(int i) throws android.support.car.CarNotConnectedException {
        return a().contains(Integer.valueOf(i));
    }

    @Override // android.support.car.CarManagerBase
    public final void onCarDisconnected() {
        c<OnSensorChangedListener, i> cVar = this.f5683a;
        synchronized (cVar.f5680b) {
            cVar.f5680b.clear();
            cVar.f2028a.clear();
        }
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final void removeListener(OnSensorChangedListener onSensorChangedListener) {
        this.f2031a.unregisterListener((i) this.f5683a.a(onSensorChangedListener));
    }

    @Override // android.support.car.hardware.CarSensorManager
    public final void removeListener(OnSensorChangedListener onSensorChangedListener, int i) {
        this.f2031a.unregisterListener((i) this.f5683a.b(Integer.valueOf(i), onSensorChangedListener), i);
    }
}
