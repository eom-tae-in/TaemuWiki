package bike.approval;

import org.springframework.context.annotation.*;

import java.util.UUID;
import java.util.function.Supplier;

@Configuration
class ApprovalConfig {
    @Bean Supplier<String> approvalNumbers() { return () -> "R" + UUID.randomUUID().toString().replace("-", "").substring(0, 20); }
}
