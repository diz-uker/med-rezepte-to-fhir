package io.github.dizuker.medrezeptetofhir;

import com.github.slugify.Slugify;
import de.medizininformatikinitiative.kerndatensatz.medikation.Medikation;
import io.github.dizuker.medrezeptetofhir.edqm.IfaDoseFormMapper;
import io.github.dizuker.medrezeptetofhir.kbv.KbvDarreichungsform.CodeSystems.KbvCsSfhirKbvDarreichungsform;
import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import io.github.dizuker.medrezeptetofhir.models.MedRezept.Ingredient;
import io.github.dizuker.tofhir.FhirExtensions.DataAbsentReason;
import io.github.dizuker.tofhir.IdUtils;
import java.util.Locale;
import java.util.Optional;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Medication;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class MedRezeptToMedicationMapper {
  private static final Logger LOG = LoggerFactory.getLogger(MedRezeptToMedicationMapper.class);
  private static final Slugify SLUGIFIER =
      Slugify.builder().lowerCase(true).locale(Locale.GERMAN).build();

  private final MedRezepteToFhirProperties fhirProperties;

  public MedRezeptToMedicationMapper(MedRezepteToFhirProperties fhirProperties) {
    this.fhirProperties = fhirProperties;
  }

  /**
   * Maps the given Rezept to a Medication.
   *
   * @return the Medication, or empty if the Rezept has neither a PZN nor a Verschreibung text from
   *     which a usable identifier could be derived, e.g., if the text is just "...".
   */
  public Optional<Medication> map(MedRezept rezept) {
    var pzn = rezept.pzn();
    // texts like "..." contain nothing that survives slugification
    var verschreibungSlug = SLUGIFIER.slugify(rezept.verschreibung());

    // PZN- and text-based identifiers use separate systems so that a Verschreibung text which
    // happens to slugify to a PZN can't collide with the Medication of that PZN.
    var identifiers = fhirProperties.systems().identifiers();
    Identifier identifier;
    if (StringUtils.hasText(pzn)) {
      identifier = new Identifier().setSystem(identifiers.rezeptMedicationId()).setValue(pzn);
    } else if (StringUtils.hasText(verschreibungSlug)) {
      identifier =
          new Identifier()
              .setSystem(identifiers.rezeptMedicationTextId())
              .setValue(verschreibungSlug);
    } else {
      LOG.warn("Neither PZN nor a usable Verschreibung text is set, cannot create medication.");
      return Optional.empty();
    }

    var medication = new Medication();
    medication.addIdentifier(identifier);
    medication.setId(IdUtils.fromIdentifier(identifier));
    medication.getMeta().addProfile(Medikation.Profiles.miiPrMedikationMedication());
    medication.setCode(mapCode(rezept));
    // Medication.ingredient is optional in the MII profile, so a Rezept without ingredients maps to
    // a Medication without any, instead of one with a data-absent-reason placeholder.
    // An ingredient with neither a name nor an ASK code carries no information, and its as-text
    // data-absent-reason would claim a text that isn't there, so it is skipped.
    rezept.ingredients().stream()
        .filter(i -> StringUtils.hasText(i.name()) || StringUtils.hasText(i.ask()))
        .forEach(i -> medication.addIngredient().setItem(mapIngredient(i)));
    mapForm(rezept.ifaPharmFormCode()).ifPresent(medication::setForm);
    return Optional.of(medication);
  }

  private CodeableConcept mapCode(MedRezept rezept) {
    var code = new CodeableConcept();
    var pzn = rezept.pzn();
    if (StringUtils.hasText(pzn)) {
      var pznCoding = fhirProperties.codings().pzn().setCode(pzn);
      if (StringUtils.hasText(rezept.packageName())) {
        pznCoding.setDisplay(rezept.packageName());
        code.setText(rezept.packageName());
      }
      code.addCoding(pznCoding);
    } else {
      // The Verschreibung text is specific to a single prescription, so it is only used as the
      // text of Medications identified by it, not of those identified by their PZN, which are
      // shared by all prescriptions of that PZN. The prescription's own text is kept as the
      // display of the MedicationRequest's medication reference instead.
      code.setText(rezept.verschreibung());
    }

    rezept.atcCodes().forEach(atc -> code.addCoding(fhirProperties.codings().atc().setCode(atc)));
    return code;
  }

  private CodeableConcept mapIngredient(Ingredient ingredient) {
    var coding = fhirProperties.codings().ask();
    if (StringUtils.hasText(ingredient.ask())) {
      coding.setCode(ingredient.ask());
    } else {
      coding.getCodeElement().addExtension(DataAbsentReason.asText());
    }
    return new CodeableConcept(coding).setText(ingredient.name());
  }

  private Optional<CodeableConcept> mapForm(@Nullable String ifaCode) {
    if (!StringUtils.hasText(ifaCode)) {
      return Optional.empty();
    }

    // IFA codes are the codes of the KBV Darreichungsform CodeSystem, which the EDQM mapping is
    // keyed by, so a code unknown to KBV can't have an EDQM mapping either.
    var doseForm = KbvCsSfhirKbvDarreichungsform.fromValue(ifaCode);
    if (doseForm.isEmpty()) {
      LOG.warn("IFA code {} not found in KBV Darreichungsform", ifaCode);
      // without a known code, the raw IFA code is the only text there is
      return Optional.of(new CodeableConcept().setText(ifaCode));
    }

    var kbvCoding = doseForm.get().coding();
    // the text is the human-readable dose form, e.g. "Filmtabletten" rather than "FTA"
    var form = new CodeableConcept().setText(kbvCoding.getDisplay());
    IfaDoseFormMapper.lookup(doseForm.get())
        .ifPresentOrElse(
            form::addCoding, () -> LOG.warn("IFA code {} not found in EDQM mapping", ifaCode));
    form.addCoding(kbvCoding);
    return Optional.of(form);
  }
}
