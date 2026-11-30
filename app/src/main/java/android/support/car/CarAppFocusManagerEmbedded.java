package android.support.car;

import java.util.HashMap;
import java.util.Map;

/* loaded from: classes.dex */
public class CarAppFocusManagerEmbedded extends CarAppFocusManager {
    public final android.car.CarAppFocusManager mManager;
    public final Map<CarAppFocusManager.OnAppFocusChangedListener, OnAppFocusChangedListenerProxy> mChangeListeners = new HashMap();
    public final Map<CarAppFocusManager.OnAppFocusOwnershipCallback, OnAppFocusOwnershipCallbackProxy> mOwnershipCallbacks = new HashMap();

    public static class OnAppFocusChangedListenerProxy implements android.car.CarAppFocusManager.OnAppFocusChangedListener {
        public final CarAppFocusManager.OnAppFocusChangedListener mListener;
        public final CarAppFocusManager mManager;

        public OnAppFocusChangedListenerProxy(CarAppFocusManager carAppFocusManager, CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener) {
            this.mManager = carAppFocusManager;
            this.mListener = onAppFocusChangedListener;
        }

        @Override // android.car.CarAppFocusManager.OnAppFocusChangedListener
        public void onAppFocusChanged(int i, boolean z) {
            this.mListener.onAppFocusChanged(this.mManager, i, z);
        }
    }

    public static class OnAppFocusOwnershipCallbackProxy implements android.car.CarAppFocusManager.OnAppFocusOwnershipCallback {
        public final CarAppFocusManager.OnAppFocusOwnershipCallback mListener;
        public final CarAppFocusManager mManager;

        public OnAppFocusOwnershipCallbackProxy(CarAppFocusManager carAppFocusManager, CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
            this.mListener = onAppFocusOwnershipCallback;
            this.mManager = carAppFocusManager;
        }

        @Override // android.car.CarAppFocusManager.OnAppFocusOwnershipCallback
        public void onAppFocusOwnershipGranted(int i) {
            this.mListener.onAppFocusOwnershipGranted(this.mManager, i);
        }

        @Override // android.car.CarAppFocusManager.OnAppFocusOwnershipCallback
        public void onAppFocusOwnershipLost(int i) {
            this.mListener.onAppFocusOwnershipLost(this.mManager, i);
        }
    }

    public CarAppFocusManagerEmbedded(Object obj) {
        this.mManager = (android.car.CarAppFocusManager) obj;
    }

    @Override // android.support.car.CarAppFocusManager
    public void abandonAppFocus(CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        if (onAppFocusOwnershipCallback == null) {
            throw new IllegalArgumentException("null listener");
        }
        synchronized (this) {
            OnAppFocusOwnershipCallbackProxy onAppFocusOwnershipCallbackProxy = this.mOwnershipCallbacks.get(onAppFocusOwnershipCallback);
            if (onAppFocusOwnershipCallbackProxy == null) {
                return;
            }
            this.mManager.abandonAppFocus(onAppFocusOwnershipCallbackProxy);
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public void abandonAppFocus(CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback, int i) {
        if (onAppFocusOwnershipCallback == null) {
            throw new IllegalArgumentException("null listener");
        }
        synchronized (this) {
            OnAppFocusOwnershipCallbackProxy onAppFocusOwnershipCallbackProxy = this.mOwnershipCallbacks.get(onAppFocusOwnershipCallback);
            if (onAppFocusOwnershipCallbackProxy == null) {
                return;
            }
            this.mManager.abandonAppFocus(onAppFocusOwnershipCallbackProxy, i);
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public void addFocusListener(CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener, int i) throws CarNotConnectedException {
        OnAppFocusChangedListenerProxy onAppFocusChangedListenerProxy;
        if (onAppFocusChangedListener == null) {
            throw new IllegalArgumentException("null listener");
        }
        synchronized (this) {
            onAppFocusChangedListenerProxy = this.mChangeListeners.get(onAppFocusChangedListener);
            if (onAppFocusChangedListenerProxy == null) {
                onAppFocusChangedListenerProxy = new OnAppFocusChangedListenerProxy(this, onAppFocusChangedListener);
                this.mChangeListeners.put(onAppFocusChangedListener, onAppFocusChangedListenerProxy);
            }
        }
        try {
            this.mManager.addFocusListener(onAppFocusChangedListenerProxy, i);
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public boolean isOwningFocus(int i, CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) throws CarNotConnectedException {
        synchronized (this) {
            OnAppFocusOwnershipCallbackProxy onAppFocusOwnershipCallbackProxy = this.mOwnershipCallbacks.get(onAppFocusOwnershipCallback);
            if (onAppFocusOwnershipCallbackProxy == null) {
                return false;
            }
            try {
                return this.mManager.isOwningFocus(onAppFocusOwnershipCallbackProxy, i);
            } catch (android.car.CarNotConnectedException e) {
                throw new CarNotConnectedException(e);
            }
        }
    }

    @Override // android.support.car.CarManagerBase
    public void onCarDisconnected() {
    }

    @Override // android.support.car.CarAppFocusManager
    public void removeFocusListener(CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener) {
        synchronized (this) {
            OnAppFocusChangedListenerProxy remove = this.mChangeListeners.remove(onAppFocusChangedListener);
            if (remove == null) {
                return;
            }
            this.mManager.removeFocusListener(remove);
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public void removeFocusListener(CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener, int i) {
        synchronized (this) {
            OnAppFocusChangedListenerProxy onAppFocusChangedListenerProxy = this.mChangeListeners.get(onAppFocusChangedListener);
            if (onAppFocusChangedListenerProxy == null) {
                return;
            }
            this.mManager.removeFocusListener(onAppFocusChangedListenerProxy, i);
        }
    }

    @Override // android.support.car.CarAppFocusManager
    public int requestAppFocus(int i, CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) throws CarNotConnectedException {
        OnAppFocusOwnershipCallbackProxy onAppFocusOwnershipCallbackProxy;
        if (onAppFocusOwnershipCallback == null) {
            throw new IllegalArgumentException("null listener");
        }
        synchronized (this) {
            onAppFocusOwnershipCallbackProxy = this.mOwnershipCallbacks.get(onAppFocusOwnershipCallback);
            if (onAppFocusOwnershipCallbackProxy == null) {
                onAppFocusOwnershipCallbackProxy = new OnAppFocusOwnershipCallbackProxy(this, onAppFocusOwnershipCallback);
                this.mOwnershipCallbacks.put(onAppFocusOwnershipCallback, onAppFocusOwnershipCallbackProxy);
            }
        }
        try {
            return this.mManager.requestAppFocus(i, onAppFocusOwnershipCallbackProxy);
        } catch (android.car.CarNotConnectedException e) {
            throw new CarNotConnectedException(e);
        }
    }
}
