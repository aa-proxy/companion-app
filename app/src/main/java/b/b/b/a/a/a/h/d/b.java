package b.b.b.a.a.a.h.d;

import com.google.android.gms.car.CarNotConnectedException;
import com.google.android.gms.car.CarVendorExtensionManager;

/* loaded from: classes.dex */
public final class b implements a {

    /* renamed from: a, reason: collision with root package name */
    public c f5685a;

    /* renamed from: a, reason: collision with other field name */
    public final CarVendorExtensionManager f2035a;

    public b(CarVendorExtensionManager carVendorExtensionManager) {
        this.f2035a = carVendorExtensionManager;
    }

    @Override // b.b.b.a.a.a.h.d.a
    public final void a(a.InterfaceC0046a interfaceC0046a) {
        c cVar = this.f5685a;
        if (cVar == null || cVar.f5686a != interfaceC0046a) {
            this.f5685a = new c(this, interfaceC0046a);
            this.f2035a.registerListener(this.f5685a);
        }
    }

    @Override // b.b.b.a.a.a.h.d.a
    public final void release() {
        this.f2035a.release();
        this.f5685a = null;
    }

    @Override // b.b.b.a.a.a.h.d.a
    public final void sendData(byte[] bArr) throws android.support.car.CarNotConnectedException {
        try {
            this.f2035a.sendData(bArr);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // b.b.b.a.a.a.h.d.a
    public final void unregisterListener() {
        this.f2035a.unregisterListener();
        this.f5685a = null;
    }
}
