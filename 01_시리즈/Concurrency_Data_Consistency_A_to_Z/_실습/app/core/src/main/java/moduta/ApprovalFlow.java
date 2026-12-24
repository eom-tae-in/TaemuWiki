package moduta;

/** 승인 명령을 받아 끝까지 책임지는 흐름. 두 가지가 있고 {@code moduta.flow}로 골라요. */
public interface ApprovalFlow {
    Approved approve(Approve command);
    /** 이 키로 보낸 명령이 어떻게 됐나요? 자전거를 새로 빌리지 않아요. */
    CommandStatus find(String tenantId, String riderId, String key);
}
