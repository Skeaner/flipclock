#ifndef __CLOCK_H__
#define __CLOCK_H__

#include <stdbool.h>

#include <SDL.h>
#include <SDL_ttf.h>

#include "flipclock.h"

struct flipclock_clock {
	struct flipclock *app;
	SDL_Window *window;
	SDL_Renderer *renderer;
	struct flipclock_card *hour;
	struct flipclock_card *minute;
	struct flipclock_card *second;
	TTF_Font *date_font;
	SDL_Texture *date_texture;
	SDL_Texture *wave_texture;
	SDL_Rect date_rect;
	int date_font_size;
	int date_area_y;
	int date_area_h;
	char date_text[MAX_BUFFER_LENGTH];
	bool date_should_redraw;
	int i;
	int w;
	int h;
	bool waiting;
};

struct flipclock_clock *flipclock_clock_create(struct flipclock *app, int i);
#if defined(_WIN32)
struct flipclock_clock *flipclock_clock_create_preview(struct flipclock *app);
#endif
void flipclock_clock_set_show_second(struct flipclock_clock *clock,
				     bool show_second);
void flipclock_clock_set_show_date(struct flipclock_clock *clock,
				   bool show_date);
void flipclock_clock_set_fullscreen(struct flipclock_clock *clock, bool full);
void flipclock_clock_set_hour(struct flipclock_clock *clock, const char hour[],
			      bool flip);
void flipclock_clock_set_minute(struct flipclock_clock *clock,
				const char minute[], bool flip);
void flipclock_clock_set_second(struct flipclock_clock *clock,
				const char second[], bool flip);
void flipclock_clock_set_ampm(struct flipclock_clock *clock, const char ampm[]);
void flipclock_clock_set_date(struct flipclock_clock *clock, const char date[]);
void flipclock_clock_handle_window_event(struct flipclock_clock *clock,
					 SDL_Event event);
void flipclock_clock_animate(struct flipclock_clock *clock);
bool flipclock_clock_is_animating(struct flipclock_clock *clock);
void flipclock_clock_destroy(struct flipclock_clock *clock);

#endif
