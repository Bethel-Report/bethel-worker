package com.bethelreport.worker.observability;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.InetSocketAddress;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "worker.health.enabled", havingValue = "true")
public class WorkerHealthEndpoint {

  private static final String HEALTH_PATH = "/health";
  private static final int HEALTH_PORT = 8080;

  private HttpServer server;

  @EventListener(ApplicationReadyEvent.class)
  void start() throws IOException {
    server =
        HttpServer.create(
            new InetSocketAddress(HEALTH_PORT), 0, HEALTH_PATH, WorkerHealthEndpoint::respond);
    server.start();
  }

  @PreDestroy
  void stop() {
    if (server != null) {
      server.stop(0);
    }
  }

  private static void respond(HttpExchange exchange) throws IOException {
    try (exchange) {
      if (!HEALTH_PATH.equals(exchange.getRequestURI().getPath())) {
        exchange.sendResponseHeaders(404, -1);
      } else if (!"GET".equals(exchange.getRequestMethod())) {
        exchange.getResponseHeaders().set("Allow", "GET");
        exchange.sendResponseHeaders(405, -1);
      } else {
        exchange.sendResponseHeaders(204, -1);
      }
    }
  }
}
