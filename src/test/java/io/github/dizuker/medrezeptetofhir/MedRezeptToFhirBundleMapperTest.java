package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;

import ca.uhn.fhir.context.FhirContext;
import org.approvaltests.Approvals;
import org.approvaltests.core.Scrubber;
import org.approvaltests.scrubbers.RegExScrubber;
import org.approvaltests.scrubbers.Scrubbers;
import org.hl7.fhir.r4.model.Bundle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestChannelBinderConfiguration.class)
class MedRezeptToFhirBundleMapperTest {
  private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();
  // Options#withScrubber replaces any previously set scrubber, so all of them are combined here
  private static final Scrubber SCRUBBER =
      Scrubbers.scrubAll(
          // removes the version from versioned profile URLs, both pre-releases like
          // "|2027.0.0-ballot" and releases like "|2026.0.1"
          new RegExScrubber("\\|[0-9]+\\.[0-9]+\\.[0-9]+[^\"]*(?=\")", ""),
          new RegExScrubber(
              "\"occurredDateTime\": \"(.*)\"", "\"occurredDateTime\": \"2000-01-01T11:11:11Z\""),
          new RegExScrubber("\"recorded\": \"(.*)\"", "\"recorded\": \"2000-01-01T11:11:11Z\""));

  @Autowired private MedRezeptToFhirBundleMapper sut;

  @ParameterizedTest
  @ValueSource(
      strings = {
        "rezept-1.json",
        "rezept-2.json",
        "rezept-3.json",
        "rezept-4.json",
        "rezept-5.json",
        "rezept-6.json",
        "rezept-7.json",
        "rezept-8.json",
        "rezept-9.json",
        "rezept-10.json",
        "rezept-11.json",
        "rezept-null.json",
      })
  void map_withGivenMedRezeptRecord_shouldCreateExpectedFhirBundle(String sourceFile) {
    var mapped = sut.map(Fixtures.load(sourceFile)).orElseThrow();

    verifySnapshot(mapped.dataBundle(), sourceFile, ".data.fhir.json");
    verifySnapshot(mapped.provenanceBundle(), sourceFile, ".provenance.fhir.json");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "rezept-no-usable-text.json",
        "rezept-no-patient-id.json",
      })
  void map_withIncompleteRecord_shouldSkipMapping(String sourceFile) {
    var mapped = sut.map(Fixtures.load(sourceFile));

    assertThat(mapped).isEmpty();
  }

  private static void verifySnapshot(Bundle bundle, String sourceFile, String extension) {
    Approvals.verify(
        FHIR_CONTEXT.newJsonParser().setPrettyPrint(true).encodeResourceToString(bundle),
        Approvals.NAMES
            .withParameters(sourceFile)
            .withScrubber(SCRUBBER)
            .forFile()
            .withExtension(extension));
  }
}
