package study;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

@SpringBootTest(classes=LabApp.class, webEnvironment=SpringBootTest.WebEnvironment.MOCK)
abstract class SecurityFixture {
    static final String A1 = "/api/tenants/A/rentals/R1";
    static final String A2 = "/api/tenants/A/rentals/R2";
    static final String B1 = "/api/tenants/B/rentals/R1";
    static final String READ = "rental.read";
    static final String WRITE = "rental.return";
    static final String REQUEST = "/return-requests";
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate db;
    @Autowired JwtEncoder signer;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.update("DELETE FROM rental");
        db.update("DELETE FROM membership");
        db.update("""
            INSERT INTO membership VALUES
            (?,'u1','A','RIDER',TRUE), (?,'u2','A','RIDER',TRUE),
            (?,'m1','A','MANAGER',TRUE), (?,'u3','B','RIDER',TRUE)
            """, ISSUER, ISSUER, ISSUER, ISSUER);
        db.update("""
            INSERT INTO rental(tenant,rental_id,owner_issuer,owner_id,bike) VALUES
            ('A','R1',?,'u1','B17'), ('A','R2',?,'u2','B28'), ('B','R1',?,'u3','B93')
            """, ISSUER, ISSUER, ISSUER);
    }

    String signed(String sub, String scope, String issuer, String audience, String type,
                  long expiresIn, long validIn, String client) {
        return signedBy(signer,sub,scope,issuer,audience,type,expiresIn,validIn,client);
    }

    String signedBy(JwtEncoder source, String sub, String scope, String issuer, String audience,
                    String type, long expiresIn, long validIn, String client) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(sub)
                .audience(List.of(audience)).id(UUID.randomUUID().toString())
                .issuedAt(now.minusSeconds(1800)).notBefore(now.plusSeconds(validIn))
                .expiresAt(now.plusSeconds(expiresIn))
                .claim("client_id", client).claim("scope", scope).build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).type(type).build();
        return source.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    String access(String sub, String scope) {
        return signed(sub, scope, ISSUER, API, "at+jwt", 600, -30, CLIENT);
    }

    String csrfValue(MockHttpSession session) throws Exception {
        return mvc.perform(get("/portal/csrf").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    MockHttpSession login() throws Exception {
        var initial = new MockHttpSession();
        String token = csrfValue(initial);
        String old = initial.getId();
        var result = mvc.perform(post("/login").session(initial)
                    .with(request -> {
                        request.setRequestedSessionId(old);
                        request.setRequestedSessionIdValid(true);
                        return request;
                    })
                    .param("username","u1").param("password",WebConfig.LAB_PASSWORD)
                    .param("_csrf",token))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/portal")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        assertFalse(old.equals(session.getId()), "session id must change");
        return session;
    }
}
