package io.github.dizuker.medrezeptetofhir.codegen;

import io.github.dizuker.igcodegen.IgPackageModel;
import io.github.dizuker.igcodegen.IgPackageScanner;
import io.github.dizuker.igcodegen.JavaConstantsGenerator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Regenerates Java constant classes from local FHIR CodeSystem JSON files in {@code
 * src/codegen/resources}. These are one-off local files, not restorable FHIR IG packages, so they
 * are scanned directly with {@link IgPackageScanner} instead of going through ig-codegen's
 * package.json-driven {@code IgCodegen} entry point. Run via the {@code generateConstants} Gradle
 * task; review the diff and commit.
 */
public final class GenerateConstants {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private GenerateConstants() {}

  public static void main(String[] args) throws IOException {
    Path resourcesDir = Path.of(args[0]);
    Path outputDir = Path.of(args[1]);

    IgPackageScanner scanner = new IgPackageScanner(MAPPER);

    generate(
        scanner,
        resourcesDir.resolve("edqm"),
        "io.github.dizuker.medrezeptetofhir.edqm",
        "EdqmStandardTerms",
        outputDir);
    generate(
        scanner,
        resourcesDir.resolve("kbv"),
        "io.github.dizuker.medrezeptetofhir.kbv",
        "KbvDarreichungsform",
        outputDir);
  }

  /**
   * Generates the constants class for the single CodeSystem JSON file in {@code codeSystemDir},
   * labelled with that CodeSystem's own {@code id} and {@code version}.
   */
  private static void generate(
      IgPackageScanner scanner,
      Path codeSystemDir,
      String packageName,
      String className,
      Path outputDir)
      throws IOException {
    JsonNode codeSystem = MAPPER.readTree(singleJsonFile(codeSystemDir).toFile());
    IgPackageModel model =
        scanner.scan(
            codeSystemDir,
            codeSystem.required("id").asString(),
            codeSystem.required("version").asString());
    Path generated = JavaConstantsGenerator.writeTo(model, packageName, className, outputDir);
    System.out.println("Generated " + generated);
  }

  private static Path singleJsonFile(Path dir) throws IOException {
    try (var files = Files.list(dir)) {
      List<Path> jsonFiles = files.filter(f -> f.toString().endsWith(".json")).toList();
      if (jsonFiles.size() != 1) {
        throw new IllegalStateException(
            "Expected exactly one CodeSystem JSON file in " + dir + ", found " + jsonFiles);
      }
      return jsonFiles.getFirst();
    }
  }
}
