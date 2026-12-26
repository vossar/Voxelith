package com.movtery.zalithlauncher.game.input;

import dalvik.annotation.optimization.CriticalNative;

public final class CriticalNativeTest {
    private CriticalNativeTest() {}

    @CriticalNative
    public static native void testCriticalNative(int arg0, int arg1);

    public static void invokeTest() {
        testCriticalNative(0, 0);
    }
}
