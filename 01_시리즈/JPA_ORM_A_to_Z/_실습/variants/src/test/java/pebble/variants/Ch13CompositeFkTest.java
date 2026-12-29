package pebble.variants;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 13장. 복합 외래키에서 지역 열은 누가 쓸까? */
class Ch13CompositeFkTest {

    @Embeddable record PlacePk(@Column(name = "tenant_id", length = 8) String tenantId, @Column(name = "place_id", length = 8) String placeId) {}
    @Embeddable record TripPk(@Column(name = "tenant_id", length = 8) String tenantId, @Column(name = "trip_id", length = 8) String tripId) {}

    @Entity(name = "Place") static class Place {
        @EmbeddedId PlacePk id;
        String name;
        Place() {}
        Place(String tenant, String place, String name) { this.id = new PlacePk(tenant, place); this.name = name; }
        String getName() { return name; }
    }

    // #region both-write
    @Entity(name = "TripA") static class BothWrite {
        @EmbeddedId TripPk id;   // tenant_id, trip_id를 써요
        @ManyToOne(fetch = FetchType.LAZY)
        // 여기도 tenant_id를 써요
        @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
                @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
        Place from;
    }
    // #endregion

    // #region mixed
    @Entity(name = "TripB") static class Mixed {
        @EmbeddedId TripPk id;
        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumns({@JoinColumn(name = "tenant_id",
                referencedColumnName = "tenant_id", insertable = false,
                updatable = false),
                // 이 열만 써 달라고 했어요
                @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
        Place from;
    }
    // #endregion

    // #region solution
    @Entity(name = "TripC") static class FieldWrites {
        @EmbeddedId TripPk id;   // tenant_id를 쓰는 곳은 여기뿐이에요
        // place_id를 쓰는 곳도 여기뿐이에요
        @Column(name = "place_id", length = 8) String placeId;
        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumns({@JoinColumn(name = "tenant_id",
                referencedColumnName = "tenant_id", insertable = false,
                updatable = false),
                @JoinColumn(name = "place_id", referencedColumnName = "place_id",
                        insertable = false, updatable = false)})
        Place from;                                                        // 읽기만 해요
    }
    // #endregion

    @Test @DisplayName("같은 열을 두 곳에서 쓰겠다고 하면 시작하지 못한다")
    void duplicatedColumn() {
        Observation log = Observation.start("13-mapping-errors");
        assertThatThrownBy(() -> Variant.of(Place.class, BothWrite.class).close())
                .satisfies(e -> log.line("두 곳에서 쓰면:       %s", clean(e)));
        assertThatThrownBy(() -> Variant.of(Place.class, Mixed.class).close())
                .satisfies(e -> log.line("한 열만 읽기 전용으로: %s", clean(e)));
        try (Variant v = Variant.of(Place.class, FieldWrites.class)) {
            v.run(em -> {
                Place p = new Place("A", "S1", "가람역"); em.persist(p);
                FieldWrites t = new FieldWrites(); t.id = new TripPk("A", "T1"); t.placeId = "S1"; em.persist(t);
            });
            log.line("필드가 쓰고 연관은 읽기: 출발지 = %s", v.<String>call(em -> em.find(FieldWrites.class, new TripPk("A", "T1")).from.getName()));
        }
        log.save();
    }

    private static String clean(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getClass().getSimpleName() + ": " + t.getMessage().replaceAll("pebble[.\\w]*[$]", "");
    }

    // --- 파생 식별자 ------------------------------------------------------------------

    // #region maps-id
    // 부모의 키 + 순번
    @Embeddable record PhotoPk(TripPk tripId, @Column(name = "seq") int seq) {}

    @Entity(name = "Trip") static class Trip {
        @EmbeddedId TripPk id;
        Trip() {}
        Trip(String tenant, String trip) { this.id = new TripPk(tenant, trip); }
    }

    @Entity(name = "TripPhoto") static class TripPhoto {
        @EmbeddedId PhotoPk id;
        @MapsId("tripId")   // 연관이 키의 tripId 부분을 채워요
        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
                @JoinColumn(name = "trip_id", referencedColumnName = "trip_id")})
        Trip trip;
        TripPhoto() {}
        TripPhoto(Trip trip, int seq) {
            this.trip = trip;
            this.id = new PhotoPk(trip.id, seq);
        }
    }
    // #endregion

    @Test @DisplayName("부모의 키가 자식 키의 일부일 때는 MapsId")
    void mapsId() {
        Observation log = Observation.start("13-maps-id");
        SqlTrace.clear();
        try (Variant v = Variant.of(Trip.class, TripPhoto.class)) {
            SqlTrace.events().stream().filter(e -> e.kind.equals("create") && e.sql.contains("TripPhoto")).forEach(e -> log.line("%s", e.sql));
            SqlTrace.clear();
            v.run(em -> { Trip t = new Trip("A", "T1"); em.persist(t); em.persist(new TripPhoto(t, 1)); em.persist(new TripPhoto(t, 2)); });
            log.sql();
        }
        log.save();
    }
}
