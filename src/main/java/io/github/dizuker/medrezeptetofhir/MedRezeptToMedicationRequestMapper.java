package io.github.dizuker.medrezeptetofhir;

import de.medizininformatikinitiative.kerndatensatz.medikation.Medikation;
import hl7.terminology.r4.Terminology.CodeSystems.IdentifierType;
import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import io.github.dizuker.tofhir.FhirExtensions.DataAbsentReason;
import io.github.dizuker.tofhir.IdUtils;
import io.github.dizuker.tofhir.ReferenceUtils;
import java.time.ZoneId;
import java.util.Locale;
import org.hl7.fhir.r4.model.BooleanType;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.DateTimeType;
import org.hl7.fhir.r4.model.Dosage;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.MedicationRequest;
import org.hl7.fhir.r4.model.MedicationRequest.MedicationRequestIntent;
import org.hl7.fhir.r4.model.MedicationRequest.MedicationRequestStatus;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Range;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.ResourceType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class MedRezeptToMedicationRequestMapper {
  private static final Logger LOG =
      LoggerFactory.getLogger(MedRezeptToMedicationRequestMapper.class);
  private static final ZoneId REZEPT_DATUM_ZONE = ZoneId.of("Europe/Berlin");

  private final MedRezepteToFhirProperties fhirProperties;

  public MedRezeptToMedicationRequestMapper(MedRezepteToFhirProperties properties) {
    this.fhirProperties = properties;
  }

  public MedicationRequest map(MedRezept rezept, Reference medicationReference) {
    var identifiers = fhirProperties.systems().identifiers();
    var request = new MedicationRequest();

    var identifier =
        new Identifier()
            .setSystem(identifiers.rezeptMedicationRequestId())
            .setValue(mapIdentifierValue(rezept));
    request.addIdentifier(identifier);
    request.setId(IdUtils.fromIdentifier(identifier));
    request.getMeta().addProfile(Medikation.Profiles.miiPrMedikationMedicationRequest());

    request.setStatus(MedicationRequestStatus.UNKNOWN);
    request.setIntent(MedicationRequestIntent.ORDER);
    request.setReported(new BooleanType(false));
    // no category: whether a Rezept is an outpatient or a discharge prescription can't be
    // reliably derived from the source data

    var patientIdentifier =
        new Identifier()
            .setSystem(identifiers.patientId())
            .setValue(rezept.patientId())
            .setType(new CodeableConcept(IdentifierType.MR.coding()));
    var patientReference =
        ReferenceUtils.createReferenceTo(patientIdentifier, ResourceType.Patient)
            .setIdentifier(patientIdentifier);
    request.setSubject(patientReference);

    var rezeptDatum = rezept.rezeptDatum();
    if (rezeptDatum != null) {
      // a date-only value already has day precision
      var authoredOn = rezeptDatum.atZone(REZEPT_DATUM_ZONE).toLocalDate();
      request.setAuthoredOnElement(new DateTimeType(authoredOn.toString()));
    } else {
      LOG.warn("Rezept Datum is unset");
    }

    if (StringUtils.hasText(rezept.signatur())) {
      request.addDosageInstruction(mapDosage(rezept.signatur()));
    }

    if (!StringUtils.hasText(rezept.fallId())) {
      LOG.warn("Fall ID is unset, not setting encounter reference.");
    } else {
      var encounterIdentifier =
          new Identifier()
              .setSystem(identifiers.encounterId())
              .setValue(rezept.fallId())
              .setType(new CodeableConcept(IdentifierType.VN.coding()));
      var encounterReference =
          ReferenceUtils.createReferenceTo(encounterIdentifier, ResourceType.Encounter)
              .setIdentifier(encounterIdentifier);
      request.setEncounter(encounterReference);
    }

    request.setMedication(medicationReference);
    return request;
  }

  private static Dosage mapDosage(String signatur) {
    var dosage = new Dosage().setText(signatur);
    var timesOfDay = SignaturParser.parseTimesOfDay(signatur);
    if (timesOfDay.isEmpty()) {
      return dosage;
    }

    // only the times of day: no frequency or period, since the text may limit the days
    timesOfDay.forEach(dosage.getTiming().getRepeat()::addWhen);

    // the profile requires a dose with a unit whenever there is a timing, but it's only in the
    // text.
    // It is a range, since the unit of a doseQuantity has a required binding, which the Firely
    // validator doesn't allow to be absent.
    var dose = new Quantity();
    dose.getValueElement().addExtension(DataAbsentReason.asText());
    dose.getSystemElement().addExtension(DataAbsentReason.asText());
    dose.getCodeElement().addExtension(DataAbsentReason.asText());
    dosage.addDoseAndRate().setDose(new Range().setLow(dose));
    return dosage;
  }

  /**
   * Rezept IDs are only unique within their source system, so its Quelle, if set, prefixes the
   * identifier value. It is lower-cased, so that e.g. "ACM" and "acm" don't make different
   * identifiers.
   */
  private static String mapIdentifierValue(MedRezept rezept) {
    var idAndPos = rezept.rezeptId() + "-" + rezept.rezeptPos();
    var quelle = rezept.rezeptQuelle();
    if (!StringUtils.hasText(quelle)) {
      LOG.warn("Rezept Quelle is unset, not prefixing the identifier with it.");
      return idAndPos;
    }
    return quelle.toLowerCase(Locale.ROOT) + "-" + idAndPos;
  }
}
