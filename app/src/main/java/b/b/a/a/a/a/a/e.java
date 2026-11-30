package b.b.a.a.a.a.a;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;

/* loaded from: classes.dex */
public final class e extends WeakReference<Throwable> {

    /* renamed from: a, reason: collision with root package name */
    public final int f5655a;

    public e(Throwable th, ReferenceQueue<Throwable> referenceQueue) {
        super(th, referenceQueue);
        if (th == null) {
            throw new NullPointerException("The referent cannot be null");
        }
        this.f5655a = System.identityHashCode(th);
    }

    public final boolean equals(Object obj) {
        if (obj != null && obj.getClass() == e.class) {
            if (this == obj) {
                return true;
            }
            e eVar = (e) obj;
            if (this.f5655a == eVar.f5655a && get() == eVar.get()) {
                return true;
            }
        }
        return false;
    }

    public final int hashCode() {
        return this.f5655a;
    }
}
