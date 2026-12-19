#include <SDL.h>

// All calls are confined to the thread running application().
extern "C" SDL_Window* cmp_open(const char* title, int width, int height) {
    if (SDL_InitSubSystem(SDL_INIT_VIDEO) != 0) return nullptr;
    auto* window = SDL_CreateWindow(title, SDL_WINDOWPOS_CENTERED, SDL_WINDOWPOS_CENTERED,
                                    width, height, SDL_WINDOW_RESIZABLE);
    if (window) SDL_StartTextInput();
    else SDL_QuitSubSystem(SDL_INIT_VIDEO);
    return window;
}

extern "C" void cmp_close(SDL_Window* window) {
    SDL_StopTextInput();
    SDL_DestroyWindow(window);
    SDL_QuitSubSystem(SDL_INIT_VIDEO);
}

extern "C" void cmp_size(SDL_Window* window, int* size) {
    SDL_GetWindowSize(window, size, size + 1);
}

extern "C" int cmp_present(SDL_Window* window, void* pixels, int width, int height) {
    auto* surface = SDL_GetWindowSurface(window);
    if (!surface) return -1;
    if (surface->w != width || surface->h != height) return 1;
    if (SDL_LockSurface(surface) != 0) return -1;
    int result = SDL_ConvertPixels(width, height, SDL_PIXELFORMAT_ARGB8888, pixels, width * 4,
                                   surface->format->format, surface->pixels, surface->pitch);
    SDL_UnlockSurface(surface);
    return result == 0 ? SDL_UpdateWindowSurface(window) : -1;
}

// One event per poll. Return 0 when the queue is empty.
extern "C" int cmp_poll(int* data, float* scroll, char* text) {
    SDL_Event event;
    if (!SDL_PollEvent(&event)) return 0;
    switch (event.type) {
    case SDL_QUIT: return 1;
    case SDL_WINDOWEVENT:
        if (event.window.event == SDL_WINDOWEVENT_CLOSE) return 1;
        if (event.window.event == SDL_WINDOWEVENT_LEAVE) return 9;
        return 2;
    case SDL_MOUSEMOTION:
        data[0] = event.motion.x; data[1] = event.motion.y;
        return 3;
    case SDL_MOUSEBUTTONDOWN:
    case SDL_MOUSEBUTTONUP:
        data[0] = event.button.x; data[1] = event.button.y; data[2] = event.button.button;
        return event.type == SDL_MOUSEBUTTONDOWN ? 4 : 5;
    case SDL_MOUSEWHEEL: {
        SDL_GetMouseState(data, data + 1);
        float sign = event.wheel.direction == SDL_MOUSEWHEEL_FLIPPED ? -1.f : 1.f;
        scroll[0] = sign * event.wheel.preciseX;
        scroll[1] = -sign * event.wheel.preciseY;
        return 6;
    }
    case SDL_KEYDOWN:
    case SDL_KEYUP: {
        auto key = event.key.keysym.sym;
        switch (key) {
        case SDLK_LEFT: key = 37; break;
        case SDLK_UP: key = 38; break;
        case SDLK_RIGHT: key = 39; break;
        case SDLK_DOWN: key = 40; break;
        case SDLK_HOME: key = 36; break;
        case SDLK_END: key = 35; break;
        case SDLK_DELETE: key = 46; break;
        case SDLK_PAGEUP: key = 33; break;
        case SDLK_PAGEDOWN: key = 34; break;
        default: if (key >= 'a' && key <= 'z') key -= 32;
        }
        data[0] = key;
        auto mods = event.key.keysym.mod;
        data[1] = !!(mods & KMOD_CTRL);
        data[2] = !!(mods & KMOD_SHIFT);
        data[3] = !!(mods & KMOD_ALT);
        data[4] = !!(mods & KMOD_GUI);
        return event.type == SDL_KEYDOWN ? 7 : 8;
    }
    case SDL_TEXTINPUT:
        SDL_strlcpy(text, event.text.text, SDL_TEXTINPUTEVENT_TEXT_SIZE);
        return 10;
    default: return -1;
    }
}

extern "C" const char* cmp_error() { return SDL_GetError(); }
extern "C" int cmp_open_url(const char* url) { return SDL_OpenURL(url); }
extern "C" char* cmp_get_clipboard() { return SDL_GetClipboardText(); }
extern "C" int cmp_set_clipboard(const char* value) { return SDL_SetClipboardText(value); }
extern "C" void cmp_free(void* ptr) { SDL_free(ptr); }
