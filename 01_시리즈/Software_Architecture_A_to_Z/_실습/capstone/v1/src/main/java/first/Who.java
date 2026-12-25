package first;

import first.Refused.Retry;

/** 실습용 가짜 로그인. "Bearer lab-A-U1"은 A 지역의 U1이에요. 서명이 없으니 진짜로 쓰면 안 돼요. */
record Who(String tenant, String rider) {
    static Who of(String header, String tenant) {
        var p = header == null ? new String[0] : header.replace("Bearer ", "").split("-");
        if (p.length != 3 || !p[0].equals("lab")) throw new Refused(401, "LOGIN_NEEDED", Retry.DO_NOT_RETRY, "로그인이 필요해요");
        if (!p[1].equals(tenant)) throw new Refused(403, "OTHER_REGION", Retry.DO_NOT_RETRY, "다른 지역의 일이에요");
        return new Who(p[1], p[2]);
    }
    static Who ops(String header, String tenant) {
        var who = of(header, tenant);
        if (!who.rider.equals("ops")) throw new Refused(403, "OPERATORS_ONLY", Retry.DO_NOT_RETRY, "운영자만 할 수 있어요");
        return who;
    }
}
