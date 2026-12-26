#ifndef VX_LOGSHIM_H
#define VX_LOGSHIM_H
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <android/log.h>
#include <stdarg.h>
#include <stdio.h>
/* Зеркалит сообщения нативного моста в stderr (jvm_out.log): logcat приложения на этом устройстве их не отдаёт. */
static inline int vx_log_print(int prio, const char *tag, const char *fmt, ...) {
    char buf[1024];
    va_list ap; va_start(ap, fmt); vsnprintf(buf, sizeof buf, fmt, ap); va_end(ap);
    fprintf(stderr, "[%s] %s\n", tag, buf);
    return __android_log_write(prio, tag, buf);
}
#define __android_log_print vx_log_print
#endif
