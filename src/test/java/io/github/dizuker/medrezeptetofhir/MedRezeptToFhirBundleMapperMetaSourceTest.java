package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;

import org.hl7.fhir.r4.model.Bundle.BundleEntryComponent;
import org.hl7.fhir.r4.model.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = "fhir.meta.source=test-data-source:${app-version}")
@Import(TestChannelBinderConfiguration.class)
class MedRezeptToFhirBundleMapperMetaSourceTest {
  @Autowired private MedRezeptToFhirBundleMapper sut;

  @Test
  void map_withMetaSourceSet_shouldSetMetaSourceOnDataResources() {
    var mapped = sut.map(Fixtures.load("rezept-6.json")).orElseThrow();

    var resources =
        mapped.dataBundle().getEntry().stream().map(BundleEntryComponent::getResource).toList();
    assertThat(resources)
        .isNotEmpty()
        .extracting((Resource r) -> r.getMeta().getSource())
        .containsOnly("test-data-source:0.0.0-test");
  }
}
