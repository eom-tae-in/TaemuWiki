package moduta;

import java.util.*;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.*;

/** 지킴이를 하나씩 빼고 같은 시험을 돌려요. 아무 시험도 잡지 못하면, 시험이 모자라거나 그 지킴이가 겹친 거예요. */
class WithoutOne {
    // #region guards
    static final List<Set<String>> REMOVED = List.of(
            Set.of(), Set.of("상태 조건"), Set.of("번호 조건"),
            Set.of("상태 조건", "번호 조건"), Set.of("한 트랜잭션"),
            Set.of("요청 키의 유일 제약"), Set.of("자전거·번호의 유일 제약"),
            Set.of("번호 조건", "자전거·번호의 유일 제약"),
            Set.of("상태 조건", "번호 조건", "자전거·번호의 유일 제약"),
            Set.of("이전 결과 찾기"), Set.of("권한 확인"));
    // #endregion

    public static void main(String[] args) throws Exception {
        for (var db : Service.DBS.entrySet()) try (var s = new Stripped(db.getKey())) {
            System.out.println("[" + db.getValue() + "] 빠진 것 → 잡아낸 시험");
            for (var without : REMOVED) {
                StrippedApprover.without = without;
                var caught = new ArrayList<>(OneOrTwo.failures(s)); String admin = AdminSql.run(s, AdminSql.FORGOT);
                if (admin.contains("덮어씀")) caught.add("관리 SQL이 끼어듦");
                System.out.printf("  %s | %s%n", without.isEmpty() ? "없음" : String.join(" + ", new TreeSet<>(without)), caught.isEmpty() ? "아무 시험도 못 잡음" : String.join(", ", caught.stream().map(c -> c.split(" ")[0].startsWith("T") ? c.split(" ")[0] : c).distinct().toList()));
                if (without.isEmpty() && !caught.isEmpty()) throw new AssertionError(caught);
            }
        }
        StrippedApprover.without = Set.of();
    }

    /** 유일 제약을 뺀 표로 다시 만들어요. */
    static class Stripped extends Design {
        Stripped(String db) throws Exception { super(db, "stripped", 1); }
        @Override void reset() throws Exception {
            super.reset(); var gone = StrippedApprover.without;
            if (gone.contains("요청 키의 유일 제약")) drop("uk_approval_command");
            if (gone.contains("자전거·번호의 유일 제약")) drop("uk_approval_hold");
        }
        private void drop(String name) {
            if (db.equals("mysql")) jdbc.sql("ALTER TABLE approval ADD INDEX " + name + "_plain (tenant_id, bike_id)").update();       // 외래키가 쓸 인덱스는 남겨요
            jdbc.sql("ALTER TABLE approval DROP " + (db.equals("mysql") ? "INDEX " : "CONSTRAINT ") + name).update();
        }
    }

    /** 이전 결과 찾기와 권한 확인은 다른 부품이라, 시험에서만 빈 부품으로 바꿔요. */
    @Configuration
    static class Empty {
        @Bean static BeanPostProcessor empty() {
            return new BeanPostProcessor() {
                @Override public Object postProcessBeforeInitialization(Object bean, String name) {
                    if (bean instanceof Permissions) return new Permissions(0) { @Override void check(String t, String r) { if (!StrippedApprover.without.contains("권한 확인")) super.check(t, r); } };
                    return bean;
                }
                @Override public Object postProcessAfterInitialization(Object bean, String name) {
                    if (!(bean instanceof Facts real)) return bean;
                    return new Facts(null) {
                        @Override public Optional<Approved> before(Approve c) { return StrippedApprover.without.contains("이전 결과 찾기") ? Optional.empty() : real.before(c); }
                        @Override public Optional<Approved> succeeded(String t, String r, String k) { return real.succeeded(t, r, k); }
                        @Override public int availableVersion(Approve c) { return real.availableVersion(c); }
                    };
                }
            };
        }
    }
}
