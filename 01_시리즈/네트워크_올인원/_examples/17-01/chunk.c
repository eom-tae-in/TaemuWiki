// 같은 파일을 조금씩 읽을 때와 크게 읽을 때.  chunk 파일 한번에_읽을_바이트
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/resource.h>
#include <unistd.h>

static double sec(struct timeval t) { return t.tv_sec + t.tv_usec / 1e6; }
int main(int argc, char **argv) {
    int size = atoi(argv[2]), fd = open(argv[1], O_RDONLY); char *buf = malloc(size); long calls = 0, n;
    while ((n = read(fd, buf, size)) > 0) calls++;
    struct rusage r; getrusage(RUSAGE_SELF, &r);
    printf("%7d바이트씩  read %8ld번  내 코드 %.2f초  커널 %.2f초\n", size, calls + 1, sec(r.ru_utime), sec(r.ru_stime));
}
