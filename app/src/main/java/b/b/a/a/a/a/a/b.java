package b.b.a.a.a.a.a;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.util.List;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;

/* loaded from: classes.dex */
public final class b {

    /* renamed from: a, reason: collision with other field name */
    public final ConcurrentHashMap<e, List<Throwable>> f2008a = new ConcurrentHashMap<>(16, 0.75f, 10);

    /* renamed from: a, reason: collision with root package name */
    public final ReferenceQueue<Throwable> f5653a = new ReferenceQueue<>();

    public final List<Throwable> a(Throwable th, boolean z) {
        while (true) {
            Reference<? extends Throwable> poll = this.f5653a.poll();
            if (poll == null) {
                break;
            }
            this.f2008a.remove(poll);
        }
        List<Throwable> list = this.f2008a.get(new e(th, null));
        if (list != null) {
            return list;
        }
        Vector vector = new Vector(2);
        List<Throwable> putIfAbsent = this.f2008a.putIfAbsent(new e(th, this.f5653a), vector);
        return putIfAbsent == null ? vector : putIfAbsent;
    }
}
