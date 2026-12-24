package com.teleconsult.assistant.infrastructure.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** Faux LLM et faux doctor-service : un serveur local, muet si rien n'est préparé. */
final class HttpStub {

  final Map<String, Reply> replies = new ConcurrentHashMap<>();
  final List<Call> calls = new CopyOnWriteArrayList<>();
  final String url;

  HttpStub() {
    InetSocketAddress anyPort = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
    try {
      HttpServer server = HttpServer.create(anyPort, 0, "/", this::answer);
      server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
      server.start();
      url = "http://127.0.0.1:" + server.getAddress().getPort();
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
  }

  private void answer(HttpExchange exchange) throws IOException {
    String sent = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    String authorization = exchange.getRequestHeaders().getFirst("Authorization");
    calls.add(new Call(exchange.getRequestURI().toString(), authorization, sent));
    Reply reply = replies.get(exchange.getRequestURI().getPath());
    if (reply != null) {
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(reply.status(), 0);
      exchange.getResponseBody().write(reply.body().getBytes(StandardCharsets.UTF_8));
      exchange.close();
    }
  }

  record Call(String target, String authorization, String body) {}

  record Reply(int status, String body) {}
}
