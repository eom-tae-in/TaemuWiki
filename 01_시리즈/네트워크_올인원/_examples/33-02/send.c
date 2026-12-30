// send.c    send 주소 포트 초    작은 UDP를 되도록 빨리 보내고 1초에 몇 개였는지 말해요. 상자 안에서만 써요
#define _GNU_SOURCE
#include <arpa/inet.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <time.h>
int main(int n, char **v) {
    int s = socket(AF_INET, SOCK_DGRAM, 0); struct sockaddr_in a = {AF_INET, htons(atoi(v[2]))}; inet_pton(AF_INET, v[1], &a.sin_addr); connect(s, (void *)&a, sizeof a);
    char b[18] = "hello"; struct iovec i = {b, sizeof b}; struct mmsghdr m[64]; memset(m, 0, sizeof m); for (int k = 0; k < 64; k++) m[k].msg_hdr.msg_iov = &i, m[k].msg_hdr.msg_iovlen = 1;
    long sent = 0; time_t end = time(0) + atoi(v[3]); while (time(0) < end) { int r = sendmmsg(s, m, 64, 0); if (r > 0) sent += r; }
    printf("보냄 1초에 %ld만 개\n", sent / atoi(v[3]) / 10000);
}
