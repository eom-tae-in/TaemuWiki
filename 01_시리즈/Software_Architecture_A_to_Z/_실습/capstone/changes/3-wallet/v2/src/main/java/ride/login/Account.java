package ride.login;

import ride.login.Who.NotAllowed;

/** 통합 계정의 로그인. "Bearer acct-P1". 지역의 로그인과 다른 것이에요. 실습용 가짜라 서명이 없어요. */
public record Account(String id) {
    public static Account of(String header) {
        if (header == null || !header.matches("Bearer acct-[A-Za-z0-9]{1,16}")) throw new NotAllowed(401, "ACCOUNT_LOGIN_NEEDED", "통합 계정으로 로그인해 주세요");
        return new Account(header.substring("Bearer acct-".length()));
    }
    /** 지역의 이용자로도 로그인했나. 묶을 때 이 증거가 꼭 필요해요. */
    public static Who regionLogin(String header) {
        var p = header == null ? new String[0] : header.split("-");
        if (p.length != 3) throw new NotAllowed(401, "REGION_LOGIN_NEEDED", "묶을 지역에도 로그인해 주세요");
        return Who.rider(header, p[1]);
    }
}
