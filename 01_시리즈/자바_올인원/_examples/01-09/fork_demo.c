/* 01-09 실습 3 (선택, C) — 같은 주소, 다른 값: 프로세스마다 가상 주소 공간이 따로예요
 * 컴파일·실행:  cc fork_demo.c -o fork_demo && ./fork_demo
 */
#include <stdio.h>
#include <unistd.h>
#include <sys/wait.h>

int counter = 100;   /* 전역 변수 */

int main(void) {
    pid_t pid = fork();          /* 프로세스를 통째로 복제 */
    if (pid == 0) {              /* 자식 프로세스 */
        counter = 999;
        printf("자식 (PID %d): &counter = %p, counter = %d\n", getpid(), (void *) &counter, counter);
        return 0;
    }
    wait(NULL);                  /* 자식이 끝날 때까지 기다렸다가 */
    printf("부모 (PID %d): &counter = %p, counter = %d\n", getpid(), (void *) &counter, counter);
    return 0;
}
