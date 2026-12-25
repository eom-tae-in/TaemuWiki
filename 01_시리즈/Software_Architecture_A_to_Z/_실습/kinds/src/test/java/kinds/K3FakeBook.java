package kinds;

import ride.rewards.application.RewardBook;

/** 가짜 장부가 규격을 지키는지. */
class K3FakeBook extends BookRules { @Override protected RewardBook book() { return new MemoryBook(); } }
