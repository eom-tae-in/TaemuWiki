package pebble.auth;

/** 인증을 마친 사람이에요. 지역은 요청 주소가 아니라 여기서 와요. */
public record Rider(String riderId, String tenantId) {

    /** 이 사람이 그 지역을 쓸 수 있는지 확인해요. 결과를 찾기 전에, 재전송이어도 매번 불러요. */
    public void requireTenant(String tenantId) {
        if (!this.tenantId.equals(tenantId)) throw new ForbiddenTenantException();
    }
}
