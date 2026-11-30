package b.b.a.a.a.a.a;

import java.io.PrintStream;

/* loaded from: classes.dex */
public final class a {

    /* renamed from: a, reason: collision with root package name */
    public static c f5652a;

    /* renamed from: b.b.a.a.a.a.a.a$a, reason: collision with other inner class name */
    public static final class C0043a extends c {
        @Override // b.b.a.a.a.a.a.c
        public final void a(Throwable th, Throwable th2) {
        }
    }

    /* JADX WARN: Removed duplicated region for block: B:10:0x0068  */
    /* JADX WARN: Removed duplicated region for block: B:13:? A[RETURN, SYNTHETIC] */
    static {
        Integer num;
        c c0043a;
        try {
            num = a();
        } catch (Throwable th) {
            th = th;
            num = null;
        }
        if (num != null) {
            try {
            } catch (Throwable th2) {
                Throwable th = th2;
                PrintStream printStream = System.err;
                String name = C0043a.class.getName();
                StringBuilder sb = new StringBuilder(String.valueOf(name).length() + 133);
                sb.append("An error has occurred when initializing the try-with-resources desuguring strategy. The default strategy ");
                sb.append(name);
                sb.append("will be used. The error is: ");
                printStream.println(sb.toString());
                th.printStackTrace(System.err);
                c0043a = new C0043a();
                f5652a = c0043a;
                if (num == null) {
                }
            }
            if (num.intValue() >= 19) {
                c0043a = new f();
                f5652a = c0043a;
            }
        }
        c0043a = Boolean.getBoolean("com.google.devtools.build.android.desugar.runtime.twr_disable_mimic") ^ true ? new d() : new C0043a();
        f5652a = c0043a;
        if (num == null) {
        }
    }

    public static Integer a() {
        try {
            return (Integer) Class.forName("android.os.Build$VERSION").getField("SDK_INT").get(null);
        } catch (Exception e) {
            System.err.println("Failed to retrieve value from android.os.Build$VERSION.SDK_INT due to the following exception.");
            e.printStackTrace(System.err);
            return null;
        }
    }

    public static void a(Throwable th, Throwable th2) {
        f5652a.a(th, th2);
    }
}
