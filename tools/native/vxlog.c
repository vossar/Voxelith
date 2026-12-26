#include <jni.h>
#include <stdio.h>

/* Нативный мост пишет через printf; при перенаправлении в файл вывод буферизуется и пропадает при аварии. */
JNIEXPORT void JNICALL Java_dev_voxelith_launcher_runtime_VxLog_nativeUnbuffer(JNIEnv *env, jclass cls) {
    setvbuf(stdout, NULL, _IONBF, 0);
    setvbuf(stderr, NULL, _IONBF, 0);
}
