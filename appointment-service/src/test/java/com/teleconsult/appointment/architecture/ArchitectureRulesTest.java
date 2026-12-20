package com.teleconsult.appointment.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

/** Règles d'architecture hexagonale et de nommage (ADR-03, ADR-22, doc §2.4 et §15). */
@AnalyzeClasses(
    packages = "com.teleconsult.appointment",
    importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

  @ArchTest
  static final ArchRule HEXAGONE =
      onionArchitecture()
          .domainModels(
              "..domain.model..", "..domain.event..", "..domain.exception..", "..domain.policy..")
          .domainServices("..domain.port..")
          .applicationServices("..application..")
          .adapter("web", "..infrastructure.web..")
          .adapter("persistence", "..infrastructure.persistence..")
          .adapter("messaging", "..infrastructure.messaging..")
          .adapter("doctor", "..infrastructure.doctor..")
          .adapter("video", "..infrastructure.video..")
          .withOptionalLayers(true);

  @ArchTest
  static final ArchRule DOMAINE_PUR =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta.persistence..",
              "org.hibernate..",
              "org.apache.kafka..",
              "com.fasterxml.jackson..",
              "tools.jackson..")
          .because("le domaine ne dépend d'aucun framework (ADR-03)");

  @ArchTest
  static final ArchRule APPLICATION_SANS_INFRASTRUCTURE =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..infrastructure..")
          .because("l'application ne dépend jamais de l'infrastructure (doc §15)");

  @ArchTest
  static final ArchRule SANS_CYCLE =
      slices().matching("com.teleconsult.appointment.(*).(*)..").should().beFreeOfCycles();

  @ArchTest
  static final ArchRule HANDLERS =
      classes()
          .that()
          .resideInAPackage("..application.command")
          .and()
          .areNotRecords()
          .and()
          .areNotInterfaces()
          .and()
          .doNotHaveSimpleName("package-info")
          .should()
          .haveSimpleNameEndingWith("Handler");

  @ArchTest
  static final ArchRule CONTROLEURS =
      classes()
          .that()
          .areAnnotatedWith(RestController.class)
          .should()
          .haveSimpleNameEndingWith("Controller")
          .andShould()
          .resideInAPackage("..infrastructure.web..");

  @ArchTest
  static final ArchRule ADAPTATEURS =
      classes()
          .that()
          .resideInAPackage("..infrastructure..")
          .and()
          .haveSimpleNameEndingWith("Adapter")
          .should()
          .implement(
              DescribedPredicate.describe(
                  "un port du domaine", c -> c.getPackageName().contains(".domain.port")));

  @ArchTest
  static final ArchRule ENTITES_JPA_CACHEES =
      noClasses()
          .that()
          .resideOutsideOfPackage("..infrastructure.persistence..")
          .should()
          .dependOnClassesThat()
          .haveSimpleNameEndingWith("JpaEntity")
          .because("une entité JPA ne sort jamais de la couche persistance");

  @ArchTest
  static final ArchRule EXCEPTIONS =
      classes()
          .that()
          .areAssignableTo(Exception.class)
          .should()
          .haveSimpleNameEndingWith("Exception");

  @ArchTest
  static final ArchRule PAS_DE_SYSTEM_OUT =
      noClasses()
          .should()
          .accessField(System.class, "out")
          .orShould()
          .accessField(System.class, "err");
}
