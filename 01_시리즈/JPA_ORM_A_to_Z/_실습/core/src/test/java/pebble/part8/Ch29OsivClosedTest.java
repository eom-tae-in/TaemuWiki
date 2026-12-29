package pebble.part8;

import org.springframework.test.context.TestPropertySource;

/** 29장. spring.jpa.open-in-view=false일 때예요. */
@TestPropertySource(properties = "spring.jpa.open-in-view=false")
class Ch29OsivClosedTest extends OsivScenarios {}
