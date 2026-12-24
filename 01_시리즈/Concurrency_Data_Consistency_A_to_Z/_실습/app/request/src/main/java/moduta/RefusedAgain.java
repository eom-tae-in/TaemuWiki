package moduta;

import static moduta.Each.*;

/** 거절된 요청을 같은 키로 다시 보냈어요. 그사이 자전거는 반납됐어요. */
class RefusedAgain {
    public static void main(String[] args) throws Exception {
        Each.flow(s -> {
            s.post("A", "U1", "k1", "B17");
            say("U2의 k2 첫 요청: %s", s.post("A", "U2", "k2", "B17"));
            s.app.getBean(Returns.class).release("A", "U1", "B17", 8);
            say("U1이 반납한 뒤 k2를 다시: %s, 자전거 %s", s.post("A", "U2", "k2", "B17"), s.bike("A", "B17"));
        });
    }
}
