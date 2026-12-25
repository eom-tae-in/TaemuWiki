package ride.notice;

/** 이용자의 전화로 보내는 알림. 못 보내도 지급은 그대로예요. 금액은 적지 않고 화면을 보게 해요. */
public interface Phone { void tell(String tenant, String rider, String words); }
