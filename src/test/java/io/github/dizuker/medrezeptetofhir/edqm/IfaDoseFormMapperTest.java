package io.github.dizuker.medrezeptetofhir.edqm;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.dizuker.medrezeptetofhir.kbv.KbvDarreichungsform.CodeSystems.KbvCsSfhirKbvDarreichungsform;
import java.util.Arrays;
import org.hl7.fhir.r4.model.Coding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class IfaDoseFormMapperTest {

  @ParameterizedTest
  @CsvSource({
    // both mean "Retard-Kapseln"; RKA was once mapped to "Rectal capsule"
    "REK, 10215000",
    "RKA, 10215000",
    // Lutschpastillen are pastilles, not "Oral gum"
    "LUP, 10323000",
    // Bonbons are hard lozenges, not soft pastilles
    "BON, 10321000",
  })
  void lookup_withMappedDoseForm_shouldReturnEdqmCode(
      KbvCsSfhirKbvDarreichungsform doseForm, String expectedEdqmCode) {
    assertThat(IfaDoseFormMapper.lookup(doseForm)).map(Coding::getCode).contains(expectedEdqmCode);
  }

  // Medication.form takes a dose form. EDQM codes starting with 15 are units of presentation, 20
  // routes of administration and 30 containers, so none of them may be a mapping target. An IFA
  // code naming only a container (e.g. DFL "Durchstechflaschen") has no EDQM dose form.
  @Test
  void lookup_shouldOnlyReturnEdqmDoseForms() {
    var nonDoseFormMappings =
        Arrays.stream(KbvCsSfhirKbvDarreichungsform.values())
            .flatMap(
                doseForm ->
                    IfaDoseFormMapper.lookup(doseForm).stream()
                        .map(Coding::getCode)
                        .filter(code -> code.matches("(15|20|30).*"))
                        .map(code -> doseForm.name() + " -> " + code))
            .toList();

    assertThat(nonDoseFormMappings).isEmpty();
  }

  // these IFA codes don't determine an EDQM dose form: Pflaster and Verband may well be plain,
  // non-medicated medical devices, and Emulsion may be oral or cutaneous
  @ParameterizedTest
  @EnumSource(
      value = KbvCsSfhirKbvDarreichungsform.class,
      names = {"PFL", "VER", "EMU"})
  void lookup_withAmbiguousDoseForm_shouldReturnEmpty(KbvCsSfhirKbvDarreichungsform doseForm) {
    assertThat(IfaDoseFormMapper.lookup(doseForm)).isEmpty();
  }
}
