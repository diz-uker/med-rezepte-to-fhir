package io.github.dizuker.medrezeptetofhir;

import com.github.slugify.Slugify;
import de.medizininformatikinitiative.kerndatensatz.medikation.Medikation;
import io.github.dizuker.medrezeptetofhir.edqm.IfaDoseFormMapper;
import io.github.dizuker.medrezeptetofhir.kbv.KbvDarreichungsform;
import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import io.github.dizuker.tofhir.FhirExtensions.DataAbsentReason;
import io.github.dizuker.tofhir.IdUtils;
import java.util.Locale;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Medication;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MedRezeptToMedicationMapper {
  private static final Logger LOG = LoggerFactory.getLogger(MedRezeptToMedicationMapper.class);
  private static final Slugify slugifier =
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
    var hasPzn = StringUtils.isNotBlank(rezept.pzn());
    // texts like "..." contain nothing that survives slugification
    var verschreibungSlug = slugifier.slugify(rezept.verschreibung());
    var hasUsableVerschreibung = StringUtils.isNotBlank(verschreibungSlug);

    if (!hasPzn && !hasUsableVerschreibung) {
      LOG.warn("Neither PZN nor a usable Verschreibung text is set, cannot create medication.");
      return Optional.empty();
    }

    var medication = new Medication();
    // PZN- and text-based identifiers use separate systems so that a Verschreibung text which
    // happens to slugify to a PZN can't collide with the Medication of that PZN.
    var identifiers = fhirProperties.systems().identifiers();
    var medicationIdentifier =
        hasPzn
            ? new Identifier().setSystem(identifiers.rezeptMedicationId()).setValue(rezept.pzn())
            : new Identifier()
                .setSystem(identifiers.rezeptMedicationTextId())
                .setValue(verschreibungSlug);

    medication.addIdentifier(medicationIdentifier);
    medication.setId(IdUtils.fromIdentifier(medicationIdentifier));
    medication.getMeta().addProfile(Medikation.Profiles.miiPrMedikationMedication());
    var code = new CodeableConcept();
    // The Verschreibung text is specific to a single prescription. It is only used as the text of
    // Medications identified by it, not of those identified by their PZN, which are shared by all
    // prescriptions of that PZN. The prescription's own text is kept as the display of the
    // MedicationRequest's medication reference instead.
    if (!hasPzn) {
      code.setText(rezept.verschreibung());
    }

    if (hasPzn) {
      var pznCoding = fhirProperties.codings().pzn().setCode(rezept.pzn());
      if (StringUtils.isNotBlank(rezept.packageName())) {
        pznCoding.setDisplay(rezept.packageName());
        code.setText(rezept.packageName());
      }
      code.addCoding(pznCoding);
    } else {
      LOG.warn("PZN is blank, not adding PZN coding to medication code.");
    }

    // usually this is only filled if the PZN is also filled,
    // so we could move it to the check above. But this reduces
    // nesting a bit.
    if (!rezept.atcCodes().isEmpty()) {
      for (var atcCode : rezept.atcCodes()) {
        var atcCoding = fhirProperties.codings().atc().setCode(atcCode);
        code.addCoding(atcCoding);
      }
    }

    medication.setCode(code);

    if (!rezept.ingredients().isEmpty()) {
      for (var ingredient : rezept.ingredients()) {
        var ingredientConcept = new CodeableConcept().setText(ingredient.name());
        var coding = fhirProperties.codings().ask();

        if (StringUtils.isNotBlank(ingredient.ask())) {
          coding.setCode(ingredient.ask());
        } else {
          coding.getCodeElement().addExtension(DataAbsentReason.asText());
        }

        ingredientConcept.addCoding(coding);
        medication.addIngredient().setItem(ingredientConcept);
      }
    } else {
      var ingredient = new CodeableConcept();
      ingredient.addCoding().addExtension(DataAbsentReason.askedUnknown());
      medication.addIngredient().setItem(ingredient);
    }

    if (StringUtils.isNotBlank(rezept.ifaPharmFormCode())) {
      var formConcept = new CodeableConcept().setText(rezept.ifaPharmFormCode());

      IfaDoseFormMapper.lookup(rezept.ifaPharmFormCode())
          .ifPresentOrElse(
              formConcept::addCoding,
              () -> LOG.warn("IFA code {} not found in EDQM mapping", rezept.ifaPharmFormCode()));
      KbvDarreichungsform.CodeSystems.KbvCsSfhirKbvDarreichungsform.fromValue(
              rezept.ifaPharmFormCode())
          .map(c -> c.coding())
          .ifPresentOrElse(
              formConcept::addCoding,
              () -> LOG.warn("IFA code {} not found in KBV mapping", rezept.ifaPharmFormCode()));

      medication.setForm(formConcept);
    }

    return Optional.of(medication);
  }
}
