package com.google.android.gms.car;

import com.google.android.gms.common.internal.ShowFirstParty;

@ShowFirstParty
/* loaded from: classes.dex */
public interface CarMessageManager {

    @ShowFirstParty
    public interface CarMessageListener {
        void onIntegerMessage(int i, int i2, int i3);

        void onOwnershipLost(int i);
    }

    boolean acquireCategory(int i);

    Integer getLastIntegerMessage(int i, int i2);

    void registerMessageListener(CarMessageListener carMessageListener);

    void releaseAllCategories();

    void releaseCategory(int i) throws CarNotConnectedException;

    void sendIntegerMessage(int i, int i2, int i3) throws CarNotConnectedException;

    void unregisterMessageListener();
}
