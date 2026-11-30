package android.support.car.media;

import android.support.car.CarNotConnectedException;

/* loaded from: classes.dex */
public abstract class CarAudioRecord {
    public abstract int getAudioSessionId();

    public abstract int getBufferSize();

    public abstract int getRecordingState();

    public abstract int getState();

    public abstract int read(byte[] bArr, int i, int i2) throws CarNotConnectedException;

    public abstract void release();

    public abstract void startRecording() throws CarNotConnectedException;

    public abstract void stop();
}
