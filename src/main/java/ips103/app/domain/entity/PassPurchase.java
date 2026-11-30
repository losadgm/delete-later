package ips103.app.domain.entity;

import java.time.LocalDateTime;
import ips103.app.domain.value.PassPaymentMethod;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Historical purchase snapshot. Amounts are integer EUR cents, rates are percentages. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PassPurchase {
    private long id;
    private long memberId;
    private LocalDateTime purchasedAt;
    private int subtotalCents;
    private int volumePercent;
    private int memberPercent;
    private int familyPercent;
    private int totalCents;
    private PassPaymentMethod paymentMethod;
    /** Uniquely identifies a member's submission for safe retries by the later service. */
    private String requestToken;
}
