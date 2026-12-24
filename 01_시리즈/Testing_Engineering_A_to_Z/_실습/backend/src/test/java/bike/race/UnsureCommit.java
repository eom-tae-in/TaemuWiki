package bike.race;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.*;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** 커밋의 답을 잃게 해요. DB가 정말 커밋했는지는 how가 정해요. */
public class UnsureCommit extends JpaTransactionManager {
    public enum How { 잘_됨, 커밋하고_답을_잃음, 커밋하지_못하고_답을_잃음 }
    public static volatile How next = How.잘_됨;            // 다음 커밋 한 번에만 써요

    UnsureCommit(EntityManagerFactory emf) { super(emf); }

    // #region commit
    @Override protected void doCommit(DefaultTransactionStatus status) {
        How how = next;
        next = How.잘_됨;
        if (how == How.커밋하지_못하고_답을_잃음) super.doRollback(status);
        else super.doCommit(status);
        if (how != How.잘_됨) throw new TransactionSystemException("커밋했는지 모름");
    }
    // #endregion

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {
        @Bean PlatformTransactionManager transactionManager(EntityManagerFactory emf) { return new UnsureCommit(emf); }
    }
}
