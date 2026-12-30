// 자주 보는 소켓 오류 다섯 가지를 일부러 내요. 어느 함수가 어떤 오류를 주는지 봐요
#include <arpa/inet.h>
#include <errno.h>
#include <signal.h>
#include <stdio.h>
#include <string.h>
#include <sys/resource.h>
#include <sys/socket.h>
#include <unistd.h>

static void say(const char *what, long got) { int e = errno; printf("%-34s = %2ld  %s\n", what, got, got < 0 ? strerror(e) : ""); }
static int tcp(void) { return socket(AF_INET, SOCK_STREAM, 0); }
int main(void) {
    struct sockaddr_in at = {.sin_family = AF_INET, .sin_port = htons(8080), .sin_addr.s_addr = inet_addr("127.0.0.1")}; char b[10];
    signal(SIGPIPE, SIG_IGN);                                       // 안 하면 끊긴 곳에 쓸 때 프로그램이 죽어요
    say("듣는 곳이 없는데 connect", connect(tcp(), (void *)&at, sizeof at));
    int door = tcp(), on = 1; setsockopt(door, SOL_SOCKET, SO_REUSEADDR, &on, sizeof on);   // 앞 실습이 남긴 TIME_WAIT가 있어도 열게 해요
    if (bind(door, (void *)&at, sizeof at) || listen(door, 10)) { perror("8080을 못 열었어요"); return 1; }
    say("이미 쓰는 포트에 bind", bind(tcp(), (void *)&at, sizeof at));
    int mina = tcp(); connect(mina, (void *)&at, sizeof at); int guest = accept(door, 0, 0); close(guest); usleep(100000);
    say("닫은 상대에게 첫 번째 write", write(mina, "hi", 2)); usleep(100000);
    say("닫은 상대에게 두 번째 write", write(mina, "hi", 2));
    mina = tcp(); connect(mina, (void *)&at, sizeof at); guest = accept(door, 0, 0); if (write(mina, "hi", 2) != 2) return 1; usleep(100000);
    close(guest); usleep(100000);                                   // 받은 "hi"를 안 읽고 닫아요. FIN이 아니라 RST가 가요
    say("안 읽고 닫은 상대에게 read", read(mina, b, sizeof b));
    struct rlimit few = {4, 4}; setrlimit(RLIMIT_NOFILE, &few);      // 번호를 네 개(0~3)까지만 허락해요
    say("번호가 모자란데 socket", tcp());
}
