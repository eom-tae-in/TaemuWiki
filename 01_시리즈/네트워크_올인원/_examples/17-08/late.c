// 보낸 다음, 상대가 읽기 전에 파일을 고치면? 복사했다면 옛 내용이, 가리키기만 했다면 새 내용이 가요
#include <arpa/inet.h>
#include <fcntl.h>
#include <stdio.h>
#include <sys/sendfile.h>
#include <sys/socket.h>
#include <unistd.h>

static int put(char *name, char *price) { int f = open(name, O_RDWR | O_CREAT | O_TRUNC, 0644); if (pwrite(f, price, 8, 0) < 0) perror(name); return f; }
int main(void) {
    int door = socket(AF_INET, SOCK_STREAM, 0); struct sockaddr_in at = {.sin_family = AF_INET, .sin_addr.s_addr = inet_addr("127.0.0.1")};
    socklen_t len = sizeof at; bind(door, (void *)&at, len); listen(door, 1); getsockname(door, (void *)&at, &len);     // 빈 포트를 하나 받아요
    int guest = socket(AF_INET, SOCK_STREAM, 0); connect(guest, (void *)&at, len); int shop = accept(door, 0, 0);
    char *how[] = {"read+write, 덮어쓰기", "sendfile,   덮어쓰기", "sendfile,   바꿔 끼우기"};
    for (int i = 0; i < 3; i++) {
        char b[64], got[64]; int file = put("price.txt", "1,000원");
        long n = i ? sendfile(shop, file, 0, 64) : write(shop, b, pread(file, b, 64, 0));       // 보냈어요. 손님은 아직 안 읽었어요
        if (i < 2) { if (pwrite(file, "9,000원", 8, 0) < 0) return 1; }                          // 같은 파일의 내용을 고쳐요
        else { close(put("price.new", "9,000원")); rename("price.new", "price.txt"); }           // 새 파일을 만들어 이름만 바꿔요
        n = read(guest, got, n); printf("%s: 손님이 받은 값 %.*s\n", how[i], (int)n, got); close(file);
    }
}
