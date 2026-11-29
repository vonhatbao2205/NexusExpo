// touchplay: replays a multi-touch timeline on an emulator touchscreen.
// Usage: touchplay /dev/input/eventN timeline.txt
// Timeline lines: <t_ms> <d|m|u> <slot> <rawX> <rawY>   (raw = 0..32767)
// Lines sharing a timestamp are sent in one SYN_REPORT frame.
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

typedef struct { double t; char a; int slot, x, y; } Ev;

static int fd;
static void emit(int type, int code, int value) {
  struct input_event e;
  memset(&e, 0, sizeof e);
  e.type = type; e.code = code; e.value = value;
  if (write(fd, &e, sizeof e) != sizeof e) { perror("write"); exit(1); }
}

int main(int argc, char **argv) {
  if (argc < 3) { fprintf(stderr, "usage: %s dev timeline\n", argv[0]); return 2; }
  fd = open(argv[1], O_WRONLY);
  if (fd < 0) { perror("open"); return 1; }
  FILE *f = fopen(argv[2], "r");
  if (!f) { perror("fopen"); return 1; }
  int cap = 4096, n = 0;
  Ev *ev = malloc(sizeof(Ev) * cap);
  char line[256];
  while (fgets(line, sizeof line, f)) {
    if (line[0] == '#' || line[0] == '\n') continue;
    if (n == cap) { cap *= 2; ev = realloc(ev, sizeof(Ev) * cap); }
    if (sscanf(line, "%lf %c %d %d %d", &ev[n].t, &ev[n].a, &ev[n].slot, &ev[n].x, &ev[n].y) == 5) n++;
  }
  fclose(f);
  static int tracking = 100;
  struct timespec start;
  clock_gettime(CLOCK_MONOTONIC, &start);
  printf("start_monotonic_ns %lld\n", (long long)start.tv_sec * 1000000000LL + start.tv_nsec);
  fflush(stdout);
  int i = 0;
  while (i < n) {
    double t = ev[i].t;
    long long ns = (long long)start.tv_sec * 1000000000LL + start.tv_nsec + (long long)(t * 1e6);
    struct timespec at = { ns / 1000000000LL, ns % 1000000000LL };
    while (clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &at, NULL) == EINTR) {}
    int touching = 0;
    for (; i < n && ev[i].t == t; i++) {
      Ev *e = &ev[i];
      emit(EV_ABS, ABS_MT_SLOT, e->slot);
      if (e->a == 'u') { emit(EV_ABS, ABS_MT_TRACKING_ID, -1); continue; }
      if (e->a == 'd') emit(EV_ABS, ABS_MT_TRACKING_ID, tracking++);
      emit(EV_ABS, ABS_MT_POSITION_X, e->x);
      emit(EV_ABS, ABS_MT_POSITION_Y, e->y);
      emit(EV_ABS, ABS_MT_PRESSURE, 512);
      emit(EV_ABS, ABS_MT_TOUCH_MAJOR, 8);
      touching = 1;
    }
    (void)touching;
    emit(EV_SYN, SYN_REPORT, 0);
  }
  close(fd);
  return 0;
}
