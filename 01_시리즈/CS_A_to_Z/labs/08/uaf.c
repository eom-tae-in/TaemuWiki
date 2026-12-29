#include <stdio.h>
#include <stdlib.h>
struct bike { int version; };
int main(void) {
    struct bike *b = malloc(sizeof *b);
    b->version = 7;
    free(b);                          /* 돌려줬는데 */
    printf("%d\n", b->version);       /* 다시 읽어요 */
}
