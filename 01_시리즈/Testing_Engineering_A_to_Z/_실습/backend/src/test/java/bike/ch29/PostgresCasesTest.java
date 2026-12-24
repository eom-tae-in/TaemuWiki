package bike.ch29;

import bike.PostgresConfig;
import org.springframework.context.annotation.Import;

@Import(PostgresConfig.class) class PostgresCasesTest extends CasesC {}
