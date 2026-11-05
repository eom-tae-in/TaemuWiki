// 17-01 비교용: 같은 행렬 곱(256×256 double)을 C로. gcc -O2 matmul.c -o matmul
#include <stdio.h>
#include <stdlib.h>
#include <time.h>
#define N 256
static double a[N*N], b[N*N], c[N*N];
static double now_ms(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e3 + t.tv_nsec / 1e6; }
static void mul(void) {
    for (int i = 0; i < N; i++)
        for (int k = 0; k < N; k++) {
            double aik = a[i*N + k];
            for (int j = 0; j < N; j++) c[i*N + j] += aik * b[k*N + j];
        }
}
int main(void) {
    for (int i = 0; i < N*N; i++) { a[i] = (i % 7) * 0.5; b[i] = (i % 5) * 0.25; }
    double best = 1e18, first = 0;
    for (int r = 0; r < 30; r++) {
        for (int i = 0; i < N*N; i++) c[i] = 0;
        double s = now_ms(); mul(); double d = now_ms() - s;
        if (r == 0) first = d;
        if (d < best) best = d;
    }
    double sum = 0; for (int i = 0; i < N*N; i++) sum += c[i];
    printf("matmul 첫 번째 %.2f ms · 가장 빠른 %.2f ms · 합 %.1f\n", first, best, sum);
    return 0;
}
