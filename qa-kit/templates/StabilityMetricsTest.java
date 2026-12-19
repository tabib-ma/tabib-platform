package com.teleconsult.appointment;

import static com.tngtech.archunit.core.importer.ImportOption.Predefined.DO_NOT_INCLUDE_TESTS;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaPackage;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.library.metrics.ArchitectureMetrics;
import com.tngtech.archunit.library.metrics.ComponentDependencyMetrics;
import com.tngtech.archunit.library.metrics.MetricsComponents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Métriques de Robert C. Martin sur les packages du service (doc §16).
 *
 * <ul>
 *   <li>SDP — principe des dépendances stables : un package ne dépend que de packages
 *       au moins aussi stables que lui, I(source) >= I(cible) - tolérance.
 *   <li>SAP — principe des abstractions stables : distance à la séquence principale
 *       D = |A + I - 1| plafonnée, sauf packages de données acceptés.
 *   <li>Les ports doivent être entièrement abstraits (A = 1).
 * </ul>
 *
 * Composants = sous-packages directs de domain, application et infrastructure
 * (ex. domain.model, application.command, infrastructure.persistence).
 * Copier dans chaque service hexagonal en adaptant ROOT.
 */
class StabilityMetricsTest {

  private static final Logger LOG = LoggerFactory.getLogger(StabilityMetricsTest.class);

  private static final String ROOT = "com.teleconsult.appointment";

  /** Écart d'instabilité toléré (les ports parlent le langage du modèle, voir doc §16.4). */
  private static final double SDP_TOLERANCE = 0.10;

  /** Distance maximale à la séquence principale. */
  private static final double MAX_DISTANCE = 0.60;

  /** Packages de données stables et concrets, acceptés dans la « zone de douleur ». */
  private static final Set<String> DATA_PACKAGES =
      Set.of(ROOT + ".domain.event", ROOT + ".domain.exception");

  private static JavaClasses classes;
  private static ComponentDependencyMetrics metrics;
  private static List<String> components;

  @BeforeAll
  static void computeMetrics() {
    classes = new ClassFileImporter().withImportOption(DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    Set<JavaPackage> packages = new HashSet<>();
    for (String layer : List.of("domain", "application", "infrastructure")) {
      if (classes.containPackage(ROOT + "." + layer)) {
        packages.addAll(classes.getPackage(ROOT + "." + layer).getSubpackages());
      }
    }
    metrics = ArchitectureMetrics.componentDependencyMetrics(MetricsComponents.fromPackages(packages));
    components = packages.stream().map(JavaPackage::getName).sorted().toList();
  }

  @Test
  void afficherLeRapport() {
    StringBuilder report = new StringBuilder("\nComposant | Ca | Ce | I | A | D\n");
    for (String c : components) {
      report.append(String.format("%s | %d | %d | %.2f | %.2f | %.2f%n",
          c.substring(ROOT.length() + 1),
          metrics.getAfferentCoupling(c), metrics.getEfferentCoupling(c),
          metrics.getInstability(c), metrics.getAbstractness(c),
          metrics.getNormalizedDistanceFromMainSequence(c)));
    }
    LOG.info("Métriques de stabilité{}", report); // visible dans les rapports Surefire
  }

  @Test
  void lesDependancesVontVersLaStabilite() {
    List<String> violations = new ArrayList<>();
    for (String source : components) {
      Set<String> targets = new HashSet<>();
      for (JavaClass clazz : classesOf(source)) {
        for (Dependency d : clazz.getDirectDependenciesFromSelf()) {
          ownerOf(d.getTargetClass().getPackageName())
              .filter(target -> !target.equals(source))
              .ifPresent(targets::add);
        }
      }
      for (String target : targets) {
        double is = metrics.getInstability(source);
        double it = metrics.getInstability(target);
        if (is + SDP_TOLERANCE < it) {
          violations.add(String.format("%s (I=%.2f) dépend de %s (I=%.2f), moins stable",
              shortName(source), is, shortName(target), it));
        }
      }
    }
    assertThat(violations).as("Principe des dépendances stables").isEmpty();
  }

  @Test
  void lesPackagesRestentProchesDeLaSequencePrincipale() {
    List<String> violations = new ArrayList<>();
    for (String c : components) {
      double d = metrics.getNormalizedDistanceFromMainSequence(c);
      if (!DATA_PACKAGES.contains(c) && d > MAX_DISTANCE) {
        violations.add(String.format("%s : D=%.2f (A=%.2f, I=%.2f)",
            shortName(c), d, metrics.getAbstractness(c), metrics.getInstability(c)));
      }
    }
    assertThat(violations).as("Principe des abstractions stables").isEmpty();
  }

  @Test
  void lesPortsSontEntierementAbstraits() {
    String ports = ROOT + ".domain.port";
    if (components.contains(ports)) {
      assertThat(metrics.getAbstractness(ports)).as("A de domain.port").isEqualTo(1.0);
    }
  }

  private static List<JavaClass> classesOf(String component) {
    return classes.stream()
        .filter(c -> c.getPackageName().equals(component) || c.getPackageName().startsWith(component + "."))
        .toList();
  }

  /** Composant qui contient ce package (préfixe le plus long), s'il appartient au service. */
  private static Optional<String> ownerOf(String packageName) {
    return components.stream()
        .filter(c -> packageName.equals(c) || packageName.startsWith(c + "."))
        .max(Comparator.comparingInt(String::length));
  }

  private static String shortName(String component) {
    return component.substring(ROOT.length() + 1);
  }
}
