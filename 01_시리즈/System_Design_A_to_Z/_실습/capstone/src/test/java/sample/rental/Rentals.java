package sample.rental;

import sample.reward.Rewards;

/** 대여 모듈이 밖에 내놓은 문. 반납하면 보상을 직접 불러요. */
public class Rentals {
    private final Rewards rewards;
    public Rentals(Rewards rewards) { this.rewards = rewards; }
    public void giveBack(long ride) { rewards.grant(ride); }
}
