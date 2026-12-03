package com.bethelreport.worker.messaging;

import java.time.LocalDate;

public record GenerationJobMessage(
    Long generationRequestId,
    Long bethelId,
    String type,
    String format,
    LocalDate periodStart,
    LocalDate periodEnd,
    String recipientEmail) {}
