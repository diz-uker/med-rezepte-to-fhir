package io.github.dizuker.medrezeptetofhir.models;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * A prescription (Rezept) position as delivered by the DWH. Every scalar field may be absent; the
 * two lists are empty rather than null when absent.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonFormat(with = JsonFormat.Feature.ACCEPT_CASE_INSENSITIVE_PROPERTIES)
@JsonNaming(PropertyNamingStrategies.UpperSnakeCaseStrategy.class)
public record MedRezept(
    @Nullable String rezeptId,
    @Nullable String rezeptQuelle,
    @Nullable String fallId,
    @Nullable String patientId,
    @JsonFormat(without = JsonFormat.Feature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS)
        @Nullable Instant rezeptDatum,
    @Nullable String privatFlag,
    @Nullable String verschreibung,
    @Nullable String signatur,
    @Nullable String rezeptPos,
    @Nullable String pzn,
    @Nullable String packageName,
    @Nullable String ifaPharmFormCode,
    @Nullable String amountText,
    @Nullable Double amount,
    @Nullable Double factor1,
    @Nullable Double factor2,
    @Nullable String packageUnitCode,
    @JsonSetter(nulls = Nulls.AS_EMPTY) List<String> atcCodes,
    @JsonSetter(nulls = Nulls.AS_EMPTY) List<Ingredient> ingredients) {
  public record Ingredient(@Nullable String name, @Nullable String ask) {}
}
