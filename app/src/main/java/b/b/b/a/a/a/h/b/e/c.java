package b.b.b.a.a.a.h.b.e;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/* loaded from: classes.dex */
public final class c<L, P extends a<L>> {

    /* renamed from: a, reason: collision with root package name */
    public final d<L, P> f5679a;

    /* renamed from: a, reason: collision with other field name */
    public final Map<L, P> f2028a = new HashMap();

    /* renamed from: b, reason: collision with root package name */
    public final Map<Object, b<L, P>> f5680b = Collections.synchronizedMap(new HashMap());

    public c(d<L, P> dVar) {
        this.f5679a = dVar;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r3v1, types: [b.b.b.a.a.a.h.b.e.a] */
    public final P a(L l) {
        P p;
        synchronized (this.f5680b) {
            p = null;
            Iterator<b<L, P>> it = this.f5680b.values().iterator();
            while (it.hasNext()) {
                b<L, P> next = it.next();
                P a2 = next.a(l);
                if (next.a()) {
                    it.remove();
                }
                p = a2;
            }
            this.f2028a.remove(l);
        }
        return p;
    }

    public final P a(Object obj, L l) {
        P p;
        synchronized (this.f5680b) {
            b<L, P> bVar = this.f5680b.get(obj);
            if (bVar == null) {
                bVar = new b<>(this.f5679a);
                this.f5680b.put(obj, bVar);
            }
            p = this.f2028a.get(l);
            if (p == null) {
                p = (P) this.f5679a.a(l);
                this.f2028a.put(l, p);
            }
            bVar.f5678a.add(p);
        }
        return p;
    }

    public final P b(Object obj, L l) {
        P p;
        synchronized (this.f5680b) {
            b<L, P> bVar = this.f5680b.get(obj);
            a aVar = null;
            if (bVar != null) {
                p = (P) bVar.a(l);
                if (bVar.a()) {
                    this.f5680b.remove(obj);
                }
            } else {
                p = null;
            }
            synchronized (this.f5680b) {
                Iterator<b<L, P>> it = this.f5680b.values().iterator();
                while (true) {
                    if (!it.hasNext()) {
                        break;
                    }
                    a b2 = it.next().b(l);
                    if (b2 != null) {
                        aVar = b2;
                        break;
                    }
                }
                if (aVar == null) {
                    this.f2028a.remove(l);
                }
            }
        }
        return p;
    }
}
