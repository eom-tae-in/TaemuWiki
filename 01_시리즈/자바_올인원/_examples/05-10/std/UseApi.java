public class UseApi {
    void a() { Api.oldWay(); }       // 일반 deprecated: 기본은 "Note"만
    void b() { Api.doomed(); }       // forRemoval: 기본으로 경고

    @SuppressWarnings("removal")     // 알고 쓰는 거라면 이유와 함께 범위를 좁혀 끄기
    void c() { Api.doomed(); }
}
