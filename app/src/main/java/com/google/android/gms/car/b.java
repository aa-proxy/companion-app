package com.google.android.gms.car;

import android.content.Context;
import android.os.Looper;
import com.google.android.gms.car.CarApiConnection;

import java.lang.reflect.InvocationTargetException;

/* loaded from: classes.dex */
public class b {

    /* renamed from: a, reason: collision with root package name */
    public static Class<?> f6698a;

    public static Class<?> a(Context context) throws ClassNotFoundException, NoSuchMethodException, InvocationTargetException, IllegalAccessException {
        if (f6698a == null) {
            Context b2 = i.b(context.getApplicationContext());
            f6698a = b2.getClassLoader().loadClass("com.google.android.gms.car.DynamicApiFactory");
            f6698a.getMethod("initialize", Context.class).invoke(null, b2);
        }
        return f6698a;
    }

    /* renamed from: a, reason: collision with other method in class */
    public CarActivityServiceProxy m1329a(Context context) throws a {
        try {
            return (CarActivityServiceProxy) a(context).getMethod("newCarActivityServiceProxy", Context.class).invoke(null, context);
        } catch (Exception e) {
            throw new a(e);
        }
    }

    public CarApiConnection a(Context context, CarApiConnection.ApiConnectionCallback apiConnectionCallback, Looper looper) throws a {
        try {
            return (CarApiConnection) a(context).getMethod("newCarApiConnection", Context.class, Object.class, Looper.class).invoke(null, context, apiConnectionCallback, looper);
        } catch (Exception e) {
            throw new a(e);
        }
    }
}
