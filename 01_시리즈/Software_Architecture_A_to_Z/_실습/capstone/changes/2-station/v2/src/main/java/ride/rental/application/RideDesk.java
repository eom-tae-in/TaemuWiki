package ride.rental.application;

import static ride.rental.Refused.Why.*;

import java.time.*;
import java.util.function.Supplier;
import org.springframework.transaction.support.TransactionOperations;
import ride.rental.*;
import ride.rental.domain.Rental;

/** 대여의 유스케이스. 메서드 하나가 대여 DB의 트랜잭션 하나예요. */
public class RideDesk implements Rides, DeviceReports, RegionSwitch, StationEvidence {
    private final RentalStore store; private final InstantSource clock; private final TransactionOperations tx;
    public RideDesk(RentalStore store, InstantSource clock, TransactionOperations tx) { this.store = store; this.clock = clock; this.tx = tx; }

    //#region request
    @Override public Ride request(String tenant, String rider, String key, String bike) {
        return in(() -> {
            boolean open = store.lockRegion(tenant);
            var before = store.byKey(tenant, rider, key);
            if (before.isPresent()) {
                if (before.get().bike().equals(bike)) return view(before.get());
                throw new Refused(KEY_REUSED, "같은 요청 번호로 다른 자전거를 골랐어요");
            }
            if (!open) throw new Refused(REGION_STOPPED, "지금은 새로 빌릴 수 없어요");
            if (!store.reserve(tenant, bike)) throw new Refused(BIKE_NOT_READY, "이 자전거는 빌릴 수 없어요");
            int no = store.nextNumber(tenant);
            var rental = new Rental(tenant, "R" + no, rider, bike, key, "C" + no, State.UNLOCKING, clock.instant(), null, null);
            store.add(rental);
            return view(rental);
        });
    }
    //#endregion
    //#region giveBack
    @Override public Ride giveBack(String tenant, String rider, String id,
            Instant lockedAt, String station) {
        return in(() -> {
            var before = mine(tenant, rider, id);
            var after = before.close(lockedAt, station, clock.instant());
            if (after != before) {
                store.save(after);
                // 반납 하나에 소식 하나. 반납과 함께 저장돼요
                var event = "E" + id.substring(1);
                store.enqueue(new RentalReturned(tenant, event, id, rider,
                        after.bike(), after.returnedAt(), station), Instant.now());
            }
            return view(after);
        });
    }
    //#endregion
    //#region found
    /** 대여소를 찾았어요. 옛 소식을 고치지 않고 새 소식을 보내요. */
    @Override public void found(String tenant, String id, String station) {
        in(() -> {
            var before = store.lock(tenant, id).orElseThrow(
                    () -> new Refused(NO_RENTAL, "그런 대여가 없어요"));
            var after = before.foundAt(station);
            if (after != before) {
                store.save(after);
                store.enqueue(new RentalReturned(tenant,
                        "E" + id.substring(1) + "-S", id, after.rider(),
                        after.bike(), after.returnedAt(), station),
                        Instant.now());
            }
            return null;
        });
    }
    //#endregion
    @Override public Ride see(String tenant, String rider, String id) { return in(() -> view(mine(tenant, rider, id))); }

    @Override public State accept(String tenant, String command, Outcome outcome) {
        return in(() -> {
            var before = store.lockByCommand(tenant, command).orElseThrow(() -> new Refused(NO_COMMAND, "모르는 명령이에요"));
            var after = before.deviceSaid(outcome);
            if (after != before) store.save(after);
            return after.state();
        });
    }
    /** 답이 없는 자물쇠를 모름으로 바꿔요. */
    public int markUnknown() {
        return in(() -> {
            var late = store.startedBefore(clock.instant()).stream().filter(r -> r.overdue(clock.instant())).toList();
            late.forEach(r -> store.save(r.with(State.UNKNOWN)));
            return late.size();
        });
    }
    @Override public void set(String tenant, boolean open) { in(() -> { store.lockRegion(tenant); store.setRegion(tenant, open); return null; }); }

    /** 남의 대여는 "없어요"라고 답해요. 있다는 것도 알려 주지 않아요. */
    private Rental mine(String tenant, String rider, String id) { return store.lock(tenant, id).filter(r -> r.rider().equals(rider)).orElseThrow(() -> new Refused(NO_RENTAL, "그런 대여가 없어요")); }
    private static Ride view(Rental r) { return new Ride(r.id(), r.command(), r.bike(), r.state(), r.returnedAt(), r.station()); }
    private <T> T in(Supplier<T> work) { return tx.execute(status -> work.get()); }
}
