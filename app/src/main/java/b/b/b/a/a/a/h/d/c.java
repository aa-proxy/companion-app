package b.b.b.a.a.a.h.d;

import com.google.android.gms.car.CarVendorExtensionManager;

public final class c implements CarVendorExtensionManager.CarVendorExtensionListener {
    public a.InterfaceC0046a f5686a;
    public b f2036a;

    public c(b bVar, a.InterfaceC0046a interfaceC0046a) {
        this.f5686a = interfaceC0046a;
        this.f2036a = bVar;
    }

    @Override
    public final void onData(byte[] bArr) {
        this.f5686a.a(this.f2036a, bArr);
    }
}