package pebble.part9;

import org.springframework.test.context.TestPropertySource;

/** 34장. locking 방식으로 T1~T7을 실행해요. */
@TestPropertySource(properties = "pebble.hold-by=locking")
class Ch34LockingTest extends ApprovalScenarios {}
