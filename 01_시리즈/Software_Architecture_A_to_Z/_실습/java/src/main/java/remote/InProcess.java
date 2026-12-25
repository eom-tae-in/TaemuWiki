package remote;

import java.sql.Connection;
import java.time.Instant;

/** 보상을 다시 대여와 한 프로그램에 두면 HTTP 대신 이렇게 불러요. SQL과 산식은 따로 둘 때와 같아요. */
public final class InProcess {
    //#region call
    public static String post(Connection db, String tenant, String event,
            String rental, String rider, Instant at) throws Exception {
        return RewardServer.post(db,
                new RewardServer.Incoming(tenant, event, rental, rider, at));
    }
    //#endregion
}
