package bike.ch29;

import bike.MySqlConfig;
import org.springframework.context.annotation.Import;

@Import(MySqlConfig.class) class MySqlCasesTest extends CasesC {}
