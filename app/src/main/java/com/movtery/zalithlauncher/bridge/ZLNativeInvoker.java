package com.movtery.zalithlauncher.bridge;

public final class ZLNativeInvoker {

    public interface ExitCallback {
        void onJvmExit(int exitCode, boolean isSignal);
    }

    private static volatile ExitCallback exitCallback;

    private ZLNativeInvoker() {
    }

    public static void registerExitCallback(ExitCallback callback) {
        exitCallback = callback;
    }

    public static void clearExitCallback() {
        exitCallback = null;
    }

    public static void jvmExit(int exitCode, boolean isSignal) {
        ExitCallback callback = exitCallback;

        if (callback != null) {
            try {
                callback.onJvmExit(exitCode, isSignal);
            } catch (Throwable ignored) {
                // native nominal_exit() must continue to System.exit()
            }
        }
    }

    // stubs for libpojavexec_awt (JVM side)
    public static void openLink(String a0) { }


    public static void querySystemClipboard() { }

    public static void putClipboardData(String a0, String a1) { }
}
