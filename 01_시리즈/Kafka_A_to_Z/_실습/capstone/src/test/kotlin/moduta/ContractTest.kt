package moduta

import java.time.Instant
import kotlin.test.*
import moduta.contract.*

class ContractTest {
    private val e = RideReturned("E1", "A", "R1", "U1", "B17", 9, Instant.parse("2026-12-01T09:00:00Z"))
    // #region sample
    /** 다른 팀과 약속한 글자. 이 줄을 고쳐야 통과한다면 받는 쪽에 먼저 알려요. */
    private val sample =
        """{"eventId":"E1","eventType":"RideReturned","schemaVersion":1,""" +
        """"tenantId":"A","rideId":"R1","userId":"U1","bikeId":"B17",""" +
        """"bikeVersion":9,"returnedAt":"2026-12-01T09:00:00Z"}"""
    // #endregion
    @Test fun `약속한 글자로 쓴다`() = assertEquals(sample, Contract.write(e))
    @Test fun `쓴 것을 그대로 되읽는다`() = assertEquals(e, Contract.returned(Contract.write(e)))
    @Test fun `모르는 필드가 늘어도 읽는다`() = assertEquals(e, Contract.returned(sample.dropLast(1) + ""","weather":"맑음"}"""))
    @Test fun `모르는 판과 빠진 필드, 빈 값은 읽지 않는다`() {
        for (bad in listOf(sample.replace(":1,", ":2,"), sample.replace("\"rideId\":\"R1\",", ""), "not json", null)) assertFailsWith<BrokenContract> { Contract.returned(bad) }
    }
    @Test fun `자전거 상태도 되읽는다`() { val b = BikeChanged("A", "B17", 9, "AVAILABLE", null); assertEquals(b, Contract.changed(Contract.write(b))) }
}
