package study;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class TokenTest extends SecurityFixture {
    void reject(String header) throws Exception {
        var req = get(A1);
        if (header != null) req.header("Authorization","Bearer " + header);
        var response = mvc.perform(req).andExpect(status().isUnauthorized())
                .andReturn().getResponse();
        assertTrue(response.getHeader("WWW-Authenticate").startsWith("Bearer"));
    }

    @Test
    void noCredential() throws Exception {
        reject(null);
    }

    @Test
    void independentTestKeyIsNotTrusted() throws Exception {
        var other = new Signing();
        var otherSigner = other.encoder(other.jwks(other.labSigningKey()));
        reject(signedBy(otherSigner,"u1",READ,ISSUER,API,"at+jwt",600,-30,CLIENT));
    }

    @Test
    void unexpectedIssuer() throws Exception {
        reject(signed("u1", READ, "https://second.example.test", API,
                      "at+jwt", 600, -30, CLIENT));
    }

    @Test
    void differentAudience() throws Exception {
        reject(signed("u1", READ, ISSUER, "https://stats.example.test",
                      "at+jwt", 600, -30, CLIENT));
    }

    @Test
    void differentTokenType() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "JWT", 600, -30, CLIENT));
    }

    @Test
    void expired() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", -600, -900, CLIENT));
    }

    @Test
    void notYetValid() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", 1800, 600, CLIENT));
    }

    @Test
    void differentClient() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", 600, -30, "stats-client"));
    }

    @Test
    void validButMissingReadScope() throws Exception {
        mvc.perform(get(A1).header("Authorization", "Bearer " + access("u1", WRITE)))
                .andExpect(status().isForbidden());
    }
}
