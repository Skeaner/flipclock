#include <ctype.h>
#include <errno.h>
#include <math.h>
#include <stdlib.h>
#include <string.h>

#include "flipclock.h"
#include "clock.h"
#include "card.h"

#define WINDOW_WIDTH 800
#define WINDOW_HEIGHT 600
#define PI 3.14159265358979323846
#define WAVE_TEX_W 320
#define WAVE_TEX_H 180

static void _flipclock_clock_close_date_font(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	if (clock->date_font != NULL) {
		TTF_CloseFont(clock->date_font);
		clock->date_font = NULL;
		clock->date_font_size = 0;
	}
}

static void _flipclock_clock_open_date_font(struct flipclock_clock *clock,
					    int font_size)
{
	RETURN_IF_FAIL(clock != NULL);

	if (font_size < 1)
		font_size = 1;
	if (clock->date_font != NULL && clock->date_font_size == font_size)
		return;
	_flipclock_clock_close_date_font(clock);
	LOG_DEBUG("Opening date font from `%s` with size `%d`.\n",
		  clock->app->font_path, font_size);
	clock->date_font = TTF_OpenFont(clock->app->font_path, font_size);
	if (clock->date_font == NULL) {
		LOG_ERROR("%s\n", TTF_GetError());
		exit(EXIT_FAILURE);
	}
	clock->date_font_size = font_size;
}

static void _flipclock_clock_destroy_date_texture(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	if (clock->date_texture != NULL) {
		SDL_DestroyTexture(clock->date_texture);
		clock->date_texture = NULL;
	}
}

static void _flipclock_clock_render_date(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	const struct flipclock *app = clock->app;
	_flipclock_clock_destroy_date_texture(clock);
	if (!app->show_date || clock->date_text[0] == '\0' ||
	    clock->date_font == NULL)
		return;

	SDL_Color color = app->has_date_color ? app->date_color :
						app->text_color;
	SDL_Surface *surface =
		TTF_RenderUTF8_Blended(clock->date_font, clock->date_text,
				       color);
	if (surface == NULL) {
		LOG_ERROR("%s\n", TTF_GetError());
		return;
	}
	clock->date_texture =
		SDL_CreateTextureFromSurface(clock->renderer, surface);
	if (clock->date_texture == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		SDL_FreeSurface(surface);
		return;
	}
	SDL_SetTextureBlendMode(clock->date_texture, SDL_BLENDMODE_BLEND);
	int surf_h = surface->h;
	int ink_top = surf_h;
	int ink_bottom = -1;
	if (surface->format != NULL && surface->format->BytesPerPixel == 4) {
		if (SDL_MUSTLOCK(surface))
			SDL_LockSurface(surface);
		Uint32 amask = surface->format->Amask;
		int ashift = surface->format->Ashift;
		for (int y = 0; y < surf_h; ++y) {
			const Uint32 *row =
				(const Uint32 *)((const Uint8 *)surface->pixels +
						 y * surface->pitch);
			for (int x = 0; x < surface->w; ++x) {
				Uint8 a = (Uint8)((row[x] & amask) >> ashift);
				if (a > 16) {
					if (y < ink_top)
						ink_top = y;
					if (y > ink_bottom)
						ink_bottom = y;
					break;
				}
			}
		}
		if (SDL_MUSTLOCK(surface))
			SDL_UnlockSurface(surface);
	}
	int dst_w = surface->w;
	int dst_h = surf_h;
	SDL_FreeSurface(surface);

	double scale = 1.0;
	int max_w = (int)(clock->w * 0.9);
	if (max_w > 0 && dst_w > max_w) {
		scale = (double)max_w / dst_w;
		dst_w = (int)(dst_w * scale);
		dst_h = (int)(dst_h * scale);
	}
	if (dst_w < 1)
		dst_w = 1;
	if (dst_h < 1)
		dst_h = 1;
	int y_offset = 0;
	if (ink_bottom >= ink_top) {
		int ink_center = (ink_top + ink_bottom) / 2;
		y_offset = (int)(((surf_h / 2) - ink_center) * scale);
	}
	clock->date_rect.x = (clock->w - dst_w) / 2;
	clock->date_rect.y = clock->date_area_y +
			     (clock->date_area_h - dst_h) / 2 + y_offset;
	int min_y = (ink_bottom >= ink_top) ? -(int)(ink_top * scale) : 0;
	if (clock->date_rect.y < min_y)
		clock->date_rect.y = min_y;
	clock->date_rect.w = dst_w;
	clock->date_rect.h = dst_h;
}

static double _wave_smoothstep(double edge0, double edge1, double x)
{
	double t = (x - edge0) / (edge1 - edge0);
	if (t < 0.0)
		t = 0.0;
	else if (t > 1.0)
		t = 1.0;
	return t * t * (3.0 - 2.0 * t);
}

static double _wave_gauss(double dist, double sigma)
{
	static double lut[256];
	static bool ready = false;
	if (!ready) {
		for (int i = 0; i < 256; ++i) {
			double z = ((double)i / 255.0) * 4.0;
			lut[i] = exp(-0.5 * z * z);
		}
		ready = true;
	}
	double z = dist / sigma;
	if (z >= 4.0)
		return 0.0;
	int idx = (int)(z * (255.0 / 4.0));
	if (idx < 0)
		idx = 0;
	else if (idx > 255)
		idx = 255;
	return lut[idx];
}

static void _flipclock_clock_destroy_wave_texture(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	if (clock->wave_texture != NULL) {
		SDL_DestroyTexture(clock->wave_texture);
		clock->wave_texture = NULL;
	}
}

static bool _flipclock_clock_ensure_wave_texture(struct flipclock_clock *clock)
{
	RETURN_VAL_IF_FAIL(clock != NULL, false);

	if (clock->wave_texture != NULL)
		return true;
	SDL_SetHint(SDL_HINT_RENDER_SCALE_QUALITY, "1");
	clock->wave_texture = SDL_CreateTexture(clock->renderer,
						SDL_PIXELFORMAT_ARGB8888,
						SDL_TEXTUREACCESS_STREAMING,
						WAVE_TEX_W, WAVE_TEX_H);
	if (clock->wave_texture == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		return false;
	}
	SDL_SetTextureBlendMode(clock->wave_texture, SDL_BLENDMODE_ADD);
	return true;
}

static void _flipclock_clock_draw_wave(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	const struct flipclock *app = clock->app;
	if (!app->wave_active || app->wave_duration <= 0 || clock->w <= 0 ||
	    clock->h <= 0)
		return;

	Uint32 elapsed_ms = SDL_GetTicks() - app->wave_start_tick;
	double duration_ms = (double)app->wave_duration * 1000.0;
	double p = (double)elapsed_ms / duration_ms;
	if (p < 0.0)
		p = 0.0;
	if (p >= 1.0)
		return;

	if (!_flipclock_clock_ensure_wave_texture(clock))
		return;

	void *pixels = NULL;
	int pitch = 0;
	if (SDL_LockTexture(clock->wave_texture, NULL, &pixels, &pitch) != 0) {
		LOG_ERROR("%s\n", SDL_GetError());
		return;
	}

	double time_sec = (double)elapsed_ms / 1000.0;
	double fade = _wave_smoothstep(0.0, 0.14, p) *
		      _wave_smoothstep(1.0, 0.86, p);
	double p_glide = 0.35 * p + 0.65 * _wave_smoothstep(0.0, 1.0, p);
	double cx_norm = -0.22 + 1.44 * p_glide;
	double breath = 1.0 + 0.22 * sin(time_sec * 1.35);

	for (int yi = 0; yi < WAVE_TEX_H; ++yi) {
		double yn = (double)yi / (WAVE_TEX_H - 1.0);
		double e1 = cx_norm +
			    (0.095 * breath) *
				    sin(PI * yn * 1.35 - time_sec * 1.55 + 0.8) +
			    0.028 * sin(2.0 * PI * yn * 1.25 + time_sec * 2.15);
		double e2 = cx_norm -
			    0.075 * sin(PI * yn * 1.15 + time_sec * 1.15 + 0.3) +
			    0.026 * cos(PI * yn * 1.9 - time_sec * 1.85);
		double e3 = cx_norm - 0.045 +
			    0.068 * sin(PI * yn * 1.65 - time_sec * 2.05 + 2.1) +
			    0.018 * sin(3.0 * PI * yn + time_sec * 2.5);

		double left = e1 < e2 ? e1 : e2;
		double right = e1 > e2 ? e1 : e2;
		double span = right - left;
		if (span < 0.012)
			span = 0.012;

		double pinch = 0.090 / (span + 0.042);
		if (pinch > 1.65)
			pinch = 1.65;
		double shimmer = 0.68 + 0.32 * sin(PI * yn * 1.7 - time_sec * 2.3);
		double v_mod = (0.68 + 0.32 * sin(PI * (0.10 + 0.80 * yn))) *
			       shimmer;
		double mid = 0.5 * (e1 + e2);
		double row_scale = v_mod * fade;

		Uint32 *row = (Uint32 *)((Uint8 *)pixels + yi * pitch);
		for (int xi = 0; xi < WAVE_TEX_W; ++xi) {
			double xn = (double)xi / (WAVE_TEX_W - 1.0);
			double val = 0.0;

			if (xn > left - 0.018 && xn < right + 0.018) {
				double in_mask =
					_wave_smoothstep(left - 0.018,
							 left + 0.010, xn) *
					_wave_smoothstep(right + 0.018,
							 right - 0.010, xn);
				if (in_mask > 0.001) {
					double u = (e1 >= e2) ?
							   (xn - left) / span :
							   (right - xn) / span;
					if (u < 0.0)
						u = 0.0;
					else if (u > 1.0)
						u = 1.0;
					val += in_mask * (0.18 + 0.82 * u * u) *
					       0.115 * pinch;
				}
			}

			double d1 = fabs(xn - e1);
			if (d1 < 0.09)
				val += _wave_gauss(d1, 0.015) * 0.115;

			double d2 = fabs(xn - e2);
			if (d2 < 0.10)
				val += _wave_gauss(d2, 0.020) * 0.068;

			double d3 = fabs(xn - e3);
			if (d3 < 0.08)
				val += _wave_gauss(d3, 0.017) * 0.052;

			double dm = fabs(xn - mid);
			if (dm < 0.24)
				val += _wave_gauss(dm, 0.068) * 0.036;

			val *= row_scale;
			if (val > 1.0)
				val = 1.0;
			Uint32 v = (Uint32)(val * 255.0);
			row[xi] = (0xffU << 24) | (v << 16) | (v << 8) | v;
		}
	}

	SDL_UnlockTexture(clock->wave_texture);
	SDL_RenderCopy(clock->renderer, clock->wave_texture, NULL, NULL);
}

static void _flipclock_clock_update_layout(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	const struct flipclock *app = clock->app;
	SDL_Rect hour_rect;
	SDL_Rect minute_rect;
	SDL_Rect second_rect;
	int cards_length = app->show_second ? 3 : 2;
	int spaces_length = cards_length + 1;
	bool landscape = clock->w >= clock->h;
	int space_size;
	int card_size;

	// space/card = 1/8.
	/**
	 * In best condition, we have 1 + 8 + 1 + 8 + 1. However, the other
	 * length of window might be smaller, and the card is less than 8. We
	 * will enlarge the spaces of begining and end, so only care about
	 * spaces between cards when calculating position.
	 */
	if (landscape) {
		space_size = clock->w / (cards_length * 8 + spaces_length);
		int min_height = (int)(clock->h * 0.8);
		int min_width =
			clock->w * 8 / (cards_length * 8 + spaces_length);
		card_size = min_height < min_width ? min_height : min_width;
	} else {
		space_size = clock->h / (cards_length * 8 + spaces_length);
		int min_width = (int)(clock->w * 0.8);
		int min_height =
			clock->h * 8 / (cards_length * 8 + spaces_length);
		card_size = min_height < min_width ? min_height : min_width;
	}
	card_size = (int)(card_size * app->card_scale);
	if (card_size < 1)
		card_size = 1;

	int cards_block_h = landscape ?
				    card_size :
				    (card_size * cards_length +
				     space_size * (spaces_length - 2));
	int cards_top = (clock->h - cards_block_h) / 2;

	if (app->show_date) {
		int date_font_size = (int)(card_size * 0.14 * app->date_scale);
		if (date_font_size < 1)
			date_font_size = 1;
		_flipclock_clock_open_date_font(clock, date_font_size);
		int date_h = TTF_FontHeight(clock->date_font);
		int date_gap = space_size / 2;
		int max_total_h = (int)(clock->h * 0.92);
		int total_h = date_h + date_gap + cards_block_h;
		if (max_total_h > 0 && total_h > max_total_h) {
			double shrink = (double)max_total_h / total_h;
			card_size = (int)(card_size * shrink);
			if (card_size < 1)
				card_size = 1;
			space_size = (int)(space_size * shrink);
			date_gap = space_size / 2;
			date_font_size =
				(int)(card_size * 0.14 * app->date_scale);
			if (date_font_size < 1)
				date_font_size = 1;
			_flipclock_clock_open_date_font(clock, date_font_size);
			date_h = TTF_FontHeight(clock->date_font);
			cards_block_h =
				landscape ?
					card_size :
					(card_size * cards_length +
					 space_size * (spaces_length - 2));
			total_h = date_h + date_gap + cards_block_h;
		}
		int block_top = (clock->h - total_h) / 2;
		if (block_top < 0)
			block_top = 0;
		clock->date_area_y = block_top;
		clock->date_area_h = date_h;
		cards_top = block_top + date_h + date_gap;
		clock->date_should_redraw = true;
	}

	if (landscape) {
		hour_rect.x = (clock->w - card_size * cards_length -
			       space_size * (spaces_length - 2)) /
			      2;
		hour_rect.y = cards_top;
		hour_rect.w = card_size;
		hour_rect.h = card_size;
		flipclock_card_set_rect(clock->hour, hour_rect);

		minute_rect.x = hour_rect.x + hour_rect.w + space_size;
		minute_rect.y = hour_rect.y;
		minute_rect.w = card_size;
		minute_rect.h = card_size;
		flipclock_card_set_rect(clock->minute, minute_rect);

		if (app->show_second) {
			second_rect.x = hour_rect.x + hour_rect.w + space_size +
					minute_rect.w + space_size;
			second_rect.y = hour_rect.y;
			second_rect.w = card_size;
			second_rect.h = card_size;
			flipclock_card_set_rect(clock->second, second_rect);
		}
	} else {
		hour_rect.x = (clock->w - card_size) / 2;
		hour_rect.y = cards_top;
		hour_rect.w = card_size;
		hour_rect.h = card_size;
		flipclock_card_set_rect(clock->hour, hour_rect);

		minute_rect.y = hour_rect.y + hour_rect.h + space_size;
		minute_rect.x = hour_rect.x;
		minute_rect.w = card_size;
		minute_rect.h = card_size;
		flipclock_card_set_rect(clock->minute, minute_rect);

		if (app->show_second) {
			second_rect.y = hour_rect.y + hour_rect.h + space_size +
					minute_rect.h + space_size;
			second_rect.x = hour_rect.x;
			second_rect.w = card_size;
			second_rect.h = card_size;
			flipclock_card_set_rect(clock->second, second_rect);
		}
	}
}

static void _flipclock_clock_create_cards(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	struct flipclock *app = clock->app;

	clock->hour = flipclock_card_create(app, clock->renderer);
	clock->minute = flipclock_card_create(app, clock->renderer);
	clock->second = NULL;
	if (app->show_second)
		clock->second = flipclock_card_create(app, clock->renderer);
	_flipclock_clock_update_layout(clock);
}

struct flipclock_clock *flipclock_clock_create(struct flipclock *app, int i)
{
	RETURN_VAL_IF_FAIL(app != NULL, NULL);

	/**
	 * We need `SDL_WINDOW_RESIZABLE` for auto-rotate while fullscreen on
	 * Android.
	 *
	 * Being HiDPI aware aware on macOS requires extra files, we don't have
	 * it so disable this currently.
	 */
	unsigned int flags = SDL_WINDOW_SHOWN |
#ifndef __APPLE__
		SDL_WINDOW_ALLOW_HIGHDPI |
#endif
		SDL_WINDOW_RESIZABLE;
	if (app->full) {
		flags = SDL_WINDOW_SHOWN | SDL_WINDOW_RESIZABLE |
#ifndef __APPLE__
			SDL_WINDOW_ALLOW_HIGHDPI |
#endif
			SDL_WINDOW_FULLSCREEN_DESKTOP;
	}
	struct flipclock_clock *clock = malloc(sizeof(*clock));
	if (clock == NULL) {
		LOG_ERROR("Failed to create clock!");
		exit(EXIT_FAILURE);
	}
	clock->app = app;
	clock->date_font = NULL;
	clock->date_texture = NULL;
	clock->wave_texture = NULL;
	clock->date_rect.x = 0;
	clock->date_rect.y = 0;
	clock->date_rect.w = 0;
	clock->date_rect.h = 0;
	clock->date_font_size = 0;
	clock->date_area_y = 0;
	clock->date_area_h = 0;
	clock->date_text[0] = '\0';
	clock->date_should_redraw = false;
	clock->waiting = false;
	clock->i = i;
	SDL_Rect display_bounds;
	SDL_GetDisplayBounds(i, &display_bounds);
	// Give each window a unique title.
	char window_title[MAX_BUFFER_LENGTH];
	snprintf(window_title, MAX_BUFFER_LENGTH, PROGRAM_TITLE " %d", i);
	if (app->full)
		clock->window = SDL_CreateWindow(window_title, display_bounds.x,
						 display_bounds.y,
						 display_bounds.w,
						 display_bounds.h, flags);
	else
		clock->window = SDL_CreateWindow(
			window_title,
			display_bounds.x +
				(display_bounds.w - WINDOW_WIDTH) / 2,
			display_bounds.y +
				(display_bounds.h - WINDOW_HEIGHT) / 2,
			WINDOW_WIDTH, WINDOW_HEIGHT, flags);
	if (clock->window == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		exit(EXIT_FAILURE);
	}
	// Get actual window size after create it.
	SDL_GetWindowSize(clock->window, &clock->w, &clock->h);
	clock->renderer = SDL_CreateRenderer(
		clock->window, -1,
		SDL_RENDERER_ACCELERATED | SDL_RENDERER_TARGETTEXTURE |
			SDL_RENDERER_PRESENTVSYNC);
	if (clock->renderer == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		exit(EXIT_FAILURE);
	}
	SDL_SetRenderDrawBlendMode(clock->renderer, SDL_BLENDMODE_BLEND);
	_flipclock_clock_create_cards(clock);
	return clock;
}

#if defined(_WIN32)
/**
 * Create clock from given HWND, which should be a subwindow of screensaver
 * preview.
 */
struct flipclock_clock *flipclock_clock_create_preview(struct flipclock *app)
{
	RETURN_VAL_IF_FAIL(app != NULL, NULL);

	struct flipclock_clock *clock = malloc(sizeof(*clock));
	if (clock == NULL) {
		LOG_ERROR("Failed to create clock!");
		exit(EXIT_FAILURE);
	}
	clock->app = app;
	clock->date_font = NULL;
	clock->date_texture = NULL;
	clock->wave_texture = NULL;
	clock->date_rect.x = 0;
	clock->date_rect.y = 0;
	clock->date_rect.w = 0;
	clock->date_rect.h = 0;
	clock->date_font_size = 0;
	clock->date_area_y = 0;
	clock->date_area_h = 0;
	clock->date_text[0] = '\0';
	clock->date_should_redraw = false;
	clock->waiting = false;
	clock->i = 0;
	clock->window = SDL_CreateWindowFrom(app->preview_window);
	if (clock->window == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		exit(EXIT_FAILURE);
	}
	// Get actual window size after create it.
	SDL_GetWindowSize(clock->window, &clock->w, &clock->h);
	clock->renderer = SDL_CreateRenderer(
		clock->window, -1,
		SDL_RENDERER_ACCELERATED | SDL_RENDERER_TARGETTEXTURE |
			SDL_RENDERER_PRESENTVSYNC);
	if (clock->renderer == NULL) {
		LOG_ERROR("%s\n", SDL_GetError());
		exit(EXIT_FAILURE);
	}
	SDL_SetRenderDrawBlendMode(clock->renderer, SDL_BLENDMODE_BLEND);
	_flipclock_clock_create_cards(clock);
	return clock;
}
#endif

void flipclock_clock_set_show_second(struct flipclock_clock *clock,
				     bool show_second)
{
	RETURN_IF_FAIL(clock != NULL);

	if (show_second) {
		if (clock->second == NULL)
			clock->second = flipclock_card_create(clock->app,
							      clock->renderer);
	} else {
		if (clock->second != NULL) {
			flipclock_card_destory(clock->second);
			clock->second = NULL;
		}
	}
	// Toggling seconds always changes size.
	_flipclock_clock_update_layout(clock);
}

void flipclock_clock_set_show_date(struct flipclock_clock *clock,
				   bool show_date)
{
	RETURN_IF_FAIL(clock != NULL);

	if (!show_date) {
		_flipclock_clock_destroy_date_texture(clock);
		_flipclock_clock_close_date_font(clock);
	}
	_flipclock_clock_update_layout(clock);
}

void flipclock_clock_set_fullscreen(struct flipclock_clock *clock, bool full)
{
	RETURN_IF_FAIL(clock != NULL);

	// Let's find which display the clock is inside.
	SDL_Rect display_bounds;
	int clock_x;
	int clock_y;
	SDL_GetWindowPosition(clock->window, &clock_x, &clock_y);
	int clock_center_x = clock_x + clock->w / 2;
	int clock_center_y = clock_y + clock->h / 2;
	int displays_length = SDL_GetNumVideoDisplays();
	// If a clock is out of all displays it will be re-placed into the last.
	for (int i = 0; i < displays_length; ++i) {
		SDL_GetDisplayBounds(i, &display_bounds);
		if (clock_center_x >= display_bounds.x &&
		    clock_center_x < display_bounds.x + display_bounds.w &&
		    clock_center_y >= display_bounds.y &&
		    clock_center_y < display_bounds.y + display_bounds.h) {
			LOG_DEBUG("Clock `%d` is inside display `%d`.\n",
				  clock->i, i);
			break;
		}
	}
	if (full) {
		// Move clocks to their placed displays.
		SDL_SetWindowPosition(clock->window, display_bounds.x,
				      display_bounds.y);
		SDL_SetWindowFullscreen(clock->window,
					SDL_WINDOW_FULLSCREEN_DESKTOP);
		SDL_GetWindowSize(clock->window, &clock->w, &clock->h);
		LOG_DEBUG("Set clock `%d` to fullscreen with size `%dx%d`.\n",
			  clock->i, clock->w, clock->h);
	} else {
		SDL_SetWindowFullscreen(clock->window, 0);
		/**
		 * We need to restore window first, because if started in
		 * fullscreen mode, it will be maximized when turning off
		 * fullscreen mode and we cannot set window size. Looks like
		 * a strange bug.
		 */
		SDL_RestoreWindow(clock->window);
		SDL_SetWindowSize(clock->window, WINDOW_WIDTH, WINDOW_HEIGHT);
		SDL_SetWindowPosition(
			clock->window,
			display_bounds.x +
				(display_bounds.w - WINDOW_WIDTH) / 2,
			display_bounds.y +
				(display_bounds.h - WINDOW_HEIGHT) / 2);
		SDL_GetWindowSize(clock->window, &clock->w, &clock->h);
		LOG_DEBUG("Set clock `%d` to windowed.\n", clock->i);
	}
	// Toggling fullscreen always changes size.
	_flipclock_clock_update_layout(clock);
}

void flipclock_clock_set_hour(struct flipclock_clock *clock, const char hour[],
			      bool flip)
{
	// Text can be NULL to clear card.
	RETURN_IF_FAIL(clock != NULL);

	flipclock_card_set_text(clock->hour, hour);
	if (flip)
		flipclock_card_flip(clock->hour);
}

void flipclock_clock_set_minute(struct flipclock_clock *clock,
				const char minute[], bool flip)
{
	// Text can be NULL to clear card.
	RETURN_IF_FAIL(clock != NULL);

	flipclock_card_set_text(clock->minute, minute);
	if (flip)
		flipclock_card_flip(clock->minute);
}

void flipclock_clock_set_second(struct flipclock_clock *clock,
				const char second[], bool flip)
{
	// Text can be NULL to clear card.
	RETURN_IF_FAIL(clock != NULL);

	if (!clock->app->show_second)
		return;

	flipclock_card_set_text(clock->second, second);
	if (flip)
		flipclock_card_flip(clock->second);
}

void flipclock_clock_set_ampm(struct flipclock_clock *clock, const char ampm[])
{
	// Text can be NULL to clear card.
	RETURN_IF_FAIL(clock != NULL);

	flipclock_card_set_sub_text(clock->hour, ampm);
	// Set ampm should never flip a card.
}

void flipclock_clock_set_date(struct flipclock_clock *clock, const char date[])
{
	// Text can be NULL to clear date.
	RETURN_IF_FAIL(clock != NULL);

	if (date == NULL) {
		clock->date_text[0] = '\0';
	} else {
		strncpy(clock->date_text, date, MAX_BUFFER_LENGTH);
		clock->date_text[MAX_BUFFER_LENGTH - 1] = '\0';
	}
	clock->date_should_redraw = true;
}

void flipclock_clock_handle_window_event(struct flipclock_clock *clock,
					 SDL_Event event)
{
	RETURN_IF_FAIL(clock != NULL);

	const struct flipclock *app = clock->app;
	int clock_i = clock->i;
	switch (event.window.event) {
	case SDL_WINDOWEVENT_SIZE_CHANGED:
		/**
		 * Only re-render when size changed.
		 * Windows may send event when size
		 * not changed, and cause strange bugs.
		 */
		if (event.window.data1 != clock->w ||
		    event.window.data2 != clock->h) {
			clock->w = event.window.data1;
			clock->h = event.window.data2;
			LOG_DEBUG("New window size for "
				  "clock `%d` is `%dx%d`.\n",
				  clock->i, clock->w, clock->h);
			_flipclock_clock_update_layout(clock);
		}
		break;
	case SDL_WINDOWEVENT_MINIMIZED:
		clock->waiting = true;
		break;
	// `RESTORED` is emitted after `MINIMIZED`.
	case SDL_WINDOWEVENT_RESTORED:
		clock->waiting = false;
		/**
		 * Sometimes when a window is restored, its texture get lost.
		 * Typically happens when we have two fullscreen clocks in
		 * one display, and the lower one is switched to top, and we
		 * have to redraw its texture.
		 */
		// XXX: It seems OK without redrawing.
		// flipclock_clock_draw(clock);
		break;
	case SDL_WINDOWEVENT_CLOSE:
		flipclock_clock_destroy(clock);
		app->clocks[clock_i] = NULL;
		/**
		 * See <https://wiki.libsdl.org/SDL_EventType#SDL_QUIT>.
		 * It seems that SDL will send SDL_QUIT automatically
		 * when all windows are closed, so we don't need to exit
		 * manually here.
		 */
		LOG_DEBUG("Clock `%d` closed!\n", clock_i);
		break;
	default:
		break;
	}
}

void flipclock_clock_animate(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	const struct flipclock *app = clock->app;
	SDL_SetRenderDrawColor(clock->renderer, app->background_color.r,
			       app->background_color.g, app->background_color.b,
			       app->background_color.a);
	SDL_RenderClear(clock->renderer);

	if (app->show_date) {
		if (clock->date_should_redraw) {
			_flipclock_clock_render_date(clock);
			clock->date_should_redraw = false;
		}
		if (clock->date_texture != NULL)
			SDL_RenderCopy(clock->renderer, clock->date_texture,
				       NULL, &clock->date_rect);
	}

	flipclock_card_animate(clock->hour);
	flipclock_card_animate(clock->minute);
	if (app->show_second)
		flipclock_card_animate(clock->second);

	_flipclock_clock_draw_wave(clock);

	SDL_RenderPresent(clock->renderer);
}

bool flipclock_clock_is_animating(struct flipclock_clock *clock)
{
	if (clock == NULL)
		return false;

	return clock->app->wave_active ||
	       flipclock_card_is_animating(clock->hour) ||
	       flipclock_card_is_animating(clock->minute) ||
	       flipclock_card_is_animating(clock->second);
}

void flipclock_clock_destroy(struct flipclock_clock *clock)
{
	RETURN_IF_FAIL(clock != NULL);

	_flipclock_clock_destroy_wave_texture(clock);
	_flipclock_clock_destroy_date_texture(clock);
	_flipclock_clock_close_date_font(clock);
	flipclock_card_destory(clock->hour);
	flipclock_card_destory(clock->minute);
	if (clock->second != NULL)
		flipclock_card_destory(clock->second);
	SDL_DestroyRenderer(clock->renderer);
	SDL_DestroyWindow(clock->window);
	free(clock);
}
