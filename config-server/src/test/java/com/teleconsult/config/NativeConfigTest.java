package com.teleconsult.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Le profil du rendu sert config-repo/ sans Git ni OpenBao (IN-R). */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "CONFIG_PASSWORD=test-config",
      "CONFIG_LOCATION=file:../config-repo/",
      "eureka.client.enabled=false"
    })
@ActiveProfiles("native")
class NativeConfigTest {

  @Value("${local.server.port}")
  private int port;

  @Test
  void sertLaConfigurationDeChaqueService() throws Exception {
    for (String service : new String[] {"auth", "doctor", "appointment", "notification"}) {
      HttpResponse<String> response = get("/" + service + "-service/dev", "config:test-config");
      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(response.body())
          .contains("jdbc:postgresql://postgres:5432/" + service + "_db", "kafka:9092");
    }
    assertThat(get("/auth-service/dev", "config:test-config").body())
        .contains("\"tabib.security.mfa-required\":false");
  }

  @Test
  void refuseSansMotDePasseMaisLaisseLaSantePublique() throws Exception {
    assertThat(get("/auth-service/dev", "config:faux").statusCode()).isEqualTo(401);
    HttpRequest health = HttpRequest.newBuilder(uri("/actuator/health")).build();
    assertThat(send(health).statusCode()).isEqualTo(200);
  }

  private HttpResponse<String> get(String path, String credentials) throws Exception {
    String basic = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    return send(
        HttpRequest.newBuilder(uri(path)).header("Authorization", "Basic " + basic).build());
  }

  private URI uri(String path) {
    return URI.create("http://localhost:" + port + path);
  }

  private static HttpResponse<String> send(HttpRequest request) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
  }
}
