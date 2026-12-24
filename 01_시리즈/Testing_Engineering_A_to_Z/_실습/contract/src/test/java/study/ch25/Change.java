package study.ch25;

/** 승인 API를 바꾸는 여섯 가지. 응답과 명세를 함께 바꿔요. */
enum Change {
    // #region changes
    그대로(json -> json),
    필드를_더함(json -> json.replace("}", ",\"unlockBy\":\"12:10\"}")),
    버전을_지움(json -> json.replace(",\"heldVersion\":8", "")),
    버전을_글자로(json -> json.replace(":8", ":\"8\"")),
    번호가_null(json -> json.replace("\"R1\"", "null")),
    상태_이름을_바꿈(json -> json.replace("HELD", "LOCKED")),
    요청에_필수를_더함(json -> json);                 // phone이 없는 요청은 400으로 거절해요
    // #endregion

    interface Edit { String apply(String before); }
    static final String V1 = "{\"approvalId\":\"R1\",\"bikeId\":\"B17\",\"heldVersion\":8,\"state\":\"HELD\"}";
    final Edit json;
    Change(Edit json) { this.json = json; }

    /** 명세에도 같은 변경을 적어요. */
    String spec(String v1) {
        return switch (this) {
            case 그대로 -> v1;
            case 필드를_더함 -> v1 + "                  unlockBy: { type: string }\n";
            case 버전을_지움 -> v1.replace(" heldVersion,", "").replaceAll(".*heldVersion: .*\n", "");
            case 버전을_글자로 -> v1.replace("heldVersion: { type: integer }", "heldVersion: { type: string }");
            case 번호가_null -> v1.replace("approvalId: { type: string }", "approvalId: { type: string, nullable: true }");
            case 상태_이름을_바꿈 -> v1.replace("[HELD, WAITING]", "[LOCKED, WAITING]");
            case 요청에_필수를_더함 -> v1.replace("required: [bikeId]", "required: [bikeId, phone]");
        };
    }
    static Change now() { return valueOf(System.getProperty("api", "그대로")); }
}
