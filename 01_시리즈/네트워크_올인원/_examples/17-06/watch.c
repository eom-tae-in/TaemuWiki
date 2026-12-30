// 놀고 있는 연결이 많을 때, "누가 말했나요?"를 한 번 묻는 값.  watch 연결_수
#define _GNU_SOURCE
#include <poll.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/epoll.h>
#include <sys/select.h>
#include <sys/socket.h>
#include <time.h>
#include <unistd.h>

static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e6 + t.tv_nsec / 1e3; }
int main(int argc, char **argv) {
    int n = atoi(argv[1]), times = 2000, (*pair)[2] = malloc(sizeof(int[2]) * n); char c;
    struct pollfd *list = malloc(sizeof *list * n); int ep = epoll_create1(0), top = 0;
    for (int i = 0; i < n; i++) {
        if (socketpair(AF_UNIX, SOCK_STREAM, 0, pair[i])) { perror("연결을 더 못 만들어요"); return 1; }
        list[i] = (struct pollfd){pair[i][0], POLLIN, 0}; if (pair[i][0] > top) top = pair[i][0];
        struct epoll_event e = {.events = EPOLLIN, .data.fd = pair[i][0]}; epoll_ctl(ep, EPOLL_CTL_ADD, pair[i][0], &e);
    }
    printf("연결 %6d개", n);
    if (top < FD_SETSIZE) {
        double t = now();
        for (int k = 0; k < times; k++) {                     // select: 명단을 매번 새로 써서 넘겨요
            fd_set s; FD_ZERO(&s); for (int i = 0; i < n; i++) FD_SET(pair[i][0], &s);
            if (write(pair[n / 2][1], "x", 1) != 1 || select(top + 1, &s, 0, 0, 0) != 1) return 1;
            for (int i = 0; i < n; i++) if (FD_ISSET(pair[i][0], &s) && read(pair[i][0], &c, 1) != 1) return 1;
        }
        printf("   select %7.1fus", (now() - t) / times);
    } else printf("   select     못 씀  ");
    double t = now();
    for (int k = 0; k < times; k++) {                         // poll: 명단을 매번 통째로 넘기고, 돌아오면 처음부터 찾아요
        if (write(pair[n / 2][1], "x", 1) != 1 || poll(list, n, -1) != 1) return 1;
        for (int i = 0; i < n; i++) if (list[i].revents && read(list[i].fd, &c, 1) != 1) return 1;
    }
    printf("   poll %8.1fus", (now() - t) / times); t = now();
    for (int k = 0; k < times; k++) {                         // epoll: 명단은 커널이 갖고 있고, 말한 연결만 받아요
        struct epoll_event got[64]; if (write(pair[n / 2][1], "x", 1) != 1) return 1;
        int m = epoll_wait(ep, got, 64, -1); for (int i = 0; i < m; i++) if (read(got[i].data.fd, &c, 1) != 1) return 1;
    }
    printf("   epoll %5.1fus\n", (now() - t) / times);
}
