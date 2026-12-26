#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <inttypes.h>

extern void* loadTurnipVulkan(const char* driver_path, const char* native_dir, const char* cache_dir);

/* Как load_vulkan() в ZL2: грузит Vulkan-загрузчик с Turnip и кладёт его в VULKAN_PTR. */
JNIEXPORT jboolean JNICALL
Java_dev_voxelith_launcher_runtime_VxTurnip_load(JNIEnv* env, jclass cls, jstring dir, jstring cache) {
    const char* d = (*env)->GetStringUTFChars(env, dir, NULL);
    const char* t = (*env)->GetStringUTFChars(env, cache, NULL);
    void* p = loadTurnipVulkan(NULL, d, t);
    (*env)->ReleaseStringUTFChars(env, dir, d);
    (*env)->ReleaseStringUTFChars(env, cache, t);
    if (p == NULL) return JNI_FALSE;
    char buf[64];
    snprintf(buf, sizeof buf, "%" PRIxPTR, (uintptr_t) p);
    setenv("VULKAN_PTR", buf, 1);
    return JNI_TRUE;
}
