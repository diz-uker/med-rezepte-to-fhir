package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.tofhir.config.ToFhirProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Extends the to-fhir starter's {@link ToFhirProperties} with this application's own systems, while
 * still binding from the shared {@code fhir} prefix. Codings come from the starter as is.
 *
 * <p>This class and {@link Systems} extend the starter's mutable classes, so they are JavaBeans:
 * getters use Lombok's fluent (no-"get"-prefix) style to match {@link ToFhirProperties}'
 * convention; setters stay hand-written with the standard "set" prefix, since Spring's
 * {@code @ConfigurationProperties} binder doesn't recognize fluent (no-prefix) setters. The types
 * that don't extend the starter's are records, bound via their constructor.
 *
 * <p>The properties are validated at startup, so a missing or blank system fails the application
 * start instead of every mapped record.
 */
@Getter
@Accessors(fluent = true)
@ConfigurationProperties(prefix = "fhir")
@Validated
// fields are set by Spring's property binder, and validated to be non-blank
@SuppressWarnings("NullAway.Init")
public class MedRezepteToFhirProperties extends ToFhirProperties {
  @Valid private Systems systems = new Systems();
  @NotBlank private String sourceSystemValueTemplate;
  private Meta meta = new Meta(null);

  /** Used by Spring Boot for property binding. */
  public void setSystems(Systems systems) {
    this.systems = systems;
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
  // fields are set by Spring's property binder, and validated to be non-blank
  @SuppressWarnings("NullAway.Init")
  public static class Systems extends ToFhirProperties.Systems {
    @Valid @NotNull private Identifiers identifiers;
    @NotBlank private String fullUrlBase;

    /** Used by Spring Boot for property binding. */
    public void setIdentifiers(Identifiers identifiers) {
      this.identifiers = identifiers;
    }

    /** Used by Spring Boot for property binding. */
    public void setFullUrlBase(String fullUrlBase) {
      this.fullUrlBase = fullUrlBase;
    }
  }

  /** Application-specific identifier systems. */
  public record Identifiers(
      @NotBlank String patientId,
      @NotBlank String encounterId,
      @NotBlank String rezeptMedicationRequestId,
      @NotBlank String rezeptMedicationId,
      @NotBlank String rezeptMedicationTextId,
      @NotBlank String deviceId,
      @NotBlank String sourceSystem) {}
}
