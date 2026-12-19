package com.teleconsult.appointment;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Règles d'architecture et de nommage d'un service hexagonal (ADR-03, CONTRIBUTING.md §4).
 * Copier dans chaque service hexagonal en adaptant le package racine.
 */
@AnalyzeClasses(packages = "com.teleconsult.appointment", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

  // Dépendances : infrastructure -> application -> domain, jamais l'inverse
  @ArchTest
  static final ArchRule hexagone =
      onionArchitecture()
          .domainModels("..domain.model..", "..domain.event..", "..domain.exception..")
          .domainServices("..domain.port..")
          .applicationServices("..application..")
          .adapter("web", "..infrastructure.web..")
          .adapter("persistence", "..infrastructure.persistence..")
          .adapter("messaging", "..infrastructure.messaging..")
          .adapter("doctor", "..infrastructure.doctor..")
          .adapter("video", "..infrastructure.video..");

  // Le domaine reste du Java pur
  @ArchTest
  static final ArchRule domainePur =
      noClasses().that().resideInAPackage("..domain..")
          .should().dependOnClassesThat().resideInAnyPackage(
              "org.springframework..", "jakarta.persistence..", "org.hibernate..",
              "org.apache.kafka..", "com.fasterxml.jackson..")
          .because("le domaine ne dépend d'aucun framework (ADR-03, ADR-22)");

  // Pas de cycle entre fonctionnalités
  @ArchTest
  static final ArchRule sansCycle =
      slices().matching("com.teleconsult.appointment.(*)..").should().beFreeOfCycles();

  // Nommage
  @ArchTest
  static final ArchRule handlers =
      classes().that().resideInAPackage("..application.command")   // les règles sont dans application.command.booking
          .and().areNotRecords()
          .should().haveSimpleNameEndingWith("Handler");

  // Ports de lecture (CQRS) : définis par l'application, implémentés par la persistance
  @ArchTest
  static final ArchRule lectureSansInfrastructure =
      noClasses().that().resideInAPackage("..application..")
          .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
          .because("l'application ne dépend jamais de l'infrastructure (doc §15)");

  @ArchTest
  static final ArchRule controleurs =
      classes().that().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
          .should().haveSimpleNameEndingWith("Controller")
          .andShould().resideInAPackage("..infrastructure.web..");

  @ArchTest
  static final ArchRule adaptateurs =
      classes().that().resideInAPackage("..infrastructure..")
          .and().haveSimpleNameEndingWith("Adapter")
          .should().implement(com.tngtech.archunit.base.DescribedPredicate.describe(
              "un port du domaine",
              c -> c.getPackageName().contains(".domain.port.")));

  @ArchTest
  static final ArchRule entitesJpaCachees =
      noClasses().that().resideOutsideOfPackage("..infrastructure.persistence..")
          .should().dependOnClassesThat().haveSimpleNameEndingWith("JpaEntity")
          .because("une entité JPA ne sort jamais de la couche persistance");

  @ArchTest
  static final ArchRule exceptions =
      classes().that().areAssignableTo(Exception.class)
          .should().haveSimpleNameEndingWith("Exception");

  @ArchTest
  static final ArchRule pasDeSystemOut =
      noClasses().should().accessField(System.class, "out")
          .orShould().accessField(System.class, "err");
}
