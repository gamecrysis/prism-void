package dev.prism.player;

import android.app.Application;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.util.Date;

/** Keeps the last crash in a file, so a launch that dies has something to read. */
public class PrismApp extends Application {

    public static File crashFile;

    @Override
    public void onCreate() {
        super.onCreate();
        File dir = getExternalFilesDir(null);
        crashFile = dir == null ? null : new File(dir, "crash.txt");
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                if (crashFile != null) {
                    FileWriter w = new FileWriter(crashFile, true);
                    w.write(new Date() + "\n" + Log.getStackTraceString(error) + "\n\n");
                    w.close();
                }
            } catch (Throwable ignored) { }
            Process.killProcess(Process.myPid());
        });
    }
}
