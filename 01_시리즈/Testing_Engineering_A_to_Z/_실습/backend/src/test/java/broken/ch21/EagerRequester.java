package broken.ch21;

import bike.approval.BikeHeld;
import bike.unlock.UnlockPort;
import org.springframework.beans.factory.support.*;
import org.springframework.context.annotation.*;
import org.springframework.context.event.EventListener;

/** 결함: 커밋을 기다리지 않고 문을 열어요. */
public class EagerRequester {
    private final UnlockPort lock;
    public EagerRequester(UnlockPort lock) { this.lock = lock; }

    // #region wrong
    @EventListener                                      // 결함: 소식을 듣자마자 보내요
    public void open(BikeHeld held) {
        lock.send(held.approvalNumber(), held.bikeNumber());
    }
    // #endregion

    /** 맞는 것을 빼고 이것을 끼워요. */
    public static class Instead implements BeanDefinitionRegistryPostProcessor {
        @Override public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry r) {
            r.removeBeanDefinition("unlockRequester");
            r.registerBeanDefinition("eagerRequester", new RootBeanDefinition(EagerRequester.class));
        }
    }
}
