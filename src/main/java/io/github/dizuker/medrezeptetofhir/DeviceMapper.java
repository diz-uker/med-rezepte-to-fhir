package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.tofhir.IdUtils;
import java.util.Objects;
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
  // built once, since it only depends on configuration and the app version
  private final Device device;

  public DeviceMapper(MedRezepteToFhirProperties fhirProperties, BuildProperties buildProperties) {
    var appVersion =
        Objects.requireNonNull(
            buildProperties.getVersion(), "build-info.properties is missing the build.version");
    this.device = createDevice(fhirProperties, appVersion);
  }

  /** Returns a fresh copy of this application's Device, since HAPI resources are mutable. */
  public Device map() {
    return device.copy();
  }

  private static Device createDevice(MedRezepteToFhirProperties fhirProperties, String appVersion) {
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
