#include <android_native_app_glue.h>
#include <stdbool.h>
#include <stdint.h>

extern void *cmp_create(void);
extern void cmp_destroy(void *);
extern void cmp_frame(void *, int32_t *, int32_t, int32_t, int32_t, int32_t);

typedef struct { void *scene; int selected; } State;

static void draw(struct android_app *app) {
    if (!app->window) return;
    State *state = app->userData;
    ANativeWindow_Buffer b;
    if (ANativeWindow_lock(app->window, &b, NULL)) return;
    if (b.format == WINDOW_FORMAT_RGBA_8888 && b.width > 0 && b.height > 0)
        cmp_frame(state->scene, b.bits, b.width, b.height, b.stride, state->selected);
    ANativeWindow_unlockAndPost(app->window);
}

static void command(struct android_app *app, int32_t cmd) {
    switch (cmd) {
    case APP_CMD_INIT_WINDOW:
        ANativeWindow_setBuffersGeometry(app->window, 0, 0, WINDOW_FORMAT_RGBA_8888);
        draw(app);
        break;
    case APP_CMD_WINDOW_REDRAW_NEEDED:
    case APP_CMD_WINDOW_RESIZED:
    case APP_CMD_GAINED_FOCUS:
        draw(app);
        break;
    }
}

static int32_t input(struct android_app *app, AInputEvent *e) {
    if (!app->window || AInputEvent_getType(e) != AINPUT_EVENT_TYPE_MOTION) return 0;
    int width = ANativeWindow_getWidth(app->window);
    if (width > 0 && AMotionEvent_getAction(e) == AMOTION_EVENT_ACTION_DOWN) {
        int column = (int)(AMotionEvent_getX(e, 0) * 3 / width);
        if (column >= 0 && column < 3) {
            ((State *)app->userData)->selected = column;
            draw(app);
        }
    }
    return 1;
}

void android_main(struct android_app *app) {
    State state = {cmp_create(), 1};
    app->userData = &state;
    app->onAppCmd = command;
    app->onInputEvent = input;
    while (!app->destroyRequested) {
        struct android_poll_source *source = NULL;
        if (ALooper_pollOnce(-1, NULL, NULL, (void **)&source) >= 0 && source)
            source->process(app, source);
    }
    cmp_destroy(state.scene);
}
