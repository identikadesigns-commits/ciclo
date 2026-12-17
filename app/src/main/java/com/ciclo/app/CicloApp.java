package com.ciclo.app;

import android.app.Application;
import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Guarda el error si la app se cierra de golpe, para mostrarlo la próxima vez que se abra. */
public class CicloApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String info = "Ciclo " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")\n"
                        + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + "), "
                        + Build.MANUFACTURER + " " + Build.MODEL + "\nHilo: " + t.getName() + "\n\n" + sw;
                try (FileOutputStream out = new FileOutputStream(file(this))) {
                    out.write(info.getBytes(StandardCharsets.UTF_8));
                }
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    static File file(Context c) {
        return new File(c.getFilesDir(), "ultimo_error.txt");
    }

    /** Devuelve el último error guardado (y lo borra), o null. */
    static String takeCrash(Context c) {
        File f = file(c);
        if (!f.exists()) return null;
        try {
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            f.delete();
            return s;
        } catch (Throwable e) {
            f.delete();
            return null;
        }
    }
}
