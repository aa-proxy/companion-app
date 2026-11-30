package com.google.android.gms.car;

import com.google.android.gms.common.internal.ShowFirstParty;

@ShowFirstParty
/* loaded from: classes.dex */
public interface CarAudioManager {
    CarAudioRecord createCarAudioRecord(int i, int i2, int i3) throws CarNotConnectedException, CarNotSupportedException;

    CarAudioConfig[] getAudioRecordConfigurations(int i);

    int getAudioRecordMinBufferSize(int i, int i2) throws CarNotConnectedException, CarNotSupportedException;

    int[] getAudioRecordStreams();

    boolean isAudioRecordStreamSupported(int i) throws CarNotConnectedException;

    boolean waitForPlayback(long j);

    boolean waitForSilence(long j);
}
