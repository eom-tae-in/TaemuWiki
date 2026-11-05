/* 수동 메모리 관리의 세 가지 실수와 비용 — C로 직접 보기 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <sys/resource.h>

static long rss_kb(void) { FILE *f = fopen("/proc/self/statm", "r"); long pages = 0, res = 0; if (f) { fscanf(f, "%ld %ld", &pages, &res); fclose(f); } return res * 4; }

int main(int argc, char **argv) {
    const char *mode = argc > 1 ? argv[1] : "leak";
    if (strcmp(mode, "leak") == 0) {                       /* ① 해제를 잊으면 */
        long before = rss_kb();
        for (int i = 0; i < 200; i++) { char *p = malloc(1 << 20); memset(p, 1, 1 << 20); /* free(p) 를 잊음 */ }
        printf("free 없이 1 MiB × 200번 → RSS %+ld MiB\n", (rss_kb() - before) / 1024);
        before = rss_kb();
        for (int i = 0; i < 200; i++) { char *p = malloc(1 << 20); memset(p, 1, 1 << 20); free(p); }
        printf("free 하면                 → RSS %+ld MiB\n", (rss_kb() - before) / 1024);
    } else if (strcmp(mode, "dangling") == 0) {            /* ② 해제한 뒤에 쓰면 */
        int *a = malloc(sizeof(int) * 4); a[0] = 42;
        free(a);
        int *b = malloc(sizeof(int) * 4); b[0] = 7;         /* 같은 자리를 다시 받을 수 있음 */
        printf("free한 a[0]을 읽으면 %d (a와 b가 같은 자리? %s)\n", a[0], a == b ? "예" : "아니요");
    } else if (strcmp(mode, "double") == 0) {              /* ③ 두 번 해제하면 */
        int *a = malloc(64);
        free(a);
        printf("두 번째 free 직전…\n"); fflush(stdout);
        free(a);
        printf("(여기는 오지 않아요)\n");
    } else if (strcmp(mode, "speed") == 0) {               /* ④ 작은 객체 1,000만 개 */
        struct timespec t0, t1; long n = 10000000; long s = 0;
        clock_gettime(CLOCK_MONOTONIC, &t0);
        for (long i = 0; i < n; i++) { long *p = malloc(32); p[0] = i; s += p[0]; free(p); }
        clock_gettime(CLOCK_MONOTONIC, &t1);
        printf("malloc(32)+free × 1,000만: %.1f ns/개 (%ld)\n", ((t1.tv_sec - t0.tv_sec) * 1e9 + (t1.tv_nsec - t0.tv_nsec)) / n, s & 1);
    }
    return 0;
}
