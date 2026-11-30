package b.b.b.a.a.a.h.b;

import android.support.car.CarAppFocusManager;
import android.util.ArrayMap;
import android.util.SparseArray;
import com.google.android.gms.car.CarMessageManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public final class f implements CarMessageManager.CarMessageListener {

    /* renamed from: a, reason: collision with other field name */
    public b f2029a;

    /* renamed from: a, reason: collision with root package name */
    public final SparseArray<List<CarAppFocusManager.OnAppFocusChangedListener>> f5681a = new SparseArray<>();

    /* renamed from: a, reason: collision with other field name */
    public final Map<Integer, CarAppFocusManager.OnAppFocusOwnershipCallback> f2030a = new ArrayMap();

    public f(b bVar) {
        this.f2029a = bVar;
    }

    public final synchronized CarAppFocusManager.OnAppFocusOwnershipCallback a(int i) {
        return this.f2030a.get(Integer.valueOf(i));
    }

    public final synchronized Set<Integer> a(CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        HashSet hashSet;
        hashSet = new HashSet();
        for (Object num : new HashSet(this.f2030a.keySet())) {
            if (m921a(((Integer)num).intValue(), onAppFocusOwnershipCallback)) {
                hashSet.add(num);
            }
        }
        return hashSet;
    }

    public final synchronized void a(int i, CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener) {
        List<CarAppFocusManager.OnAppFocusChangedListener> list = this.f5681a.get(i);
        if (list != null) {
            list.remove(onAppFocusChangedListener);
        }
    }

    public final synchronized void a(int i, CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        this.f2030a.put(Integer.valueOf(i), onAppFocusOwnershipCallback);
    }

    public final synchronized void a(CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener) {
        a(1, onAppFocusChangedListener);
        a(0, onAppFocusChangedListener);
    }

    /* renamed from: a, reason: collision with other method in class */
    public final synchronized boolean m921a(int i, CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback) {
        boolean z;
        if (this.f2030a.get(Integer.valueOf(i)) == onAppFocusOwnershipCallback) {
            this.f2030a.remove(Integer.valueOf(i));
            z = true;
        } else {
            z = false;
        }
        return z;
    }

    public final synchronized boolean a(CarAppFocusManager.OnAppFocusOwnershipCallback onAppFocusOwnershipCallback, int i) {
        return onAppFocusOwnershipCallback == a(i);
    }

    public final synchronized void b(int i, CarAppFocusManager.OnAppFocusChangedListener onAppFocusChangedListener) {
        List<CarAppFocusManager.OnAppFocusChangedListener> list = this.f5681a.get(i);
        if (list != null) {
            if (!list.contains(onAppFocusChangedListener)) {
                list.add(onAppFocusChangedListener);
            }
        } else {
            ArrayList arrayList = new ArrayList();
            arrayList.add(onAppFocusChangedListener);
            this.f5681a.put(i, arrayList);
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:20:0x001b, code lost:
    
        if (r5 == 1) goto L14;
     */
    @Override // com.google.android.gms.car.CarMessageManager.CarMessageListener
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public final synchronized void onIntegerMessage(int i, int i2, int i3) {
        List<CarAppFocusManager.OnAppFocusChangedListener> list = this.f5681a.get(i);
        if (list != null && !list.isEmpty()) {
            boolean z = false;
            if (i != 0) {
                if (i == 1 && i3 == 1) {
                    z = true;
                }
                int a2 = b.a(i);
                Iterator<CarAppFocusManager.OnAppFocusChangedListener> it = list.iterator();
                while (it.hasNext()) {
                    it.next().onAppFocusChanged(this.f2029a, a2, z);
                }
            }
        }
    }

    @Override // com.google.android.gms.car.CarMessageManager.CarMessageListener
    public final synchronized void onOwnershipLost(int i) {
        CarAppFocusManager.OnAppFocusOwnershipCallback a2 = a(i);
        if (a2 != null) {
            a2.onAppFocusOwnershipLost(this.f2029a, b.a(i));
            this.f2030a.remove(Integer.valueOf(i));
        }
    }
}
