package bike.approval;

import jakarta.persistence.*;

@Embeddable
public record ApprovalId(@Column(name = "tenant_id") String tenant, @Column(name = "approval_id") String number) {}
