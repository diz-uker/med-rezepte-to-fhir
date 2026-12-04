package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

/**
 * Runs the app against an embedded Kafka broker, using the real Kafka binder and the
 * (de-)serializers configured in application.yaml.
 */
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
      "spring.cloud.stream.kafka.binder.brokers=${spring.embedded.kafka.brokers}",
    })
@EmbeddedKafka(
    partitions = 1,
    topics = {
      MedRezepteToFhirProcessorKafkaIntegrationTest.INPUT_TOPIC,
      MedRezepteToFhirProcessorKafkaIntegrationTest.OUTPUT_TOPIC,
      MedRezepteToFhirProcessorKafkaIntegrationTest.PROVENANCE_TOPIC,
    })
class MedRezepteToFhirProcessorKafkaIntegrationTest {
  static final String INPUT_TOPIC = "dwh.med-rezepte";
  static final String OUTPUT_TOPIC = "fhir.med-rezepte";
  static final String PROVENANCE_TOPIC = "fhir.med-rezepte.provenance";

  @Autowired private EmbeddedKafkaBroker broker;

  @LocalServerPort private int port;

  @Test
  void sink_withMalformedRecordBeforeValidRecord_shouldSkipMalformedAndMapValid()
      throws IOException {
    var validRecord =
        new String(
            Objects.requireNonNull(
                    getClass().getClassLoader().getResourceAsStream("fixtures/rezept-1.json"))
                .readAllBytes(),
            StandardCharsets.UTF_8);

    var producerFactory =
        new DefaultKafkaProducerFactory<String, String>(
            KafkaTestUtils.producerProps(broker), new StringSerializer(), new StringSerializer());
    try {
      var template = new KafkaTemplate<>(producerFactory);
      template.send(new ProducerRecord<>(INPUT_TOPIC, "malformed", "{ this is not JSON")).join();
      template.send(new ProducerRecord<>(INPUT_TOPIC, "valid", validRecord)).join();
    } finally {
      producerFactory.destroy();
    }

    // the malformed record is skipped by the ErrorHandlingDeserializer instead of blocking the
    // partition, so the valid record after it is still mapped.
    assertThat(consumeAll(OUTPUT_TOPIC, 1)).hasSize(1);
    assertThat(consumeAll(PROVENANCE_TOPIC, 1)).hasSize(1);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"/actuator/health/liveness", "/actuator/health/readiness", "/actuator/prometheus"})
  void actuatorEndpoint_shouldBeUp(String path) throws IOException, InterruptedException {
    try (var client = HttpClient.newHttpClient()) {
      var response =
          client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
              HttpResponse.BodyHandlers.ofString());

      assertThat(response.statusCode()).isEqualTo(200);
    }
  }

  private ConsumerRecords<String, String> consumeAll(String topic, int minRecords) {
    Map<String, Object> props = KafkaTestUtils.consumerProps(broker, "test-" + topic, false);
    try (Consumer<String, String> consumer =
        new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer())
            .createConsumer()) {
      broker.consumeFromAnEmbeddedTopic(consumer, topic);
      return KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(30), minRecords);
    }
  }
}
