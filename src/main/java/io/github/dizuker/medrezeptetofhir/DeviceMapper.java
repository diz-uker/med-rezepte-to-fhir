package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.tofhir.IdUtils;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.ContactPoint.ContactPointSystem;
import org.hl7.fhir.r4.model.Device;
import org.hl7.fhir.r4.model.Device.DeviceNameType;
import org.hl7.fhir.r4.model.Device.FHIRDeviceStatus;
import org.hl7.fhir.r4.model.Identifier;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;

@Service
public class DeviceMapper {
  private final MedRezepteToFhirProperties fhirProperties;
  private final String appVersion;

  public DeviceMapper(MedRezepteToFhirProperties fhirProperties, BuildProperties buildProperties) {
    this.fhirProperties = fhirProperties;
    this.appVersion = buildProperties.getVersion();
  }

  public Device map() {
    var device = new Device();
    var identifier =
        new Identifier()
            .setSystem(fhirProperties.systems().identifiers().deviceId())
            .setValue("med-rezepte-to-fhir-v" + appVersion);
    device.addIdentifier(identifier);
    device.setId(IdUtils.fromIdentifier(identifier));
    device.setStatus(FHIRDeviceStatus.ACTIVE);
    device.setManufacturer("https://github.com/diz-uker");
    device.addDeviceName().setName("Med Rezepte to FHIR").setType(DeviceNameType.USERFRIENDLYNAME);
    device.setType(
        new CodeableConcept(
            fhirProperties
                .codings()
                .snomed()
                .setCode("706689003")
                .setDisplay("Application program software (physical object)")));

    device.addVersion().setValue(appVersion);
    device
        .addContact()
        .setSystem(ContactPointSystem.URL)
        .setValue("https://github.com/diz-uker/med-rezepte-to-fhir/issues");

    return device;
  }
}
