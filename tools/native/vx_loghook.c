#include <android/log.h>
#include <bytehook.h>
#include <stdarg.h>
#include <stdio.h>

typedef bytehook_stub_t (*vx_hook_all_fn)(const char *callee_path_name, const char *sym_name, void *new_func, bytehook_hooked_t hooked, void *hooked_arg);

static int vx_out(int prio, const char *tag, const char *fmt, va_list ap) {
    char buf[1024];
    vsnprintf(buf, sizeof buf, fmt, ap);
    fprintf(stderr, "[%s] %s\n", tag ? tag : "?", buf);
    return __android_log_write(prio, tag, buf);
}
static int vx_log_print_hook(int prio, const char *tag, const char *fmt, ...) {
    va_list ap; va_start(ap, fmt);
    int r = vx_out(prio, tag, fmt, ap);
    va_end(ap);
    BYTEHOOK_POP_STACK();
    return r;
}
static int vx_log_vprint_hook(int prio, const char *tag, const char *fmt, va_list ap) {
    int r = vx_out(prio, tag, fmt, ap);
    BYTEHOOK_POP_STACK();
    return r;
}
void vx_install_log_hooks(vx_hook_all_fn hook_all) {
    bytehook_stub_t a = hook_all(NULL, "__android_log_print", (void *)vx_log_print_hook, NULL, NULL);
    bytehook_stub_t b = hook_all(NULL, "__android_log_vprint", (void *)vx_log_vprint_hook, NULL, NULL);
    fprintf(stderr, "[VXLOG] log hooks installed: print=%p vprint=%p\n", (void *)a, (void *)b);
    fflush(stderr);
}
