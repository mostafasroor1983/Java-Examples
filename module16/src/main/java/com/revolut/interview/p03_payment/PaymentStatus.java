package com.revolut.interview.p03_payment;

/**
 * Payment lifecycle states. AUTHORISED means the funds are reserved (حجز المبلغ دون تحصيله); CAPTURED means they were
 * actually taken. DECLINED is a business refusal, FAILED a technical error, REFUNDED a completed refund (استرداد المبلغ للعميل).
 */
public enum PaymentStatus { PENDING, AUTHORISED, CAPTURED, DECLINED, FAILED, REFUNDED }
