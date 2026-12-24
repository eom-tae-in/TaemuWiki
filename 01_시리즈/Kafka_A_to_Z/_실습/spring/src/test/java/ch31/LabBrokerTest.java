package ch31;

/** 켜 둔 실습 브로커에 붙어요. 이 브로커는 토픽을 저절로 만들지 않아요. */
class LabBrokerTest extends BrokerTest {
    @Override String bs() { return System.getenv("BS"); }
}
