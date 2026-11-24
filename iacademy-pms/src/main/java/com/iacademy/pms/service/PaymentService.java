package com.iacademy.pms.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import com.iacademy.pms.entity.Appointment;
import com.iacademy.pms.entity.AppointmentStatus;
import com.iacademy.pms.entity.MaintenanceProcedure;
import com.iacademy.pms.entity.Payment;
import com.iacademy.pms.repository.MaintenanceProcedureRepository;
import com.iacademy.pms.repository.PaymentRepository;
import com.iacademy.pms.request.PaymentRequest;
import com.iacademy.pms.response.BillingSummary;
import com.iacademy.pms.response.PaymentResponse;
import com.iacademy.pms.response.ReceiptResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.FindAuthenticatedUser;
import com.iacademy.pms.util.Money;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Payments (full or partial) for completed services, and the receipt issued for each payment. */
@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final MaintenanceProcedureRepository procedures;
    private final AppointmentService appointments;
    private final BillingService billing;
    private final FindAuthenticatedUser currentUser;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, MaintenanceProcedureRepository procedures,
                          AppointmentService appointments, BillingService billing,
                          FindAuthenticatedUser currentUser, Clock clock) {
        this.payments = payments; this.procedures = procedures; this.appointments = appointments;
        this.billing = billing; this.currentUser = currentUser; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BillingSummary billing(long appointmentId) {
        return billing.summarize(appointments.require(appointmentId));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> list(long appointmentId) {
        Appointment a = appointments.require(appointmentId);
        return payments.findByAppointmentIdOrderByIdAsc(appointmentId).stream().map(p -> toResponse(p, null)).toList();
    }

    @Transactional
    public PaymentResponse pay(long appointmentId, PaymentRequest r) {
        Appointment a = appointments.require(appointmentId);
        if (a.getStatus() != AppointmentStatus.COMPLETED)
            throw Errors.conflict("Payments can only be recorded after the service is completed (current status: " + a.getStatus() + ")");
        BillingSummary before = billing.summarize(a);
        if (before.balance().signum() <= 0) throw Errors.conflict("This appointment is already fully paid");
        if (Money.of(r.amount()).compareTo(before.balance()) > 0)
            throw Errors.badRequest("Amount exceeds the remaining balance of " + before.balance().toPlainString());

        Payment p = new Payment();
        p.setAppointment(a);
        p.setAmount(Money.of(r.amount()));
        p.setMethod(r.method());
        p.setReference(Text.trimToNull(r.reference()));
        p.setReceivedBy(currentUser.getAuthenticatedUser().getUsername());
        p = payments.saveAndFlush(p); // flush to obtain the generated id
        p.setReceiptNumber(String.format("RCPT-%d-%06d", java.time.LocalDate.now(clock).getYear(), p.getId()));
        p = payments.save(p);
        return toResponse(p, billing.summarize(a));
    }

    /** Receipt reflects the account as of this payment (later payments are not counted). */
    @Transactional(readOnly = true)
    public ReceiptResponse receipt(long paymentId) {
        Payment payment = payments.findById(paymentId).orElseThrow(() -> Errors.notFound("Payment"));
        Appointment a = payment.getAppointment();
        List<Payment> upToHere = payments.findByAppointmentIdOrderByIdAsc(a.getId()).stream()
                .filter(x -> x.getId() <= payment.getId()).toList();
        BillingSummary summary = billing.summarize(a, upToHere);

        List<ReceiptResponse.Line> lines = new ArrayList<>();
        lines.add(new ReceiptResponse.Line(a.getServicePackage().getName(), Money.of(a.getQuotedPrice())));
        for (MaintenanceProcedure proc : procedures.findByAppointmentIdOrderByIdAsc(a.getId()))
            if (Money.of(proc.getCost()).signum() > 0)
                lines.add(new ReceiptResponse.Line(proc.getDescription(), Money.of(proc.getCost())));

        var vehicle = a.getVehicle();
        var customer = vehicle.getCustomer();
        return new ReceiptResponse(payment.getReceiptNumber(), payment.getPaidAt(), payment.getReceivedBy(),
                a.getId(), a.getCompletedAt(), customer.getFullName(), customer.getPhone(),
                vehicle.getPlateNumber(), vehicle.getDescription(), a.getOdometerKm(),
                a.getServicePackage().getName(), a.getMechanic() == null ? null : a.getMechanic().getFullName(),
                lines, summary.total(), Money.of(payment.getAmount()), payment.getMethod(), payment.getReference(),
                summary.totalPaid(), summary.balance(), summary.paymentStatus());
    }

    private PaymentResponse toResponse(Payment p, BillingSummary summary) {
        return new PaymentResponse(p.getId(), p.getAppointment().getId(), p.getReceiptNumber(),
                Money.of(p.getAmount()), p.getMethod(), p.getReference(), p.getReceivedBy(), p.getPaidAt(), summary);
    }
}
