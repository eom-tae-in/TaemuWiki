package study;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.ISSUER;

class RentalTest extends SecurityFixture {
    @Autowired Rentals service;

    String bearer(String sub, String scope) {
        return "Bearer " + access(sub,scope);
    }

    int changed() {
        return db.queryForObject("SELECT count(*) FROM rental WHERE requested=TRUE", Integer.class);
    }

    @Test
    void ownerReadsOnlyPublicFields() throws Exception {
        mvc.perform(get(A1).header("Authorization",bearer("u1", READ)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"))
                .andExpect(jsonPath("$.tenant").value("A"))
                .andExpect(jsonPath("$.rentalId").value("R1"))
                .andExpect(jsonPath("$.owner_id").doesNotExist())
                .andExpect(jsonPath("$.ownerId").doesNotExist());
    }

    @Test
    void outsideViewHasSameStatusAsAbsent() throws Exception {
        for (String path : new String[]{A2,B1,"/api/tenants/A/rentals/R9"}) {
            mvc.perform(get(path).header("Authorization",bearer("u1",READ)))
                    .andExpect(status().isNotFound()).andExpect(content().string(""));
        }
    }

    @Test
    void sameLocalIdResolvesInsideTenant() throws Exception {
        mvc.perform(get(B1).header("Authorization",bearer("u3", READ)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B93"));
    }

    @Test
    void localManagerCanReadButCannotReturn() throws Exception {
        var h = bearer("m1", READ + " " + WRITE);
        mvc.perform(get(A2).header("Authorization",h)).andExpect(status().isOk());
        mvc.perform(get(B1).header("Authorization",h)).andExpect(status().isNotFound());
        mvc.perform(post(A1 + REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
        assertEquals(0,changed());
    }

    @Test
    void sameTokenAfterMembershipEnds() throws Exception {
        String h = bearer("u1",READ + " " + WRITE);
        mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isOk());
        assertEquals(1, db.update("""
                UPDATE membership SET active=FALSE WHERE issuer=? AND subject_id='u1' AND tenant='A'
                """, ISSUER));
        mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isNotFound());
        mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
        assertEquals(0,changed());
    }

    @Test
    void readScopeAloneCannotRequestReturn() throws Exception {
        mvc.perform(post(A1+REQUEST).header("Authorization",bearer("u1",READ)))
                .andExpect(status().isForbidden());
        assertEquals(0,changed());
    }

    @Test
    void onlyOwnerCanRequestAndOnlyOneRowChanges() throws Exception {
        String h = bearer("u1",WRITE);
        for (String path : new String[]{A2,B1}) {
            mvc.perform(post(path+REQUEST).header("Authorization",h))
                    .andExpect(status().isNotFound());
        }
        assertEquals(0,changed());
        mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNoContent());
        assertEquals(1, changed());
        assertEquals(Boolean.TRUE,db.queryForObject("""
                SELECT requested FROM rental WHERE tenant='A' AND rental_id='R1'
                """, Boolean.class));
    }

    @Test
    @WithMockUser(authorities="SCOPE_rental.read")
    void directMethodWithoutWriteScopeIsDenied() {
        assertThrows(AccessDeniedException.class, () -> service.requestReturn("A","R1"));
        assertEquals(0,changed());
    }

    @Test
    @WithMockUser(authorities="SCOPE_rental.read")
    void mockPrincipalIsNotAValidatedJwt() {
        assertThrows(AccessDeniedException.class, () -> service.read("A","R1"));
    }
}
