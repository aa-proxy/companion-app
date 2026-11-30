package b.b.b.a.a.a.h.b;

import android.support.car.hardware.CarSensorEvent;
import android.support.car.hardware.CarSensorManager;
import b.b.b.a.a.a.h.b.e.a;

/* loaded from: classes.dex */
public final class i implements a<CarSensorManager.OnSensorChangedListener>, com.google.android.gms.car.CarSensorManager.CarSensorEventListener {

    /* renamed from: a, reason: collision with root package name */
    public CarSensorManager.OnSensorChangedListener f5684a;

    /* renamed from: a, reason: collision with other field name */
    public h f2034a;

    public i(h hVar, CarSensorManager.OnSensorChangedListener onSensorChangedListener) {
        this.f5684a = onSensorChangedListener;
        this.f2034a = hVar;
    }

    /* JADX DEBUG: Return type fixed from 'java.lang.Object' to match base method */
    @Override // b.b.b.a.a.a.h.b.e.a
    public final /* synthetic */ CarSensorManager.OnSensorChangedListener a() {
        return this.f5684a;
    }

    @Override // com.google.android.gms.car.CarSensorManager.CarSensorEventListener
    public final void onSensorChanged(int i, long j, float[] fArr, byte[] bArr) {
        this.f5684a.onSensorChanged(this.f2034a, new CarSensorEvent(i, j, fArr, bArr, (long[]) null));
    }
}
