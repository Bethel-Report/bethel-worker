package com.bethelreport.worker.messaging;

public record GenerationResultMessage(
    Long generationRequestId, String status, String storageKey, String failureReason) {
  public GenerationResultMessage(Long generationRequestId, String status, String failureReason) {
    this(generationRequestId, status, null, failureReason);
  }
}
