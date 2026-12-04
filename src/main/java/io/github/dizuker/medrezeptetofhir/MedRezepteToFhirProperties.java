package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.tofhir.config.FhirProperties;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.hl7.fhir.r4.model.Coding;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Extends the to-fhir starter's {@link FhirProperties} with this application's own systems and
 * codings, while still binding from the shared {@code fhir} prefix.
 *
 * <p>This class and {@link Systems}/{@link Codings} extend the starter's mutable classes, so they
 * are JavaBeans: getters use Lombok's fluent (no-"get"-prefix) style to match {@link
 * FhirProperties}' convention; setters stay hand-written with the standard "set" prefix, since
 * Spring's {@code @ConfigurationProperties} binder doesn't recognize fluent (no-prefix) setters.
 * The types that don't extend the starter's are records, bound via their constructor.
 */
@Getter
@Accessors(fluent = true)
@ConfigurationProperties(prefix = "fhir")
@SuppressWarnings("NullAway.Init") // fields are set by Spring's property binder
public class MedRezepteToFhirProperties extends FhirProperties {
  private Systems systems = new Systems();
  private Codings codings = new Codings();
  private String sourceSystemValueTemplate;
  private Meta meta = new Meta(null);

  /** Used by Spring Boot for property binding. */
  public void setSystems(Systems systems) {
    this.systems = systems;
  }

  /** Used by Spring Boot for property binding. */
  public void setCodings(Codings codings) {
    this.codings = codings;
  }

  /** Used by Spring Boot for property binding. */
  public void setSourceSystemValueTemplate(String sourceSystemValueTemplate) {
    this.sourceSystemValueTemplate = sourceSystemValueTemplate;
  }

  /** Used by Spring Boot for property binding. */
  public void setMeta(Meta meta) {
    this.meta = meta;
  }

  /**
   * Values set on the {@code meta} element of each created resource.
   *
   * @param source the {@code meta.source} to set, or blank to not set any
   */
  public record Meta(@Nullable String source) {}

  /** Application-specific FHIR systems, extending the to-fhir starter's defaults. */
  @Getter
  @Accessors(fluent = true)
  @SuppressWarnings("NullAway.Init") // fields are set by Spring's property binder
  public static class Systems extends FhirProperties.Systems {
    private Identifiers identifiers;
    private String medicationrequestCategory;
    private String identifierType;
    private String fullUrlBase;

    /** Used by Spring Boot for property binding. */
    public void setIdentifiers(Identifiers identifiers) {
      this.identifiers = identifiers;
    }

    /** Used by Spring Boot for property binding. */
    public void setMedicationrequestCategory(String medicationrequestCategory) {
      this.medicationrequestCategory = medicationrequestCategory;
    }

    /** Used by Spring Boot for property binding. */
    public void setIdentifierType(String identifierType) {
      this.identifierType = identifierType;
    }

    /** Used by Spring Boot for property binding. */
    public void setFullUrlBase(String fullUrlBase) {
      this.fullUrlBase = fullUrlBase;
    }
  }

  /** Application-specific identifier systems. */
  public record Identifiers(
      String patientId,
      String encounterId,
      String rezeptMedicationRequestId,
      String rezeptMedicationId,
      String rezeptMedicationTextId,
      String deviceId,
      String sourceSystem) {}

  /** Application-specific FHIR codings, extending the to-fhir starter's defaults. */
  @Getter
  @Accessors(fluent = true)
  public static class Codings extends FhirProperties.Codings {
    @Getter(AccessLevel.NONE)
    private Coding ask = new Coding();

    /** Returns a fresh copy of the ASK coding. */
    public Coding ask() {
      // return a fresh copy, otherwise the original instance will be modified
      return ask.copy();
    }

    /** Used by Spring Boot for property binding. */
    public void setAsk(Coding ask) {
      this.ask = ask;
    }
  }
}
