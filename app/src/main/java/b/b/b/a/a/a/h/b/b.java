package b.b.b.a.a.a.h.b;

import android.support.car.CarAppFocusManager;
import com.google.android.gms.car.CarMessageManager;
import com.google.android.gms.car.CarNotConnectedException;

/* loaded from: classes.dex */
public final class b extends CarAppFocusManager {

    /* renamed from: a, reason: collision with root package name */
    public final f f5674a = new f(this);

    /* renamed from: a, reason: collision with other field name */
    public CarMessageManager f2024a;

    public b(CarMessageManager carMessageManager) {
        this.f2024a = carMessageManager;
        this.f2024a.registerMessageListener(this.f5674a);
    }

    public static int a(int i) {
        if (i == 0) {
            return 2;
        }
        if (i == 1) {
            return 1;
        }
        StringBuilder sb = new StringBuilder(28);
        sb.append("Unknown category ");
        sb.append(i);
        sb.toString();
        throw new IllegalArgumentException("invalid category type");
    }

    public static int b(int i) {
        if (i == 1) {
            return 1;
        }
        if (i == 2) {
            return 0;
        }
        StringBuilder sb = new StringBuilder(27);
        sb.append("Unknown appType ");
        sb.append(i);
        sb.toString();
        throw new IllegalArgumentException("invalid app type");
    }

    public final void a(int i, boolean z) throws CarNotConnectedException {
        CarMessageManager carMessageManager = this.f2024a;
        int i2 = 1;
        if (i != 0 && i != 1) {
            StringBuilder sb = new StringBuilder(27);
            sb.append("Unknown appType ");
            sb.append(i);
            sb.toString();
            throw new IllegalArgumentException("invalid category");
        }
        if (i != 0) {
            if (i != 1) {
                StringBuilder sb2 = new StringBuilder(28);
                sb2.append("Unknown category ");
                sb2.append(i);
                sb2.toString();
                throw new IllegalArgumentException("invalid category");
            }
            if (!z) {
                i2 = 0;
            }
        } else if (!z) {
            i2 = 2;
        }
        carMessageManager.sendIntegerMessage(i, 0, i2);
    }

    @Override // android.support.car.CarAppFocusManager
    public final void abandonAppFocus(OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        synchronized (this.f5674a) {
            for (Integer num : this.f5674a.a(onAppFocusOwnershipCallback)) {
                try {
                    a(num.intValue(), false);
                    this.f2024a.releaseCategory(num.intValue());
                } catch (CarNotConnectedException | IllegalStateException unused) {
                }
            }
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public final void abandonAppFocus(OnAppFocusOwnershipCallback onAppFocusOwnershipCallback, int i) {
        int b2 = b(i);
        synchronized (this.f5674a) {
            if (this.f5674a.a(b2) == onAppFocusOwnershipCallback) {
                this.f5674a.m921a(b2, onAppFocusOwnershipCallback);
                try {
                    a(b2, false);
                    this.f2024a.releaseCategory(b2);
                } catch (CarNotConnectedException | IllegalStateException unused) {
                }
            }
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public final void addFocusListener(OnAppFocusChangedListener onAppFocusChangedListener, int i) {
        this.f5674a.b(b(i), onAppFocusChangedListener);
    }

    @Override // android.support.car.CarAppFocusManager
    public final boolean isOwningFocus(int i, OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        return this.f5674a.a(onAppFocusOwnershipCallback, b(i));
    }

    @Override // android.support.car.CarManagerBase
    public final void onCarDisconnected() {
    }

    @Override // android.support.car.CarAppFocusManager
    public final void removeFocusListener(OnAppFocusChangedListener onAppFocusChangedListener) {
        this.f5674a.a(onAppFocusChangedListener);
    }

    @Override // android.support.car.CarAppFocusManager
    public final void removeFocusListener(OnAppFocusChangedListener onAppFocusChangedListener, int i) {
        this.f5674a.a(b(i), onAppFocusChangedListener);
    }

    @Override // android.support.car.CarAppFocusManager
    public final int requestAppFocus(int i, OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) throws android.support.car.CarNotConnectedException {
        if (onAppFocusOwnershipCallback == null) {
            throw new IllegalArgumentException("null listener");
        }
        synchronized (this.f5674a) {
            int b2 = b(i);
            OnAppFocusOwnershipCallback a2 = this.f5674a.a(b2);
            if (a2 == onAppFocusOwnershipCallback) {
                return 1;
            }
            if (a2 != null) {
                a2.onAppFocusOwnershipLost(this, i);
                this.f5674a.a(b2, onAppFocusOwnershipCallback);
                return 1;
            }
            try {
                boolean acquireCategory = this.f2024a.acquireCategory(b2);
                if (acquireCategory) {
                    this.f5674a.a(b2, onAppFocusOwnershipCallback);
                    a(b2, true);
                    onAppFocusOwnershipCallback.onAppFocusOwnershipGranted(this, i);
                }
                return acquireCategory ? 1 : 0;
            } catch (CarNotConnectedException e) {
                throw new android.support.car.CarNotConnectedException(e);
            }
        }
    }
}
