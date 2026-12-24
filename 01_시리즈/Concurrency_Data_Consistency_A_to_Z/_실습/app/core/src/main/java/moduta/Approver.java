package moduta;

/** 승인 한 번의 시도. 부를 때마다 새 트랜잭션 하나로 실행돼요. 구현을 바꿔 꽂아도 계약은 같아요. */
public interface Approver {
    /** @param seen 이 명령을 처리하기 시작할 때 읽은 자전거 번호 */
    Approved attempt(Approve command, int seen);
}
