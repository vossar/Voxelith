// From ZalithLauncher2 (GPL-3.0), Copyright (C) MovTery and contributors.
package com.movtery.zalithlauncher.bridge;

public final class LoggerBridge {
    public static native void start(String filePath);

    public static native void append(String log);

    public static native void setListener(EventLogListener listener);

    public interface EventLogListener {
        void onEventLogged(String text);
    }

    static {
        System.loadLibrary("pojavexec");
    }
}
