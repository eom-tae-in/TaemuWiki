package study;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.JSONObjectUtils;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class CodeFlowTest extends SecurityFixture {
    @Autowired RSAKey key;

    static class Grant {
        String access;
        String id;
        String nonce;
    }

    String randomValue() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    MockHttpServletRequestBuilder authorize(MockHttpSession s, String state, String nonce) {
        return get(ISSUER + "/oauth2/authorize").secure(true).session(s)
                .queryParam("response_type","code").queryParam("client_id",CLIENT)
                .queryParam("redirect_uri",CALLBACK).queryParam("scope","openid rental.read")
                .queryParam("state",state).queryParam("nonce",nonce);
    }

    Grant issue(MockHttpSession s) throws Exception {
        var state = randomValue();
        var nonce = randomValue();
        var verifier = randomValue();
        var hash = MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        var response = mvc.perform(authorize(s,state,nonce)
                .queryParam("code_challenge_method","S256").queryParam("code_challenge",challenge))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse();
        var location = response.getRedirectedUrl();
        assertTrue(location != null && location.startsWith(CALLBACK + "?"));
        var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertTrue(state.equals(query.getFirst("state")), "state mismatch");
        assertTrue(query.getFirst("code") != null, "no code issued");
        var code = URLDecoder.decode(query.getFirst("code"), StandardCharsets.UTF_8);
        String body = mvc.perform(post(ISSUER + "/oauth2/token").secure(true)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type","authorization_code").param("code",code)
                .param("client_id",CLIENT).param("redirect_uri",CALLBACK)
                .param("code_verifier",verifier))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var map = JSONObjectUtils.parse(body);
        var grant = new Grant();
        grant.access = (String) map.get("access_token");
        grant.id = (String) map.get("id_token");
        grant.nonce = nonce;
        assertNotNull(grant.access);
        assertNotNull(grant.id);
        return grant;
    }

    @Test
    void issuerMetadataMatchesConfiguration() throws Exception {
        mvc.perform(get(ISSUER + "/.well-known/openid-configuration").secure(true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issuer").value(ISSUER))
                .andExpect(jsonPath("$.authorization_endpoint").value(ISSUER + "/oauth2/authorize"))
                .andExpect(jsonPath("$.token_endpoint").value(ISSUER + "/oauth2/token"));
    }

    @Test
    void pkceFlowAndOidcIdentity() throws Exception {
        var grant = issue(login());
        var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        Jwt identity = decoder.decode(grant.id);
        assertEquals(List.of(CLIENT), identity.getAudience());
        assertTrue(grant.nonce.equals(identity.getClaimAsString("nonce")));
        assertEquals("u1", identity.getSubject());
        assertNotNull(identity.getExpiresAt());
        assertNotNull(identity.getIssuedAt());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"));
        mvc.perform(post(A1+REQUEST).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isForbidden());
    }

    @Test
    void idTokenIsNotAcceptedAsApiCredential() throws Exception {
        var grant = issue(login());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.id))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endingSessionDoesNotEraseIssuedAccessToken() throws Exception {
        var s = login();
        var grant = issue(s);
        mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().is3xxRedirection());
        assertTrue(s.isInvalid());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isOk());
    }

    @Test
    void publicClientRequiresPkce() throws Exception {
        String state = randomValue();
        var result = mvc.perform(authorize(login(),state,randomValue()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse();
        String location = result.getRedirectedUrl();
        assertTrue(location != null && location.startsWith(CALLBACK + "?"));
        var q = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertFalse(q.containsKey("code"));
        assertTrue(state.equals(q.getFirst("state")));
        assertEquals("invalid_request",q.getFirst("error"));
    }
}
