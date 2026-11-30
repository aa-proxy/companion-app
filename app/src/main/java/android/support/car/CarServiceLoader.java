package android.support.car;

import android.content.Context;
import android.os.Handler;

/* loaded from: classes.dex */
public abstract class CarServiceLoader {
    public final CarConnectionCallbackProxy mCallback;
    public final Context mContext;
    public final Handler mEventHandler;

    public static abstract class CarConnectionCallbackProxy {
        public abstract void onConnected();

        public abstract void onDisconnected();
    }

    public CarServiceLoader(Context context, CarConnectionCallbackProxy carConnectionCallbackProxy, Handler handler) {
        this.mContext = context;
        this.mCallback = carConnectionCallbackProxy;
        this.mEventHandler = handler;
    }

    public abstract void connect();

    public abstract void disconnect();

    public abstract int getCarConnectionType() throws CarNotConnectedException;

    public abstract Object getCarManager(String str) throws CarNotConnectedException;

    public CarConnectionCallbackProxy getConnectionCallback() {
        return this.mCallback;
    }

    public Context getContext() {
        return this.mContext;
    }

    public Handler getEventHandler() {
        return this.mEventHandler;
    }

    public abstract boolean isConnected();
}
