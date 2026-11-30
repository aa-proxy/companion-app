package android.support.car.media;

import android.media.AudioFormat;
import android.media.AudioRecord;

/* loaded from: classes.dex */
public class CarAudioRecordEmbedded extends CarAudioRecord {
    public final AudioRecord mAudioRecord;
    public final int mBufferSize;
    public final AudioFormat mFormat;

    public CarAudioRecordEmbedded(AudioFormat audioFormat, int i) {
        this.mFormat = audioFormat;
        this.mBufferSize = i;
        this.mAudioRecord = new AudioRecord.Builder().setAudioFormat(this.mFormat).setBufferSizeInBytes(this.mBufferSize).build();
    }

    @Override // android.support.car.media.CarAudioRecord
    public int getAudioSessionId() {
        return this.mAudioRecord.getAudioSessionId();
    }

    @Override // android.support.car.media.CarAudioRecord
    public int getBufferSize() {
        return this.mBufferSize;
    }

    @Override // android.support.car.media.CarAudioRecord
    public int getRecordingState() {
        return this.mAudioRecord.getRecordingState();
    }

    @Override // android.support.car.media.CarAudioRecord
    public int getState() {
        return this.mAudioRecord.getState();
    }

    @Override // android.support.car.media.CarAudioRecord
    public int read(byte[] bArr, int i, int i2) {
        return this.mAudioRecord.read(bArr, i, i2);
    }

    @Override // android.support.car.media.CarAudioRecord
    public void release() {
        this.mAudioRecord.release();
    }

    @Override // android.support.car.media.CarAudioRecord
    public void startRecording() {
        this.mAudioRecord.startRecording();
    }

    @Override // android.support.car.media.CarAudioRecord
    public void stop() {
        this.mAudioRecord.stop();
    }
}
