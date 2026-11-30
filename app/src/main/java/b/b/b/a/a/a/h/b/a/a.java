package b.b.b.a.a.a.h.b.a;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.support.car.media.CarAudioManager;
import android.support.car.media.CarAudioManagerEmbedded;
import android.support.car.media.CarAudioRecord;
import com.google.android.gms.car.CarNotConnectedException;
import com.google.android.gms.car.CarNotSupportedException;

/* loaded from: classes.dex */
public final class a extends CarAudioManager {

    /* renamed from: a, reason: collision with root package name */
    public static final AudioFormat f5672a = new AudioFormat.Builder().setEncoding(2).setChannelMask(16).setSampleRate(CarAudioManagerEmbedded.SAMPLING_RATE).build();

    /* renamed from: a, reason: collision with other field name */
    public final com.google.android.gms.car.CarAudioManager f2023a;

    public a(AudioManager audioManager, com.google.android.gms.car.CarAudioManager carAudioManager) {
        this.f2023a = carAudioManager;
    }

    @Override // android.support.car.media.CarAudioManager
    public final CarAudioRecord createCarAudioRecord(int i) throws android.support.car.CarNotConnectedException {
        try {
            return new b(this.f2023a.createCarAudioRecord(0, 0, i));
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        } catch (CarNotSupportedException e2) {
            throw new UnsupportedOperationException(e2);
        }
    }

    @Override // android.support.car.media.CarAudioManager
    public final AudioFormat getAudioRecordAudioFormat() {
        return f5672a;
    }

    @Override // android.support.car.media.CarAudioManager
    public final int getAudioRecordMaxBufferSize() {
        return CarAudioManagerEmbedded.MAX_BUFFER_SIZE_BYTE;
    }

    @Override // android.support.car.media.CarAudioManager
    public final int getAudioRecordMinBufferSize() throws android.support.car.CarNotConnectedException {
        try {
            return this.f2023a.getAudioRecordMinBufferSize(0, 0);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        } catch (CarNotSupportedException e2) {
            throw new UnsupportedOperationException(e2);
        }
    }

    @Override // android.support.car.media.CarAudioManager
    public final boolean isAudioRecordSupported() throws android.support.car.CarNotConnectedException {
        try {
            return this.f2023a.isAudioRecordStreamSupported(0);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarManagerBase
    public final void onCarDisconnected() {
    }
}
