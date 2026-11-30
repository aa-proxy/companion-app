package b.b.b.a.a.a.h;

import com.google.android.gms.car.CarApi;
import com.google.android.gms.car.CarNotConnectedException;
import com.google.android.gms.car.CarNotSupportedException;

public class a {
    public final CarApi f5671a;

    public a(CarApi carApi) throws CarNotConnectedException, CarNotSupportedException {
        this.f5671a = carApi;
    }

    public b.b.b.a.a.a.h.d.a a(String str) throws android.support.car.CarNotConnectedException {
        try {
            return new b.b.b.a.a.a.h.d.b(
                    this.f5671a.getVendorExtensionManager(str)
            );
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        } catch (CarNotSupportedException unused) {
            return null;
        }
    }
}