package ride.login;

/** 실습용 가짜 로그인. "Bearer lab-A-U1"은 A 지역의 U1이에요. 서명이 없으니 진짜로 쓰면 안 돼요. */
public record Who(String tenant, String name) {
    public static class NotAllowed extends RuntimeException {
        public final int status; public final String code;
        NotAllowed(int status, String code, String words) { super(words); this.status = status; this.code = code; }
    }
    //#region who
    /** 토큰의 지역과 주소의 지역이 같아야 해요. 주소만 믿지 않아요. */
    public static Who rider(String header, String tenant) {
        var p = header == null ? new String[0]
                : header.replace("Bearer ", "").split("-");
        if (p.length != 3 || !p[0].equals("lab"))
            throw new NotAllowed(401, "LOGIN_NEEDED", "로그인이 필요해요");
        if (!p[1].equals(tenant))
            throw new NotAllowed(403, "OTHER_REGION", "다른 지역의 일이에요");
        return new Who(p[1], p[2]);
    }
    public static Who operator(String header, String tenant) {
        var who = rider(header, tenant);
        if (!who.name.equals("ops"))
            throw new NotAllowed(403, "OPERATORS_ONLY", "운영자만 할 수 있어요");
        return who;
    }
    //#endregion
}
