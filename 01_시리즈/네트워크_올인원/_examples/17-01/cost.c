// 함수를 부르는 것, 커널에 부탁하는 것, 다른 프로세스로 바뀌는 것이 얼마나 걸리는지 재요
#define _GNU_SOURCE
#include <sched.h>
#include <stdio.h>
#include <sys/syscall.h>
#include <time.h>
#include <unistd.h>

static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e9 + t.tv_nsec; }
__attribute__((noinline)) static long plain(long x) { __asm__ volatile("" : "+r"(x)); return x + 1; }

int main(void) {
    const int N = 2000000, M = 50000; long x = 0;
    double a = now(); for (int i = 0; i < N; i++) x = plain(x);
    double b = now(); for (int i = 0; i < N; i++) x += syscall(SYS_getppid);          // 커널에 가서 숫자 하나만 받아 와요
    double c = now();
    printf("함수 부르기       %7.1f ns\n시스템 콜         %7.1f ns\n", (b - a) / N, (c - b) / N);

    cpu_set_t one; CPU_ZERO(&one); CPU_SET(0, &one); sched_setaffinity(0, sizeof one, &one);   // 둘이 CPU 하나를 나눠 쓰게 해요
    int go[2], back[2]; char ch = 'x'; if (pipe(go) || pipe(back)) return 1;
    if (fork() == 0) { while (read(go[0], &ch, 1) == 1) if (write(back[1], &ch, 1) != 1) break; _exit(0); }
    close(go[0]); double d = now();
    for (int i = 0; i < M; i++) if (write(go[1], &ch, 1) != 1 || read(back[0], &ch, 1) != 1) return 1;
    double e = now(); close(go[1]);
    printf("문맥 교환 (한 번) %7.1f ns   한 바퀴에 두 번, read와 write 포함\n", (e - d) / M / 2);
    return x == 42;
}
