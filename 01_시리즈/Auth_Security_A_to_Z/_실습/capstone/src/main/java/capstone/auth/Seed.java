package capstone.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** 지어낸 사람들. 비밀번호는 켤 때마다 새로 만들어 환경으로 받아요. */
@Component
class Seed implements CommandLineRunner {
    private final JdbcTemplate db; private final PasswordEncoder encoder; private final String password;
    Seed(JdbcTemplate db, PasswordEncoder e, @Value("${ride.lab-password}") String p) { this.db = db; encoder = e; password = p; }
    @Override public void run(String... args) {
        if (db.queryForObject("SELECT COUNT(*) FROM member", Integer.class) > 0) return;
        String secret = encoder.encode(password);
        for (String[] m : new String[][]{{"u1", "RIDER"}, {"u2", "RIDER"}, {"u3", "RIDER"}, {"t1", "TECH"}, {"m1", "MANAGER"}, {"m3", "MANAGER"}, {"op1", "OPERATOR"}, {"op2", "OPERATOR"}})
            db.update("INSERT INTO member (id, email, secret, role) VALUES (?, ?, ?, ?)", m[0], m[0] + "@mail.example.test", secret, m[1]);
    }
}
