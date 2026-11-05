module app {
    requires greet.api;
    uses api.Greeter;                          // 이 서비스를 찾겠다고 선언
}
