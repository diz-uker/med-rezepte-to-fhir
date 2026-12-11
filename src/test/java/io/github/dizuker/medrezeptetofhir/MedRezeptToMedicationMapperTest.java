package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.Medication.MedicationIngredientComponent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.support.JacksonMapperUtils;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(TestChannelBinderConfiguration.class)
class MedRezeptToMedicationMapperTest {
  // same mapper the JacksonJsonDeserializer uses in production
  private static final JsonMapper MAPPER = JacksonMapperUtils.enhancedJsonMapper();

  @Autowired private MedRezeptToMedicationMapper sut;

  @Test
  void map_withNullListElements_shouldSkipThem() {
    var rezept =
        parse(
            """
            {"PZN": "08806317", "ATC_CODES": [null, "J01MA12"], "INGREDIENTS": [null]}
            """);

    var medication = sut.map(rezept).orElseThrow();

    assertThat(medication.getIngredient()).isEmpty();
    assertThat(medication.getCode().getCoding())
        .extracting(Coding::getCode)
        .containsExactly("08806317", "J01MA12");
  }

  @Test
  void map_withIngredientWithoutNameAndAsk_shouldSkipIt() {
    var rezept =
        parse(
            """
            {
              "PZN": "08806317",
              "INGREDIENTS": [
                {"name": null, "ask": null},
                {"name": "Levofloxacin", "ask": null},
                {"name": null, "ask": "27048"}
              ]
            }
            """);

    var medication = sut.map(rezept).orElseThrow();

    assertThat(medication.getIngredient())
        .extracting(MedicationIngredientComponent::getItemCodeableConcept)
        .extracting(CodeableConcept::getText, c -> c.getCodingFirstRep().getCode())
        .containsExactly(tuple("Levofloxacin", null), tuple(null, "27048"));
  }

  @Test
  void map_withUppercaseIngredientKeys_shouldReadThem() {
    var rezept =
        parse(
            """
            {"PZN": "08806317", "INGREDIENTS": [{"NAME": "Levofloxacin", "ASK": "27048"}]}
            """);

    var medication = sut.map(rezept).orElseThrow();

    assertThat(medication.getIngredient())
        .extracting(MedicationIngredientComponent::getItemCodeableConcept)
        .extracting(CodeableConcept::getText, c -> c.getCodingFirstRep().getCode())
        .containsExactly(tuple("Levofloxacin", "27048"));
  }

  private static MedRezept parse(String json) {
    return MAPPER.readValue(json, MedRezept.class);
  }
}
