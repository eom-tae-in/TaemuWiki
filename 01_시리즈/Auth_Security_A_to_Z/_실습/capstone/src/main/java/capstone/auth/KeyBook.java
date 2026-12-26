package capstone.auth;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Component;

/** 서명 키의 묶음. 맨 앞의 키로 서명하고, 묶음 전체를 공개해요. */
@Component
class KeyBook {
    private final Path file;
    private volatile JWKSet keys;

    KeyBook(@Value("${ride.key-file}") Path file) throws Exception {
        this.file = file;
        keys = Files.exists(file) ? JWKSet.load(file.toFile()) : new JWKSet(fresh());
        save();
    }
    private static RSAKey fresh() throws Exception {
        return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString())
                .keyUse(KeyUse.SIGNATURE).generate();
    }
    private void save() throws Exception {
        if (!Files.exists(file)) Files.createFile(file, PosixFilePermissions
                .asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        Files.writeString(file, keys.toString(false));
    }
    String current() { return keys.getKeys().getFirst().getKeyID(); }

    // #region rotate
    /** 평소의 교체. 새 키로 서명하고 옛 키도 한동안 공개해요. */
    synchronized void rotate() throws Exception {
        var all = new ArrayList<JWK>(List.of(fresh()));
        all.addAll(keys.getKeys());
        keys = new JWKSet(all);
        save();
    }
    /** 새어 나간 날의 교체. 옛 키를 하나도 남기지 않아요. */
    synchronized void replaceNow() throws Exception {
        keys = new JWKSet(fresh());
        save();
    }
    // #endregion

    @Configuration
    static class Source {
        /** 서명할 때는 맨 앞의 키만, 공개할 때는 모두를 줘요. */
        @Bean JWKSource<SecurityContext> jwks(KeyBook book) {
            return (selector, context) -> {
                var found = selector.select(book.keys);
                boolean signing = selector.getMatcher().getAlgorithms() != null;
                return signing && found.size() > 1 ? List.of(found.getFirst()) : found;
            };
        }
    }
}
