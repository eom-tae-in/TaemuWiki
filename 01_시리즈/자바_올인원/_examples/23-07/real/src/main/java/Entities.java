import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;

/** 실습용 엔티티 모음 — 같은 member 표를 설정만 다르게 세 번 매핑했어요 */
final class Entities {
    @Entity(name = "Team") @Table(name = "team")
    static class Team {
        @Id Long id;
        String name;
        @OneToMany(mappedBy = "team") @OrderBy("id") List<Member> members = new ArrayList<>();      // 기본 LAZY
    }

    @Entity(name = "Member") @Table(name = "member")
    static class Member {
        @Id Long id;
        String name;
        String email;
        @ManyToOne(fetch = FetchType.LAZY) Team team;
    }

    @Entity(name = "MemberDynamic") @Table(name = "member") @DynamicUpdate
    static class MemberDynamic {
        @Id Long id;
        String name;
        String email;
    }

    @Entity(name = "MemberEager") @Table(name = "member")
    static class MemberEager {
        @Id Long id;
        String name;
        @ManyToOne Team team;                                                                        // 기본 EAGER
    }

    @Entity(name = "Account") @Table(name = "account")
    static class Account {
        @Id Long id;
        int balance;
        @Version int version;
    }

    @Entity(name = "LogIdentity") @Table(name = "log_identity")
    static class LogIdentity {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        String msg = "x";
    }

    @Entity(name = "LogSequence") @Table(name = "log_sequence")
    static class LogSequence {
        @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "log_seq") @SequenceGenerator(name = "log_seq", sequenceName = "log_seq", allocationSize = 50) Long id;
        String msg = "x";
    }
}
