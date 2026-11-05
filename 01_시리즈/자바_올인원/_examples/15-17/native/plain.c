/* JNI 규칙이 전혀 없는 평범한 C 함수 — FFM은 이걸 그대로 불러요 */
int add(int a, int b) { return a + b; }
long sum(const int *p, int n) { long s = 0; for (int i = 0; i < n; i++) s += p[i]; return s; }
