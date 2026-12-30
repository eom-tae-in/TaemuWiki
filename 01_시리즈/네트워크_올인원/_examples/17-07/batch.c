// 연결 64개가 한꺼번에 말할 때, 모두 읽는 세 가지 방법.  batch each|epoll|ring [되풀이]
#include <liburing.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/epoll.h>
#include <sys/socket.h>
#include <time.h>
#include <unistd.h>
#define N 64

static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e6 + t.tv_nsec / 1e3; }
int main(int argc, char **argv) {
    char way = argv[1][1]; int times = argc > 2 ? atoi(argv[2]) : 20000, two[N][2], ep = epoll_create1(0); static char b[N][100]; double spent = 0;
    struct io_uring ring; int bad = io_uring_queue_init(N, &ring, 0);
    if (way == 'i' && bad) { printf("io_uring을 못 열어요: %s\n", strerror(-bad)); return 1; }
    for (int i = 0; i < N; i++) {
        if (socketpair(AF_UNIX, SOCK_STREAM, 0, two[i])) return 1;
        struct epoll_event e = {.events = EPOLLIN, .data.fd = i}; epoll_ctl(ep, EPOLL_CTL_ADD, two[i][0], &e);
    }
    for (int k = 0; k < times; k++) {
        for (int i = 0; i < N; i++) if (write(two[i][1], "hello", 5) != 5) return 1;
        double t = now(); int got = 0;
        if (way == 'a') for (int i = 0; i < N; i++) got += read(two[i][0], b[i], 100);              // each: 하나씩 읽어요
        if (way == 'p') {                                                                             // epoll: 누가 말했는지 듣고 하나씩 읽어요
            struct epoll_event e[N]; int m = epoll_wait(ep, e, N, -1); for (int i = 0; i < m; i++) got += read(two[e[i].data.fd][0], b[i], 100);
        }
        if (way == 'i') {                                                                             // ring: 부탁 64개를 적어 두고 커널을 한 번 불러요
            for (int i = 0; i < N; i++) io_uring_prep_recv(io_uring_get_sqe(&ring), two[i][0], b[i], 100, 0);
            io_uring_submit_and_wait(&ring, N);
            struct io_uring_cqe *c; for (int i = 0; i < N; i++) { io_uring_wait_cqe(&ring, &c); got += c->res; io_uring_cqe_seen(&ring, c); }
        }
        spent += now() - t; if (got != N * 5) return 1;
    }
    printf("%-6s 64개를 모두 읽는 데 %5.1fus\n", argv[1], spent / times);
}
