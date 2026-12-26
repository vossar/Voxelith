#include <jni.h>

JNIEXPORT jint JNICALL Java_com_oracle_dalvik_VMLauncher_launchJVM(JNIEnv *env, jclass clazz, jobjectArray args);

/* Наш Java-код зовёт ZLBridge.launchJVM; в 2.9.3 функция называется VMLauncher.launchJVM. */
JNIEXPORT jint JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_launchJVM(JNIEnv *env, jclass clazz, jobjectArray args) {
    return Java_com_oracle_dalvik_VMLauncher_launchJVM(env, clazz, args);
}
