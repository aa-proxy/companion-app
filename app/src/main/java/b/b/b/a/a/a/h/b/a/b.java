package b.b.b.a.a.a.h.b.a;

import android.support.car.media.CarAudioRecord;
import com.google.android.gms.car.CarNotConnectedException;

/* loaded from: classes.dex */
public final class b extends CarAudioRecord {

    /* renamed from: a, reason: collision with root package name */
    public final com.google.android.gms.car.CarAudioRecord f5673a;

    public b(com.google.android.gms.car.CarAudioRecord carAudioRecord) {
        this.f5673a = carAudioRecord;
    }

    @Override // android.support.car.media.CarAudioRecord
    public final int getAudioSessionId() {
        return 0;
    }

    @Override // android.support.car.media.CarAudioRecord
    public final int getBufferSize() {
        return this.f5673a.getBufferSize();
    }

    @Override // android.support.car.media.CarAudioRecord
    public final int getRecordingState() {
        return this.f5673a.getRecordingState();
    }

    @Override // android.support.car.media.CarAudioRecord
    public final int getState() {
        return this.f5673a.getState();
    }

    @Override // android.support.car.media.CarAudioRecord
    public final int read(byte[] bArr, int i, int i2) throws android.support.car.CarNotConnectedException {
        try {
            return this.f5673a.read(bArr, i, i2);
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.media.CarAudioRecord
    public final void release() {
        this.f5673a.release();
    }

    @Override // android.support.car.media.CarAudioRecord
    public final void startRecording() throws android.support.car.CarNotConnectedException {
        try {
            this.f5673a.startRecording();
        } catch (CarNotConnectedException e) {
            throw new android.support.car.CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.media.CarAudioRecord
    public final void stop() {
        this.f5673a.stop();
    }
}
