// 10바이트가 왔는데 앱이 4바이트씩만 읽으면, 커널은 몇 번이나 알려 줄까요?
#include <stdio.h>
#include <sys/epoll.h>
#include <sys/socket.h>
#include <unistd.h>

static void run(const char *name, int how) {
    int two[2], ep = epoll_create1(0), n; char b[4]; struct epoll_event e = {.events = EPOLLIN | how}, got;
    if (socketpair(AF_UNIX, SOCK_STREAM, 0, two)) return;
    epoll_ctl(ep, EPOLL_CTL_ADD, two[0], &e); if (write(two[1], "0123456789", 10) != 10) return;
    printf("%s: ", name);
    while (epoll_wait(ep, &got, 1, 300) == 1) { n = read(two[0], b, 4); printf("알림, %d바이트 읽음.  ", n); }
    n = recv(two[0], b, 4, MSG_DONTWAIT); printf("알림 없음. 남은 것 %s\n", n > 0 ? "있음" : "없음");
}
int main(void) { run("기본(LT)  ", 0); run("변할 때(ET)", EPOLLET); }
