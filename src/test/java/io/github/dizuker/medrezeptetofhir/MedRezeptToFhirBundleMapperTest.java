package io.github.dizuker.medrezeptetofhir;

import ca.uhn.fhir.context.FhirContext;
import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import java.io.IOException;
import org.approvaltests.Approvals;
import org.approvaltests.core.Scrubber;
import org.approvaltests.scrubbers.RegExScrubber;
import org.approvaltests.scrubbers.Scrubbers;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.support.JacksonMapperUtils;

@SpringBootTest
@Import(TestChannelBinderConfiguration.class)
class MedRezeptToFhirBundleMapperTest {
  private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();
  protected static final Scrubber PROFILE_VERSION_SCRUBBER =
      new RegExScrubber("\\|[0-9]+\\.[0-9]+\\.[0-9]+-[^\"]+(?=\")", "");
  public static final Scrubber FHIR_DATE_TIME_SCRUBBER =
      Scrubbers.scrubAll(
          new RegExScrubber(
              "\"occurredDateTime\": \"(.*)\"", "\"occurredDateTime\": \"2000-01-01T11:11:11Z\""),
          new RegExScrubber("\"recorded\": \"(.*)\"", "\"recorded\": \"2000-01-01T11:11:11Z\""));
  @Autowired private MedRezeptToFhirBundleMapper sut;

  @ParameterizedTest
  @CsvSource({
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
  void map_withGivenMedRezeptRecord_shouldCreateExpectedFhirBundle(String sourceFile)
      throws IOException {
    final var recordStream = this.getClass().getClassLoader().getResource("fixtures/" + sourceFile);
    // same mapper the JacksonJsonDeserializer uses in production
    var mapper = JacksonMapperUtils.enhancedJsonMapper();
    final var rezept = mapper.readValue(recordStream.openStream(), MedRezept.class);

    var mapped = sut.map(rezept).orElseThrow();

    var fhirParser = FHIR_CONTEXT.newJsonParser().setPrettyPrint(true);
    Approvals.verify(
        fhirParser.encodeResourceToString(mapped.dataBundle()),
        Approvals.NAMES
            .withParameters(sourceFile)
            .withScrubber(Scrubbers.scrubAll(FHIR_DATE_TIME_SCRUBBER, PROFILE_VERSION_SCRUBBER))
            .forFile()
            .withExtension(".data.fhir.json"));

    Approvals.verify(
        fhirParser.encodeResourceToString(mapped.provenanceBundle()),
        Approvals.NAMES
            .withParameters(sourceFile)
            // a second withScrubber call would replace the first one instead of adding to it
            .withScrubber(Scrubbers.scrubAll(FHIR_DATE_TIME_SCRUBBER, PROFILE_VERSION_SCRUBBER))
            .forFile()
            .withExtension(".provenance.fhir.json"));
  }

  @ParameterizedTest
  @CsvSource({
    "rezept-no-usable-text.json",
    "rezept-no-patient-id.json",
  })
  void map_withIncompleteRecord_shouldSkipMapping(String sourceFile) throws IOException {
    final var recordStream = this.getClass().getClassLoader().getResource("fixtures/" + sourceFile);
    // same mapper the JacksonJsonDeserializer uses in production
    var mapper = JacksonMapperUtils.enhancedJsonMapper();
    final var rezept = mapper.readValue(recordStream.openStream(), MedRezept.class);

    var mapped = sut.map(rezept);

    Assertions.assertThat(mapped).isEmpty();
  }
}
