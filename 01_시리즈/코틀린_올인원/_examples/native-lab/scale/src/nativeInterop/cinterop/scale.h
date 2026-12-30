// 저울 회사가 C로 준 파일이라고 생각한다. 함수의 몸도 이 파일에 있어서 따로 빌드할 것이 없다.

// region header
#define SCALE_MAX_GRAMS 5000

typedef struct { int grams; double celsius; } Reading;

/* 성공하면 0이고, 잰 값은 out에 적는다 */
static int scale_read(int slot, Reading *out);

static const char *scale_name(void);

static int scale_total(const int *grams, int count);

/* 잴 때마다 listener를 부른다. owner는 그대로 돌려준다 */
typedef void (*Listener)(int grams, void *owner);
static void scale_watch(int times, Listener listener, void *owner);
// endregion

static int scale_read(int slot, Reading *out) {
    if (slot < 0 || slot > 2) return -1;
    out->grams = 200 + slot * 50;
    out->celsius = 23.5;
    return 0;
}

static const char *scale_name(void) { return "저울 A-2"; }

static int scale_total(const int *grams, int count) {
    int total = 0;
    for (int i = 0; i < count; i++) total += grams[i];
    return total;
}

static void scale_watch(int times, Listener listener, void *owner) {
    for (int i = 0; i < times; i++) listener(18 + i, owner);
}
