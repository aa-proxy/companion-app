package b.b.b.a.a.a.h.b.c;

import android.support.car.navigation.CarNavigationInstrumentCluster;
import android.support.car.navigation.CarNavigationStatusManager;

/* loaded from: classes.dex */
public final class b implements com.google.android.gms.car.CarNavigationStatusManager.CarNavigationStatusListener {

    /* renamed from: a, reason: collision with root package name */
    public CarNavigationInstrumentCluster f5676a;

    /* renamed from: a, reason: collision with other field name */
    public CarNavigationStatusManager.CarNavigationCallback f2026a;

    /* renamed from: a, reason: collision with other field name */
    public a f2027a;

    public b(a aVar) {
        this.f2027a = aVar;
    }

    @Override // com.google.android.gms.car.CarNavigationStatusManager.CarNavigationStatusListener
    public final void onStart(int i, int i2, int i3, int i4, int i5) {
        this.f5676a = i2 == 1 ? CarNavigationInstrumentCluster.createCustomImageCluster(i, i3, i4, i5) : CarNavigationInstrumentCluster.createCluster(i);
        CarNavigationStatusManager.CarNavigationCallback carNavigationCallback = this.f2026a;
        if (carNavigationCallback != null) {
            carNavigationCallback.onInstrumentClusterStarted(this.f2027a, this.f5676a);
        }
    }

    @Override // com.google.android.gms.car.CarNavigationStatusManager.CarNavigationStatusListener
    public final void onStop() {
        CarNavigationStatusManager.CarNavigationCallback carNavigationCallback = this.f2026a;
        if (carNavigationCallback != null) {
            carNavigationCallback.onInstrumentClusterStopped(this.f2027a);
        }
    }
}
