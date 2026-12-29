#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/resource.h>
#include <unistd.h>

static void show(const char *when) {
    char line[256]; long size = 0, rss = 0; struct rusage u;
    FILE *f = fopen("/proc/self/status", "r");
    while (fgets(line, sizeof line, f)) { sscanf(line, "VmSize: %ld", &size); sscanf(line, "VmRSS: %ld", &rss); }
    fclose(f); getrusage(RUSAGE_SELF, &u);
    printf("%s: 약속받은 주소 %ld MiB, 실제로 쓰는 메모리 %ld MiB, 페이지 폴트 %ld회\n", when, size / 1024, rss / 1024, u.ru_minflt);
}

int main(void) {
    size_t bytes = 200UL << 20, page = sysconf(_SC_PAGESIZE);
    printf("페이지 크기 %zu바이트\n", page);
    show("시작");
    char *p = malloc(bytes);                                   /* 200 MiB를 달라고 한다 */
    show("malloc 직후");
    for (size_t i = 0; i < bytes / 2; i += page) p[i] = 1;     /* 앞의 절반만 페이지마다 한 번 건드린다 */
    show("절반을 건드린 뒤");
    for (size_t i = 0; i < bytes / 2; i += page) p[i] = 2;     /* 같은 곳을 다시 건드린다 */
    show("같은 곳을 다시");
    free(p);
    show("free 뒤");
}
