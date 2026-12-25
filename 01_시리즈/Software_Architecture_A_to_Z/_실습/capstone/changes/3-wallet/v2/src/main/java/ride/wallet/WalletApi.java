package ride.wallet;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.jdbc.datasource.init.*;
import org.springframework.web.bind.annotation.*;
import ride.login.*;

/** 통합 지갑의 문. 지역의 주소(/tenants/…)와 섞지 않아요. */
@RestController
class WalletApi implements ride.lab.LabReset {
    record Use(String region, int points) { }
    private final JointWallet wallet;
    WalletApi(JointWallet wallet) { this.wallet = wallet; }

    @PostMapping("/accounts/me/links") Object link(@RequestHeader(value = "Authorization", required = false) String auth, @RequestHeader(value = "Region-Authorization", required = false) String region) {
        var me = Account.of(auth); wallet.link(me, Account.regionLogin(region));
        return wallet.statement(me);
    }
    @GetMapping("/accounts/me/rewards") Object rewards(@RequestHeader(value = "Authorization", required = false) String auth) { return wallet.statement(Account.of(auth)); }

    @PostMapping("/accounts/me/uses") Object use(@RequestHeader(value = "Authorization", required = false) String auth, @RequestHeader("Idempotency-Key") String key, @RequestBody Use u) { return Map.of("parts", wallet.use(Account.of(auth), key, u.region(), u.points())); }

    @GetMapping("/ops/tenants/{t}/settlement") Object settlement(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth) { Who.operator(auth, t); return wallet.settlement(t); }

    @ExceptionHandler ResponseEntity<Object> no(JointWallet.No e) { return ResponseEntity.status(409).body(new TreeMap<>(Map.of("code", e.code, "detail", e.getMessage()))); }
    @Override public void reset() { wallet.clear(); }

    @Configuration(proxyBeanMethods = false)
    static class Db {
        @Bean javax.sql.DataSource walletDb(@Value("${db.wallet}") String url) {
            var ds = DataSourceBuilder.create().url(url).build();
            DatabasePopulatorUtils.execute(new ResourceDatabasePopulator(new ClassPathResource("wallet.sql")), ds);
            return ds;
        }
    }
}
