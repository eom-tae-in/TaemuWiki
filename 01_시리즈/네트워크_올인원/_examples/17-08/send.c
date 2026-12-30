// 메모리에 올라와 있는 파일을 소켓으로 보내는 두 가지 방법. 보내는 쪽이 쓴 CPU만 재요.  send 파일 한번에_읽을_바이트|sendfile
#define _GNU_SOURCE
#include <arpa/inet.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/resource.h>
#include <sys/sendfile.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <unistd.h>

static double sec(struct timeval t) { return t.tv_sec * 1e3 + t.tv_usec / 1e3; }
int main(int argc, char **argv) {
    struct sockaddr_in at = {.sin_family = AF_INET, .sin_port = htons(8080), .sin_addr.s_addr = inet_addr("127.0.0.1")}; int on = 1;
    int door = socket(AF_INET, SOCK_STREAM, 0); setsockopt(door, SOL_SOCKET, SO_REUSEADDR, &on, sizeof on);
    if (bind(door, (void *)&at, sizeof at) || listen(door, 1)) { perror("8080을 못 열었어요"); return 1; }
    if (fork() == 0) {                                                   // 받는 쪽: 앱으로 복사하지 않고 버려요
        int s = socket(AF_INET, SOCK_STREAM, 0); connect(s, (void *)&at, sizeof at);
        while (recv(s, 0, 1 << 20, MSG_TRUNC) > 0) { } _exit(0);
    }
    int guest = accept(door, 0, 0), file = open(argv[1], O_RDONLY); struct stat st; fstat(file, &st); long n, calls = 0; int size = atoi(argv[2]); char *b = malloc(size + 1);
    struct rusage r0, r1; getrusage(RUSAGE_SELF, &r0);
    if (argv[2][0] == 's') while ((n = sendfile(guest, file, 0, st.st_size)) > 0) calls++;      // 커널 안에서 끝나요
    else while ((n = read(file, b, size)) > 0) { if (write(guest, b, n) != n) return 1; calls += 2; }   // 앱까지 올라왔다 내려가요
    getrusage(RUSAGE_SELF, &r1); close(guest); wait(0);
    printf("%-9s %ldMB   시스템 콜 %5ld번   보내는 쪽 CPU %4.0fms\n", argv[2], st.st_size >> 20, calls, sec(r1.ru_utime) + sec(r1.ru_stime) - sec(r0.ru_utime) - sec(r0.ru_stime));
}
