package com.teleconsult.platform.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ContractSchemaValidatorTest {

  private final ContractSchemaValidator validator = ContractSchemaValidator.create();

  @Test
  void valideTousLesExemplesEtContreExemples() throws IOException {
    Path dir = validator.contractsDirectory();
    Map<String, String> schemas = new HashMap<>();
    try (Stream<Path> s = Files.walk(dir)) {
      s.filter(p -> p.toString().endsWith(".schema.json"))
          .forEach(p -> {
            String name = p.getFileName().toString().replace(".schema.json", "");
            schemas.put(name, dir.relativize(p).toString().replace('\\', '/'));
          });
    }
    assertThat(checkDir("valid", schemas)).isPositive();
    assertThat(checkDir("invalid", schemas)).isPositive();
  }

  @Test
  void afficheCheminJsonRegleEtRefuseSchemaInconnu() throws IOException {
    Path bad =
        validator
            .contractsDirectory()
            .resolve("examples/invalid/appointment-event/motif-dans-evenement.json");
    String json = Files.readString(bad);
    assertThatThrownBy(() -> validator.assertValid("events/appointment-event.schema.json", json))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("$.payload")
        .hasMessageContaining("additionalProperties");
    assertThatThrownBy(() -> validator.validate("http/absent.schema.json", "{}"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private int checkDir(String kind, Map<String, String> schemas) throws IOException {
    Path root = validator.contractsDirectory().resolve("examples").resolve(kind);
    try (Stream<Path> s = Files.walk(root)) {
      var files = s.filter(Files::isRegularFile).sorted().toList();
      for (Path f : files) {
        String schema = schemas.get(root.relativize(f).getName(0).toString());
        assertThat(schema).as("Schéma pour %s", f).isNotNull();
        String json = Files.readString(f);
        if ("valid".equals(kind)) {
          validator.assertValid(schema, json);
        } else {
          validator.assertInvalid(schema, json);
        }
      }
      return files.size();
    }
  }
}
