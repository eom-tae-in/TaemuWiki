// 상대가 안 읽으면 얼마나 보낼 수 있을까요? 보내는 쪽이 막힐 때까지 넣고, 어디에 쌓였는지 봐요
#include <arpa/inet.h>
#include <errno.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <linux/sockios.h>
#include <sys/socket.h>
#include <unistd.h>

static int size(int fd, int what) { int v; socklen_t n = sizeof v; getsockopt(fd, SOL_SOCKET, what, &v, &n); return v; }
static void where(const char *when, int from, int to) {
    int out, in; usleep(300000); ioctl(from, SIOCOUTQ, &out); ioctl(to, SIOCINQ, &in);
    printf("%-26s 보낼 버퍼에 %9d   받은 버퍼에 %9d   버퍼 크기 %d / %d\n", when, out, in, size(from, SO_SNDBUF), size(to, SO_RCVBUF));
}
int main(void) {
    struct sockaddr_in at = {.sin_family = AF_INET, .sin_port = htons(8080), .sin_addr.s_addr = inet_addr("127.0.0.1")}; int on = 1;
    int door = socket(AF_INET, SOCK_STREAM, 0); setsockopt(door, SOL_SOCKET, SO_REUSEADDR, &on, sizeof on);
    if (bind(door, (void *)&at, sizeof at) || listen(door, 10)) { perror("8080을 못 열었어요"); return 1; }
    int from = socket(AF_INET, SOCK_STREAM, 0); connect(from, (void *)&at, sizeof at); int to = accept(door, 0, 0);
    static char b[65536]; long total = 0, n, calls = 0;
    where("연결한 뒤", from, to);
    fcntl(from, F_SETFL, O_NONBLOCK);                       // 막히면 자지 말고 알려 달라고 해요
    for (int quiet = 0; quiet < 5; ) { n = write(from, b, sizeof b); if (n > 0) { total += n; calls++; quiet = 0; } else { quiet++; usleep(100000); } }
    printf("write %ld번이 성공해서 %ld바이트를 보냈어요. 그다음은 %s\n", calls, total, strerror(errno));
    where("상대가 하나도 안 읽음", from, to);
    long got = 0; while (got < total / 2 && (n = read(to, b, sizeof b)) > 0) got += n;   // 절반만 읽어요
    printf("상대가 %ld바이트를 읽었어요\n", got); where("조금 읽은 뒤", from, to);
    n = write(from, b, sizeof b); printf("다시 write = %ld %s\n", n, n < 0 ? strerror(errno) : "");
}
