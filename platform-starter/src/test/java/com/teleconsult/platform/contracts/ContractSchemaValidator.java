package com.teleconsult.platform.contracts;

import com.networknt.schema.AbsoluteIri;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.path.PathType;
import com.networknt.schema.resource.InputStreamSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Utilitaire de test partagé de conformité aux schémas JSON 2020-12. Contrat : contracts/README.md.
 */
public final class ContractSchemaValidator {

  private static final String BASE_URI = "https://tabib.ma/contracts/";

  private final Path contractsDir;
  private final SchemaRegistry registry;

  private ContractSchemaValidator(Path contractsDir) {
    this.contractsDir = contractsDir.toAbsolutePath().normalize();
    SchemaRegistryConfig cfg =
        SchemaRegistryConfig.builder()
            .formatAssertionsEnabled(true)
            .pathType(PathType.JSON_PATH)
            .build();
    this.registry =
        SchemaRegistry.withDefaultDialect(
            SpecificationVersion.DRAFT_2020_12,
            b -> b.schemaRegistryConfig(cfg).resourceLoaders(l -> l.add(this::loadLocal)));
  }

  public static ContractSchemaValidator create() {
    String configured = System.getProperty("tabib.contracts.dir");
    if (configured != null && !configured.isBlank()) {
      return fromDirectory(Path.of(configured));
    }
    Path cur = Path.of("").toAbsolutePath().normalize();
    for (int i = 0; i <= 6 && cur != null; i++, cur = cur.getParent()) {
      Path candidate = cur.resolve("contracts");
      if (Files.isRegularFile(candidate.resolve("README.md"))) {
        return fromDirectory(candidate);
      }
    }
    throw new IllegalStateException("Dossier contracts/ introuvable");
  }

  public static ContractSchemaValidator fromDirectory(Path dir) {
    Objects.requireNonNull(dir, "contractsDir");
    if (!Files.isDirectory(dir)) {
      throw new IllegalArgumentException("Dossier contracts/ invalide : " + dir);
    }
    return new ContractSchemaValidator(dir);
  }

  public Path contractsDirectory() {
    return contractsDir;
  }

  public List<Violation> validate(String schemaPath, String json) {
    String rel =
        schemaPath.replace('\\', '/').replaceFirst("^/+", "").replaceFirst("^contracts/", "");
    if (resolve(rel) == null) {
      throw new IllegalArgumentException("Schéma introuvable : " + rel);
    }
    Schema schema = registry.getSchema(SchemaLocation.of(BASE_URI + rel));
    return schema.validate(json, InputFormat.JSON).stream()
        .map(e -> new Violation(e.getInstanceLocation().toString(), e.getKeyword(), e.getMessage()))
        .toList();
  }

  public void assertValid(String schemaPath, String json) {
    List<Violation> violations = validate(schemaPath, json);
    if (!violations.isEmpty()) {
      String msg = violations.stream().map(Violation::toString).collect(Collectors.joining("; "));
      throw new AssertionError("JSON non conforme à " + schemaPath + " : " + msg);
    }
  }

  public void assertInvalid(String schemaPath, String json) {
    if (validate(schemaPath, json).isEmpty()) {
      throw new AssertionError("JSON accepté à tort par " + schemaPath);
    }
  }

  private InputStreamSource loadLocal(AbsoluteIri iri) {
    String value = iri.toString();
    Path target = value.startsWith(BASE_URI) ? resolve(value.substring(BASE_URI.length())) : null;
    return target != null ? () -> Files.newInputStream(target) : null;
  }

  private Path resolve(String relative) {
    Path p = contractsDir.resolve(relative).normalize();
    return p.startsWith(contractsDir) && Files.isRegularFile(p) ? p : null;
  }

  public record Violation(String jsonPath, String keyword, String message) {
    @Override
    public String toString() {
      return jsonPath + " [" + keyword + "]: " + message;
    }
  }
}
