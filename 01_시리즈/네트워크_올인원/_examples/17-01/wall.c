// 커널의 메모리를 앱이 읽을 수 있을까요?  wall look: 직접 읽기   wall ask: 커널에게 대신 읽어 달라고 하기
#include <errno.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

int main(int argc, char **argv) {
    char *secret = (char *)0xffff800000000000UL;                       // 64비트 리눅스에서 커널 쪽 절반의 첫 주소
    if (argc > 1 && argv[1][0] == 'a') { long n = write(1, secret, 8); printf("write가 %ld, 까닭: %s\n", n, strerror(errno)); return 0; }
    printf("커널 주소를 읽어요\n"); fflush(stdout); printf("%d\n", *secret); return 0;
}
