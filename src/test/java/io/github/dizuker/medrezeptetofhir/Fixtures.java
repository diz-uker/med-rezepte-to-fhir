package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.springframework.kafka.support.JacksonMapperUtils;
import tools.jackson.databind.json.JsonMapper;

/** Loads the Rezept records in {@code src/test/resources/fixtures}. */
final class Fixtures {
  // same mapper the JacksonJsonDeserializer uses in production
  private static final JsonMapper MAPPER = JacksonMapperUtils.enhancedJsonMapper();

  private Fixtures() {}

  static String read(String fileName) {
    try (var stream =
        Objects.requireNonNull(
            Fixtures.class.getClassLoader().getResourceAsStream("fixtures/" + fileName),
            "fixture not found: " + fileName)) {
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static MedRezept load(String fileName) {
    return MAPPER.readValue(read(fileName), MedRezept.class);
  }
}
