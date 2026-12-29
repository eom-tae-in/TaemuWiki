package pebble.part1;

import org.springframework.test.context.TestPropertySource;

/** 02장. Spring Boot 4.1의 connection-fetch=lazy로 같은 실험을 다시 해요. */
@TestPropertySource(properties = "spring.datasource.connection-fetch=lazy")
class Ch02LazyConnectionTest extends Ch02LayersTest {
    @Override protected String recordName() { return "02-connection-lazy"; }
}
