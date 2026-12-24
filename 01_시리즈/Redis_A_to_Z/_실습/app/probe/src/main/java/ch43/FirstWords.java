package ch43;

import io.lettuce.core.*;
import lab.*;

import java.security.SecureRandom;
import java.util.*;

import static lab.Lab.*;

/** GET 하나만 허락한 사용자로 Lettuce가 연결돼요? 연결할 때 무슨 명령을 몰래 보내나요? */
public class FirstWords {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            lab.cmd().set("lab05:{A:B17}:status", "AVAILABLE");
            byte[] b = new byte[16]; new SecureRandom().nextBytes(b); String key = HexFormat.of().formatHex(b);      // 실행할 때 만든 비밀값
            lab.cli("ACL", "SETUSER", "region-a", "on", ">" + key, "~lab05:{A:*", "resetchannels", "-@all", "+get");
            for (var version : List.of(io.lettuce.core.protocol.ProtocolVersion.RESP2, io.lettuce.core.protocol.ProtocolVersion.RESP3)) {
                lab.cli("ACL", "LOG", "RESET");
                // #region connect
                var uri = RedisURI.builder().withHost("127.0.0.1").withPort(lab.port)
                        .withAuthentication("region-a", key).build();
                var client = RedisClient.create(uri);
                client.setOptions(ClientOptions.builder().protocolVersion(version).build());
                // #endregion
                say("%s", version);
                say("   연결하고 GET: %s", told(() -> client.connect().sync().get("lab05:{A:B17}:status")));
                var refused = new LinkedHashSet<String>();
                var log = lab.cli("ACL", "LOG").split("\n");
                for (int i = 0; i + 5 < log.length; i++) if (log[i].equals("object")) refused.add(log[i + 1]);
                say("   그사이 거절된 명령: %s", refused.isEmpty() ? "없음" : refused);
                client.shutdown(0, 0, java.util.concurrent.TimeUnit.SECONDS);
            }
        }
    }
}
