package pebble.payment;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pebble.rental.Rental;

/** 결제 시도 한 번이에요. 실패한 시도도 지우지 않고 이력으로 남겨요. */
@Entity
@Table(name = "payment_attempt")
public class PaymentAttempt {

    @EmbeddedId
    private PaymentAttemptId id;

    @Column(name = "rental_id", length = 24, nullable = false)
    private String rentalId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
            @JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id",
                    insertable = false, updatable = false),
            @JoinColumn(name = "rental_id", referencedColumnName = "rental_id",
                    insertable = false, updatable = false)})
    private Rental rental;

    @Enumerated(EnumType.STRING)
    @Column(name = "pay_state", length = 12, nullable = false)
    private PayState payState;

    @Column(name = "amount_krw", nullable = false)
    private int amountKrw;

    protected PaymentAttempt() {}

    public PaymentAttempt(PaymentAttemptId id, Rental rental, PayState payState, int amountKrw) {
        if (!rental.getId().getTenantId().equals(id.getTenantId())) {
            throw new IllegalArgumentException("다른 지역의 대여에 결제할 수 없어요");
        }
        if (amountKrw <= 0) throw new IllegalArgumentException("결제 금액은 1원 이상이에요");
        this.id = id;
        this.rentalId = rental.getId().getRentalId();
        this.rental = rental;
        this.payState = payState;
        this.amountKrw = amountKrw;
    }

    public PaymentAttemptId getId() { return id; }
    public String getRentalId() { return rentalId; }
    public Rental getRental() { return rental; }
    public PayState getPayState() { return payState; }
    public int getAmountKrw() { return amountKrw; }
}
