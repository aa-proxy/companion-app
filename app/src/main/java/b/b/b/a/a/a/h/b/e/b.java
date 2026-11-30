package b.b.b.a.a.a.h.b.e;

import b.b.b.a.a.a.h.b.e.a;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/* loaded from: classes.dex */
public final class b<L, P extends a<L>> {

    /* renamed from: a, reason: collision with root package name */
    public final Set<P> f5678a = Collections.synchronizedSet(new HashSet());

    public b(d<L, P> dVar) {
    }

    public final P a(L l) {
        P p;
        synchronized (this.f5678a) {
            p = (P) b(l);
            if (p != null) {
                this.f5678a.remove(p);
            }
        }
        return p;
    }

    public final boolean a() {
        return this.f5678a.isEmpty();
    }

    public final P b(L l) {
        for (P p : this.f5678a) {
            if (p.a() == l) {
                return p;
            }
        }
        return null;
    }
}
