package com.iacademy.pms.service;

import java.math.BigDecimal;
import java.util.List;
import com.iacademy.pms.entity.Appointment;
import com.iacademy.pms.entity.MaintenanceProcedure;
import com.iacademy.pms.entity.Payment;
import com.iacademy.pms.repository.MaintenanceProcedureRepository;
import com.iacademy.pms.repository.PaymentRepository;
import com.iacademy.pms.response.BillingSummary;
import com.iacademy.pms.response.BillingSummary.PaymentStatus;
import com.iacademy.pms.util.Money;
import org.springframework.stereotype.Service;

/** Amount due = price quoted at booking + any additional charges recorded with the procedures. */
@Service
public class BillingService {
    private final MaintenanceProcedureRepository procedures;
    private final PaymentRepository payments;

    public BillingService(MaintenanceProcedureRepository procedures, PaymentRepository payments) {
        this.procedures = procedures; this.payments = payments;
    }

    public BillingSummary summarize(Appointment a) {
        return summarize(a, payments.findByAppointmentIdOrderByIdAsc(a.getId()));
    }

    /** Summary counting only the given payments (used for a receipt as of its own payment). */
    public BillingSummary summarize(Appointment a, List<Payment> countedPayments) {
        BigDecimal base = Money.of(a.getQuotedPrice());
        BigDecimal extras = Money.ZERO;
        for (MaintenanceProcedure p : procedures.findByAppointmentIdOrderByIdAsc(a.getId()))
            extras = extras.add(Money.of(p.getCost()));
        BigDecimal paid = Money.ZERO;
        for (Payment p : countedPayments) paid = paid.add(Money.of(p.getAmount()));
        BigDecimal total = base.add(extras);
        BigDecimal balance = total.subtract(paid);
        PaymentStatus status = paid.signum() == 0 && total.signum() > 0 ? PaymentStatus.UNPAID
                : balance.signum() > 0 ? PaymentStatus.PARTIAL : PaymentStatus.PAID;
        return new BillingSummary(base, extras, total, paid, balance, status);
    }
}
