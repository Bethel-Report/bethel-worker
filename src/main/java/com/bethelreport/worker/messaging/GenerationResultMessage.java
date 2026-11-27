package com.bethelreport.worker.messaging;

public record GenerationResultMessage(
    Long generationRequestId, String status, String storageKey, String failureReason) {}
