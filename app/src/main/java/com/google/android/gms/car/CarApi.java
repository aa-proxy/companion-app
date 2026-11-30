package com.google.android.gms.car;

/* loaded from: classes.dex */
public interface CarApi {

    public interface CarConnectionCallback {
        void onConnected(int i);

        void onDisconnected();
    }


    int getCarConnectionType() throws CarNotConnectedException;


    Object getCarManager(String str);


    CarVendorExtensionManager getVendorExtensionManager(String str) throws CarNotConnectedException, CarNotSupportedException;


    boolean isConnectedToCar();


    void registerCarConnectionListener(CarConnectionCallback carConnectionCallback);


    void unregisterCarConnectionListener(CarConnectionCallback carConnectionCallback);
}
