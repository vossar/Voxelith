package org.lwjgl.glfw;

public final class CallbackBridge {

    private CallbackBridge() {}

    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;

    public static final int NOTIF_TYPE_SDL = 0;
    public static final int ACTION_INIT_LAUNCHER_INTEGRATION = 0;
    public static final int ACTION_SEND_TEXTBOX_RECT = 1;

    public static final int SDL = NOTIF_TYPE_SDL;
    public static final int INIT = ACTION_INIT_LAUNCHER_INTEGRATION;

    public static volatile int windowWidth;
    public static volatile int windowHeight;
    public static volatile int physicalWidth;
    public static volatile int physicalHeight;
    public static volatile int displayW, displayH, displayOffsetX, displayOffsetY;

    public static float mouseX;
    public static float mouseY;
    public static float deltaX;
    public static float deltaY;

    public static volatile boolean holdingAlt;
    public static volatile boolean holdingCapslock;
    public static volatile boolean holdingCtrl;
    public static volatile boolean holdingNumlock;
    public static volatile boolean holdingShift;

    public static boolean notifyLauncher(int type, int... action) {
        if (action == null || action.length == 0) {
            return false;
        }

        if (type == NOTIF_TYPE_SDL) {
            if (action[0] == ACTION_INIT_LAUNCHER_INTEGRATION) {
                /*
                 * SDL launcher integration is optional for the first
                 * Voxelith bring-up. Returning true tells the native
                 * bridge that the notification was accepted.
                 */
                return true;
            }

            if (action[0] == ACTION_SEND_TEXTBOX_RECT) {
                return true;
            }
        }

        return false;
    }

    public static void nativeNotifyLauncher(int type, int... action) {
        notifyLauncher(type, action);
    }

    public static String accessAndroidClipboard(int type, String copy) {
        return null;
    }

    public static volatile boolean isGrabbed;
    public static volatile boolean graphicsReady;
    public static void onGrabStateChanged(boolean grabbed) {
        isGrabbed = grabbed;
    }

    public static void onCursorShapeChanged(int shape) {
    }

    public static void onGraphicOutput() {
        graphicsReady = true;
    }

    public static void onDirectInputEnable() {
    }

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSetUseInputStackQueue(
            boolean useInputStackQueue);

    @dalvik.annotation.optimization.CriticalNative
    public static native boolean nativeSendChar(char codepoint);

    @dalvik.annotation.optimization.CriticalNative
    public static native boolean nativeSendCharMods(
            char codepoint, int mods);

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSendKey(
            int key, int scancode, int action, int mods);

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSendCursorPos(
            float x, float y);

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSendMouseButton(
            int button, int action, int mods);

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeResetInputState();

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSendScroll(
            double xoffset, double yoffset);

    @dalvik.annotation.optimization.CriticalNative
    public static native void nativeSendScreenSize(
            int width, int height);

    public static native int getCurrentFps();
}
