package io.github.dizuker.medrezeptetofhir;

import io.github.dizuker.medrezeptetofhir.models.MedRezept;
import io.github.dizuker.tofhir.TransactionBuilder.DataAndProvenanceBundles;
import java.util.function.Function;
import org.hl7.fhir.r4.model.Bundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

// a configuration class, since it only contributes the "sink" function bean; proxyBeanMethods is
// off because no @Bean method calls another.
@Configuration(proxyBeanMethods = false)
public class MedRezepteToFhirProcessor {
  private static final Logger LOG = LoggerFactory.getLogger(MedRezepteToFhirProcessor.class);
  private static final String PROVENANCE_BINDING = "provenance-out-0";

  private final MedRezeptToFhirBundleMapper mapper;
  private final StreamBridge streamBridge;

  public MedRezepteToFhirProcessor(MedRezeptToFhirBundleMapper mapper, StreamBridge streamBridge) {
    this.mapper = mapper;
    this.streamBridge = streamBridge;
  }

  // The input is Message<?> instead of Message<MedRezept> so that a record with a null value
  // (a tombstone, whose payload is a KafkaNull) can be skipped instead of failing with a
  // ClassCastException. Records are already deserialized to MedRezept by the native decoder.
  @Bean
  Function<Message<?>, Message<Bundle>> sink() {
    return message -> {
      if (!(message.getPayload() instanceof MedRezept rezept)) {
        LOG.warn(
            "Ignoring message without a Rezept payload: {}",
            message.getPayload().getClass().getName());
        return null;
      }

      try (var _ = MDC.putCloseable("rezeptId", rezept.rezeptId());
          var _ = MDC.putCloseable("rezeptPos", rezept.rezeptPos()); ) {
        LOG.debug("Processing rezept");
        var mapped = mapper.map(rezept);
        if (mapped.isEmpty()) {
          return null;
        }

        var bundles = mapped.get();
        sendProvenance(bundles);

        var bundle = bundles.dataBundle();
        return MessageBuilder.withPayload(bundle)
            .setHeader(KafkaHeaders.KEY, bundle.getId())
            .build();
      }
    };
  }

  private void sendProvenance(DataAndProvenanceBundles bundles) {
    var messageKey = bundles.dataBundle().getId();
    // TransactionBuilder already derives a distinct id for the provenance bundle, so that it never
    // shares a key with its data bundle on a compacted topic.
    var provenanceMessageKey = bundles.provenanceBundle().getId();
    var sent =
        streamBridge.send(
            PROVENANCE_BINDING,
            MessageBuilder.withPayload(bundles.provenanceBundle())
                .setHeader(KafkaHeaders.KEY, provenanceMessageKey)
                .build());
    if (!sent) {
      LOG.error(
          "Failed to send provenance bundle to {} for messageKey={} provenanceMessageKey={}",
          PROVENANCE_BINDING,
          messageKey,
          provenanceMessageKey);
      throw new IllegalStateException("Failed to send provenance bundle");
    }
  }
}
