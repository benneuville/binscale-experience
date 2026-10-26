package fr.unice.scale.latencyaware.consumer.distributer;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.CustomDistributionStrategy;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junitpioneer.jupiter.SetEnvironmentVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomDistributionStrategyTest {
    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "topicA")
    @SetEnvironmentVariable(key = "SCALE", value = "2")
    @SetEnvironmentVariable(key = "SHAPE", value = "1")
    @SetEnvironmentVariable(key = "CONSUMPTION_RATE", value = "300")
    @SetEnvironmentVariable(key = "TIME_TO_COMMIT", value = "10")
    @SetEnvironmentVariable(key = "ASYNC_COMMIT", value = "False")
    @SetEnvironmentVariable(key = "BOOTSTRAP_SERVERS", value = "localhost:9092")
    @SetEnvironmentVariable(key = "WSLA", value = "500")
    void distributesEventsAccordingToConfiguredRatios() {
        CustomDistributionStrategy strategy = new CustomDistributionStrategy();
        ProducerTopicDistribution primary = new ProducerTopicDistribution("primary", 1.0f);
        ProducerTopicDistribution secondary = new ProducerTopicDistribution("secondary", 0.5f);
        DistributionConfig config = new DistributionConfig(List.of(primary, secondary));

        int primaryCount = 0;
        int secondaryCount = 0;
        for (int i = 0; i < 10; i++) {
            TimedConsumerRecord<String, EventCustomer> event =
                    new TimedConsumerRecord<>("input", 0, i, "key-" + i, new EventCustomer(i, "event"));

            List<ProducerTopicDistribution> topics = strategy.distributeFromConfig(config, event);
            primaryCount += (int) topics.stream().filter(topic -> topic == primary).count();
            secondaryCount += (int) topics.stream().filter(topic -> topic == secondary).count();
        }

        assertEquals(10, primaryCount);
        assertEquals(5, secondaryCount);
    }
}
