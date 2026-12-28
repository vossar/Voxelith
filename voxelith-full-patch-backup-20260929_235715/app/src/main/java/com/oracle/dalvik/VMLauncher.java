package com.oracle.dalvik;

public final class VMLauncher {
    private VMLauncher() {}

    static {
        System.loadLibrary("pojavexec");
    }

    public static native int launchJVM(String[] args);
}
