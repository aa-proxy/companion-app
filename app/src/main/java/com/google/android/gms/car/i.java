package com.google.android.gms.car;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class i {
    public static final List<String> f6706a = Collections.unmodifiableList(
            Arrays.asList(
                    "com.google.android.projection.bumblebee",
                    "com.google.android.projection.gearhead"
            )
    );

    public static Context a(Context context, boolean z) {
        String packageName = m1330a(context, z);

        if (context.getPackageName().equals(packageName)) {
            return context;
        }

        try {
            return context.createPackageContext(
                    packageName,
                    Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY
            );
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(
                    "NameNotFoundException looking up " + packageName,
                    e
            );
        }
    }

    public static String a(Context context) {
        return m1330a(context, !"user".equals(Build.TYPE));
    }

    public static String m1330a(Context context, boolean z) {
        if (f6706a.contains(context.getPackageName())) {
            return context.getPackageName();
        }

        ComponentName resolved = new Intent(Intent.ACTION_MAIN)
                .addCategory("android.intent.category.CAR_DOCK")
                .resolveActivity(context.getPackageManager());

        if (resolved != null && f6706a.contains(resolved.getPackageName())) {
            return resolved.getPackageName();
        }

        for (String packageName : f6706a) {
            try {
                context.getPackageManager().getPackageInfo(packageName, 0);
                return packageName;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        throw new IllegalStateException("Android Auto is not installed!");
    }

    public static Context b(Context context) {
        return a(context, !"user".equals(Build.TYPE));
    }
}