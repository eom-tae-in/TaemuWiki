// 셋에게 "읽어서 여기에 넣어 줘"를 맡겨 두고, 끝난 것부터 받아요. 받을 때는 이미 읽기가 끝나 있어요
#include <liburing.h>
#include <stdio.h>
#include <string.h>
#include <sys/socket.h>
#include <unistd.h>

int main(void) {
    const char *who[] = {"mina", "jun", "boss"}; int late[] = {300, 100, 200}, two[3][2]; static char b[3][20];
    struct io_uring ring; int bad = io_uring_queue_init(8, &ring, 0);
    if (bad) { printf("io_uring을 못 열어요: %s\n", strerror(-bad)); return 1; }
    for (int i = 0; i < 3; i++) {
        if (socketpair(AF_UNIX, SOCK_STREAM, 0, two[i])) return 1;
        struct io_uring_sqe *s = io_uring_get_sqe(&ring); io_uring_prep_recv(s, two[i][0], b[i], 20, 0); io_uring_sqe_set_data64(s, i);
        if (fork() == 0) { usleep(late[i] * 1000); _exit(dprintf(two[i][1], "%dms 뒤", late[i]) < 0); }
    }
    printf("맡긴 순서: mina, jun, boss (커널은 한 번 불렀고 %d개를 맡았어요)\n", io_uring_submit(&ring));
    for (int k = 0; k < 3; k++) {
        struct io_uring_cqe *c; io_uring_wait_cqe(&ring, &c); int i = io_uring_cqe_get_data64(c);
        printf("끝난 것: %-4s %d바이트, 내용은 이미 \"%s\"\n", who[i], c->res, b[i]); io_uring_cqe_seen(&ring, c);
    }
}
