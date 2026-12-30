// 문을 열고 손님을 받고 헤어질 때까지, 함수를 하나 부를 때마다 커널에 무엇이 생기는지 봐요. 혼자서 서버와 손님을 다 해요
#include <arpa/inet.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/socket.h>
#include <unistd.h>

static void show(const char *what, long got) {
    printf("%-28s = %ld\n", what, got); fflush(stdout); usleep(200000);
    if (system("ss -tanH 'sport = :8080 or dport = :8080' | awk '{printf \"      %-10s 안 읽은 것 %s   %s -> %s\\n\", $1, $2, $4, $5}'")) return;
}
int main(void) {
    struct sockaddr_in at = {.sin_family = AF_INET, .sin_port = htons(8080), .sin_addr.s_addr = inet_addr("127.0.0.1")}; char b[100];
    int door = socket(AF_INET, SOCK_STREAM, 0), on = 1;    show("서버 socket()", door);
    setsockopt(door, SOL_SOCKET, SO_REUSEADDR, &on, sizeof on);          // 앞 실습이 남긴 TIME_WAIT가 있어도 열게 해요
    show("서버 bind(8080)", bind(door, (void *)&at, sizeof at));
    show("서버 listen()", listen(door, 10));
    int mina = socket(AF_INET, SOCK_STREAM, 0);
    show("손님 connect()", connect(mina, (void *)&at, sizeof at));      // 서버는 아직 accept를 안 불렀어요
    show("손님 write(\"hi\")", write(mina, "hi", 2));
    int guest = accept(door, 0, 0);                        show("서버 accept()", guest);
    show("서버 read()", read(guest, b, sizeof b));
    show("손님 close()", close(mina));
    show("서버 read()", read(guest, b, sizeof b));
    show("서버 close(손님)", close(guest));
}
