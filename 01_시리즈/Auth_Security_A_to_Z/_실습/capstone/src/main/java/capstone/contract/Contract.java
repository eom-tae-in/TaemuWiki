package capstone.contract;

/** 프로세스끼리 함께 아는 이름은 이것뿐이에요. 서로의 표나 클래스는 몰라요. */
public final class Contract {
    private Contract() { }
    /** 대여 API의 이름. 액세스 토큰의 aud예요. 주소가 아니라 이름이에요. */
    public static final String API = "urn:ride:rental-api";
    /** 화면 서버의 이름. 끝났다는 알림의 aud예요. */
    public static final String WEB = "urn:ride:web";
    public static final String MOBILE_APP = "ride-mobile", WEB_APP = "ride-web";
    public static final String READ = "rental.read", RETURN = "rental.return",
            RENT = "rental.rent", WORK = "work.move", MANAGE = "region.manage",
            INSPECT = "rental.inspect";
    /** 로그인 하나를 가리키는 번호. 기기 하나를 끊을 때 이것을 써요. */
    public static final String SID = "sid";
    /** 알림 토큰의 종류. 액세스 토큰과 서로 바꿔 쓸 수 없어요. */
    public static final String EVENT_TYPE = "secevent+jwt";
    public static final String ENDED = "ended_sids";
}
