package fr.unice.scale.latencyaware.exporter.lag;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicLong;

import static fr.unice.scale.latencyaware.common.constant.CommonVariables.KAFKA_BOOTSTRAP_SERVERS;
import static fr.unice.scale.latencyaware.common.constant.CommonVariables.KAFKA_CONSUMER_GROUP_LAG_SAMPLES;
import static fr.unice.scale.latencyaware.common.utils.MetricUtils.MetricVariables.*;

public class LagMetricExporter implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(LagMetricExporter.class);

    private final AdminClient admin;
    private final PrometheusMeterRegistry registry;
    private final Map<LagMetricKey, RegisteredLagGauge> gauges = new HashMap<>();

    public LagMetricExporter(PrometheusMeterRegistry registry) {
        this.registry = registry;
        Properties properties = new Properties();
        properties.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA_BOOTSTRAP_SERVERS);
        this.admin = AdminClient.create(properties);
    }

    public void exportLagMetrics() throws ExecutionException, InterruptedException {
        Map<LagMetricKey, Long> measuredLags = new HashMap<>();
        Set<TopicPartition> topicPartitions = new HashSet<>();
        Map<String, Map<TopicPartition, OffsetAndMetadata>> committedOffsetsByGroup = new HashMap<>();

        for (GroupListing group : admin.listGroups().all().get()) {
            Map<TopicPartition, OffsetAndMetadata> committedOffsets = admin.listConsumerGroupOffsets(group.groupId())
                    .partitionsToOffsetAndMetadata().get();
            committedOffsetsByGroup.put(group.groupId(), committedOffsets);
            for (Map.Entry<TopicPartition, OffsetAndMetadata> entry : committedOffsets.entrySet()) {
                topicPartitions.add(entry.getKey());
            }
        }

        if (topicPartitions.isEmpty()) {
            updateGauges(measuredLags);
            return;
        }

        Map<TopicPartition, OffsetSpec> latestOffsetRequests = new HashMap<>();
        for (TopicPartition topicPartition : topicPartitions) {
            latestOffsetRequests.put(topicPartition, OffsetSpec.latest());
        }
        Map<TopicPartition, ListOffsetsResult.ListOffsetsResultInfo> latestOffsets =
                admin.listOffsets(latestOffsetRequests).all().get();

        for (Map.Entry<String, Map<TopicPartition, OffsetAndMetadata>> groupOffsets : committedOffsetsByGroup.entrySet()) {
            for (Map.Entry<TopicPartition, OffsetAndMetadata> entry : groupOffsets.getValue().entrySet()) {
                ListOffsetsResult.ListOffsetsResultInfo latest = latestOffsets.get(entry.getKey());
                if (latest == null) {
                    continue;
                }
                long lag = Math.max(0, latest.offset() - entry.getValue().offset());
                TopicPartition topicPartition = entry.getKey();
                measuredLags.put(new LagMetricKey(groupOffsets.getKey(), topicPartition.topic(), topicPartition.partition()), lag);
            }
        }

        updateGauges(measuredLags);
    }

    private synchronized void updateGauges(Map<LagMetricKey, Long> measuredLags) {
        for (Map.Entry<LagMetricKey, Long> entry : measuredLags.entrySet()) {
            RegisteredLagGauge registeredGauge = gauges.get(entry.getKey());
            if (registeredGauge == null) {
                AtomicLong value = new AtomicLong(entry.getValue());
                LagMetricKey key = entry.getKey();
                Gauge gauge = Gauge.builder(KAFKA_CONSUMER_GROUP_LAG, value, current -> current.get())
                        .tag(TAG_KAFKA_CONSUMER_GROUP, key.consumerGroup)
                        .tag(TAG_KAFKA_TOPIC, key.topic)
                        .tag(TAG_KAFKA_PARTITION, String.valueOf(key.partition))
                        .register(registry);
                DistributionSummary samples = DistributionSummary.builder(KAFKA_CONSUMER_GROUP_LAG_SAMPLES)
                        .tag(TAG_KAFKA_CONSUMER_GROUP, key.consumerGroup)
                        .tag(TAG_KAFKA_TOPIC, key.topic)
                        .tag(TAG_KAFKA_PARTITION, String.valueOf(key.partition))
                        .register(registry);
                registeredGauge = new RegisteredLagGauge(value, gauge, samples);
                gauges.put(key, registeredGauge);
            } else {
                registeredGauge.value.set(entry.getValue());
            }
            registeredGauge.samples.record(entry.getValue());
        }

        Set<LagMetricKey> staleGauges = new HashSet<>(gauges.keySet());
        staleGauges.removeAll(measuredLags.keySet());
        for (LagMetricKey staleGauge : staleGauges) {
            RegisteredLagGauge removedGauge = gauges.remove(staleGauge);
            registry.remove(removedGauge.gauge);
            registry.remove(removedGauge.samples);
        }
//        log.debug("Exported Kafka lag for {} group/topic/partition combinations", measuredLags.size());
    }

    @Override
    public synchronized void close() {
        for (RegisteredLagGauge gauge : gauges.values()) {
            registry.remove(gauge.gauge);
            registry.remove(gauge.samples);
        }
        gauges.clear();
        admin.close();
    }

    private static final class RegisteredLagGauge {
        private final AtomicLong value;
        private final Meter gauge;
        private final DistributionSummary samples;

        private RegisteredLagGauge(AtomicLong value, Meter gauge, DistributionSummary samples) {
            this.value = value;
            this.gauge = gauge;
            this.samples = samples;
        }
    }

    private static final class LagMetricKey {
        private final String consumerGroup;
        private final String topic;
        private final int partition;

        private LagMetricKey(String consumerGroup, String topic, int partition) {
            this.consumerGroup = consumerGroup;
            this.topic = topic;
            this.partition = partition;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof LagMetricKey)) return false;
            LagMetricKey that = (LagMetricKey) other;
            return partition == that.partition
                    && Objects.equals(consumerGroup, that.consumerGroup)
                    && Objects.equals(topic, that.topic);
        }

        @Override
        public int hashCode() {
            return Objects.hash(consumerGroup, topic, partition);
        }
    }
}
