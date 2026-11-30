package b.b.b.a.a.a.h.b.c;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.support.car.navigation.CarNavigationInstrumentCluster;
import android.support.car.navigation.CarNavigationStatusManager;
import com.google.android.gms.car.CarNotConnectedException;
import java.io.ByteArrayOutputStream;

/* loaded from: classes.dex */
public final class a extends CarNavigationStatusManager {

    /* renamed from: a, reason: collision with root package name */
    public final b f5675a = new b(this);

    /* renamed from: a, reason: collision with other field name */
    public final com.google.android.gms.car.CarNavigationStatusManager f2025a;

    public a(com.google.android.gms.car.CarNavigationStatusManager carNavigationStatusManager) throws android.support.car.CarNotConnectedException {
        this.f2025a = carNavigationStatusManager;
        try {
            this.f2025a.registerListener(this.f5675a);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void addListener(CarNavigationCallback carNavigationCallback) {
        b bVar = this.f5675a;
        bVar.f2026a = carNavigationCallback;
        CarNavigationInstrumentCluster carNavigationInstrumentCluster = bVar.f5676a;
        if (carNavigationInstrumentCluster != null) {
            bVar.f2026a.onInstrumentClusterStarted(bVar.f2027a, carNavigationInstrumentCluster);
        }
    }

    @Override // android.support.car.CarManagerBase
    public final void onCarDisconnected() {
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void removeListener() {
        this.f2025a.unregisterListener();
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void sendEvent(int i, Bundle bundle) {
        throw new UnsupportedOperationException("use deprecated sendNavigationTurn*Event methods");
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void sendNavigationStatus(int i) throws android.support.car.CarNotConnectedException {
        try {
            this.f2025a.sendNavigationStatus(i);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void sendNavigationTurnDistanceEvent(int i, int i2, int i3, int i4) throws android.support.car.CarNotConnectedException {
        int i5 = 7;
        if (i4 == 1) {
            i5 = 1;
        } else if (i4 == 2) {
            i5 = 2;
        } else if (i4 == 4) {
            i5 = 4;
        } else if (i4 == 6) {
            i5 = 6;
        } else if (i4 != 7) {
            throw new IllegalArgumentException("The units provided are not supported.");
        }
        try {
            this.f2025a.sendNavigationTurnDistanceEvent(i, i2, i3, i5);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void sendNavigationTurnEvent(int i, CharSequence charSequence, int i2, int i3, int i4) throws android.support.car.CarNotConnectedException {
        sendNavigationTurnEvent(i, charSequence == null ? null : charSequence.toString(), i2, i3, null, i4);
    }

    @Override // android.support.car.navigation.CarNavigationStatusManager
    public final void sendNavigationTurnEvent(int i, CharSequence charSequence, int i2, int i3, Bitmap bitmap, int i4) throws android.support.car.CarNotConnectedException {
        byte[] bArr;
        String str = null;
        if (bitmap != null) {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream);
            bArr = byteArrayOutputStream.toByteArray();
        } else {
            bArr = null;
        }
        if (charSequence != null) {
            try {
                str = charSequence.toString();
                this.f2025a.sendNavigationTurnEvent(i, str, i2, i3, bArr, i4);
            } catch (CarNotConnectedException e) {
                throw new android.support.car.CarNotConnectedException(e);
            }
        }
    }
}
