package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class MedRezepteToFhirPropertiesValidationTest {
  private static final String[] VALID_PROPERTIES = {
    "fhir.systems.identifiers.patient-id=https://example.org/patient-id",
    "fhir.systems.identifiers.encounter-id=https://example.org/encounter-id",
    "fhir.systems.identifiers.rezept-medication-request-id=https://example.org/request-id",
    "fhir.systems.identifiers.rezept-medication-id=https://example.org/medication-id",
    "fhir.systems.identifiers.rezept-medication-text-id=https://example.org/medication-text-id",
    "fhir.systems.identifiers.device-id=https://example.org/device-id",
    "fhir.systems.identifiers.source-system=https://example.org/source-system",
    "fhir.systems.full-url-base=https://example.org/fhir",
    "fhir.source-system-value-template=urn:example:rezept_id=%s;rezept_pos=%s",
  };

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withUserConfiguration(PropertiesConfiguration.class)
          .withPropertyValues(VALID_PROPERTIES);

  @Test
  void bind_withAllPropertiesSet_shouldStart() {
    contextRunner.run(
        context -> {
          assertThat(context).hasNotFailed();
          var properties = context.getBean(MedRezepteToFhirProperties.class);
          assertThat(properties.systems().identifiers().deviceId())
              .isEqualTo("https://example.org/device-id");
          // the starter's defaults are still bound alongside the application's own properties
          assertThat(properties.codings().ask().getSystem())
              .isEqualTo("http://fhir.de/CodeSystem/ask");
        });
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "fhir.systems.identifiers.device-id",
        "fhir.systems.full-url-base",
        "fhir.source-system-value-template",
      })
  void bind_withBlankProperty_shouldFailToStart(String property) {
    contextRunner
        .withPropertyValues(property + "=")
        .run(MedRezepteToFhirPropertiesValidationTest::assertFailedValidation);
  }

  @Test
  void bind_withoutIdentifiers_shouldFailToStart() {
    new ApplicationContextRunner()
        .withUserConfiguration(PropertiesConfiguration.class)
        .withPropertyValues(
            "fhir.systems.full-url-base=https://example.org/fhir",
            "fhir.source-system-value-template=urn:example:%s;%s")
        .run(MedRezepteToFhirPropertiesValidationTest::assertFailedValidation);
  }

  private static void assertFailedValidation(AssertableApplicationContext context) {
    assertThat(context).hasFailed();
    assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(BindValidationException.class);
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(MedRezepteToFhirProperties.class)
  static class PropertiesConfiguration {}
}
