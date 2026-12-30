// 머리글과 본문이 따로 있을 때: 두 번 write하기와 writev로 모아 보내기. 회선에 나간 패킷을 봐요
#include <arpa/inet.h>
#include <netinet/tcp.h>
#include <stdio.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/uio.h>
#include <unistd.h>

int main(void) {
    struct sockaddr_in at = {.sin_family = AF_INET, .sin_port = htons(8080), .sin_addr.s_addr = inet_addr("127.0.0.1")}; int on = 1;
    int door = socket(AF_INET, SOCK_STREAM, 0); setsockopt(door, SOL_SOCKET, SO_REUSEADDR, &on, sizeof on);
    if (bind(door, (void *)&at, sizeof at) || listen(door, 1)) { perror("8080을 못 열었어요"); return 1; }
    int s = socket(AF_INET, SOCK_STREAM, 0); connect(s, (void *)&at, sizeof at); setsockopt(s, IPPROTO_TCP, TCP_NODELAY, &on, sizeof on);
    char *head = "HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\n", *body = "hi\n"; struct iovec two[] = {{head, strlen(head)}, {body, 3}};
    puts("write 두 번"); fflush(stdout); if (write(s, head, strlen(head)) < 0 || write(s, body, 3) < 0) return 1; usleep(200000);
    puts("writev 한 번"); fflush(stdout); if (writev(s, two, 2) < 0) return 1; usleep(200000);
}
