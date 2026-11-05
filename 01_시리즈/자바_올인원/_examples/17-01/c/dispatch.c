// 17-01 비교용: 실행 중에 고른 함수를 함수 포인터로 부르는 반복문. gcc -O2 dispatch.c -o dispatch
#include <stdio.h>
#include <stdlib.h>
#include <time.h>
typedef long (*op_t)(long, long);
long add(long x, long y) { return x + y; }
long sub(long x, long y) { return x - y; }
long xor_(long x, long y) { return x ^ y; }
static double now_ms(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e3 + t.tv_nsec / 1e6; }
int main(int argc, char** argv) {
    op_t ops[] = { add, sub, xor_ };
    op_t op = ops[argc > 1 ? atoi(argv[1]) : 0];        // 실행할 때 정해짐 → 컴파일러는 모름
    double best = 1e18; long acc = 0;
    for (int r = 0; r < 10; r++) {
        double s = now_ms();
        for (long i = 0; i < 200000000L; i++) acc = op(acc, i);
        double d = now_ms() - s; if (d < best) best = d;
    }
    printf("함수 포인터 호출 2억 번: 가장 빠른 %.1f ms (%.2f ns/번) · %ld\n", best, best * 1e6 / 2e8, acc);
    return 0;
}
