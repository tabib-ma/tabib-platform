package com.teleconsult.doctor.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

/** Règles d'un service en couches (ADR-03, doc §2.3 et §2.4). */
@AnalyzeClasses(
    packages = "com.teleconsult.doctor",
    importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

  @ArchTest
  static final ArchRule SANS_CYCLE_ENTRE_FONCTIONNALITES =
      slices().matching("com.teleconsult.doctor.(*)..").should().beFreeOfCycles();

  @ArchTest
  static final ArchRule COUCHES_DANS_LE_BON_SENS =
      noClasses()
          .that()
          .resideInAnyPackage("..repository..", "..model..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..web..", "..service..", "..command..", "..query..")
          .because("web -> service, command ou query -> repository -> model, jamais l'inverse");

  @ArchTest
  static final ArchRule SERVICE_SANS_WEB =
      noClasses()
          .that()
          .resideInAnyPackage("..service..", "..command..", "..query..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..web..");

  @ArchTest
  static final ArchRule CONTROLEURS =
      classes()
          .that()
          .areAnnotatedWith(RestController.class)
          .should()
          .haveSimpleNameEndingWith("Controller")
          .andShould()
          .resideInAPackage("..web..");

  @ArchTest
  static final ArchRule ENTITES_NE_SORTENT_PAS_DU_WEB =
      noClasses()
          .that()
          .resideInAPackage("..web..")
          .should()
          .dependOnClassesThat()
          .areAnnotatedWith("jakarta.persistence.Entity")
          .because("les contrôleurs ne renvoient que des records (doc §2.4)");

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
