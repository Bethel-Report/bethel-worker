package com.bethelreport.worker.observability;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import java.util.List;
import java.util.function.BooleanSupplier;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;

@Slf4j
public final class WorkerJobTelemetry {

  private static final DoubleHistogram DURATION =
      GlobalOpenTelemetry.getMeter("com.bethelreport.worker")
          .histogramBuilder("bethel.worker.job.duration")
          .setUnit("s")
          .setDescription("Time spent in one worker job attempt")
          .setExplicitBucketBoundariesAdvice(
              List.of(0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0, 30.0, 120.0))
          .build();

  private WorkerJobTelemetry() {}

  public static void record(String jobType, BooleanSupplier process) {
    long started = System.nanoTime();
    boolean succeeded = false;
    try {
      succeeded = process.getAsBoolean();
    } finally {
      double duration = (System.nanoTime() - started) / 1_000_000_000.0;
      String outcome = succeeded ? "success" : "failure";
      DURATION.record(
          duration,
          Attributes.builder().put("job.type", jobType).put("job.outcome", outcome).build());
      if (!succeeded) {
        Span.current().setStatus(StatusCode.ERROR);
      }
      log.atLevel(succeeded ? Level.INFO : Level.WARN)
          .log(
              "event=worker.job.finished job_type={} outcome={} duration_s={}",
              jobType,
              outcome,
              duration);
    }
  }
}
