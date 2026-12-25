package ride.remote;

import java.util.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ride.remote.RewardClient.Line;
import ride.rewards.MyRewards;

/** 보상이 남의 서버로 간 뒤의 "내 포인트". 알려 준 변경을 모아 두고, 빠진 번호가 있으면 숫자를 말하지 않아요. */
@Component
@Primary
class WalletView implements MyRewards {
    static volatile boolean catchUp = true;
    private final MyRewards ledger; private final RewardClient there; private final SplitStore store;
    WalletView(@Qualifier("myRewards") MyRewards ledger, RewardClient there, SplitStore store) { this.ledger = ledger; this.there = there; this.store = store; }

    private boolean local(String tenant) { return store.in(() -> store.lock(tenant)).who().equals("LOCAL"); }
    private List<Line> known(String tenant, String rider) { return store.db.query("SELECT * FROM wallet_change WHERE tenant=? AND rider=? ORDER BY seq", SplitStore.CHANGE, tenant, rider); }

    //#region view
    @Override public Statement of(String tenant, String rider) {
        if (local(tenant)) return ledger.of(tenant, rider);
        var lines = known(tenant, rider);
        // 1번부터 빠짐없이 있을 때만 잔액이에요
        boolean whole = !lines.isEmpty()
                && lines.get(lines.size() - 1).seq() == lines.size();
        var items = lines.stream().map(WalletView::item).toList();
        return new Statement(whole, whole ? items.stream()
                .mapToInt(Item::points).sum() : null, items);
    }
    //#endregion
    @Override public Optional<Item> paidFor(String tenant, String rental) {
        if (local(tenant)) return ledger.paidFor(tenant, rental);
        return store.db.query("SELECT * FROM wallet_change WHERE tenant=? AND rental_id=? AND purpose='RETURN'", SplitStore.CHANGE, tenant, rental).stream().findFirst().map(WalletView::item);
    }
    /** 주지 않은 까닭은 어느 쪽이 정했든 같은 표에 적혀 있어요. */
    @Override public Optional<Decision> unpaidFor(String tenant, String rental) { return ledger.unpaidFor(tenant, rental); }
    @Override public List<Decision> needStation(String tenant) { return ledger.needStation(tenant); }

    /** 빠진 번호가 있는 지갑은 처음부터 다시 물어요. */
    @Scheduled(fixedDelayString = "${wallet.every:500}") public void fill() {
        if (!catchUp) return;
        for (var w : store.db.queryForList("SELECT tenant, rider FROM wallet_change GROUP BY tenant, rider HAVING MAX(seq) <> COUNT(*)")) {
            String t = (String) w.get("tenant"), r = (String) w.get("rider");
            try { there.changes(t, r).forEach(l -> store.learn(t, l)); } catch (org.springframework.web.client.RestClientException later) { return; }
        }
    }
    private static Item item(Line l) { return new Item(l.rental(), l.purpose(), l.policy(), l.points()); }
}
