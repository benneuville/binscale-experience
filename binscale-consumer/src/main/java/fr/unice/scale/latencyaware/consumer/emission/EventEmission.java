package fr.unice.scale.latencyaware.consumer.emission;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.config.BinscaleProducerConfig;
import fr.unice.scale.latencyaware.consumer.distributer.EventDistributer;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.DistributionStrategy;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.metrics.MetricsCollector;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static fr.unice.scale.latencyaware.common.constant.CommonVariables.*;
import static fr.unice.scale.latencyaware.consumer.constant.Variables.CONSUMPTION_RATE;
import static fr.unice.scale.latencyaware.consumer.constant.Variables.GROUP_ID;

public class EventEmission {
    private final static Logger logger = LoggerFactory.getLogger(EventEmission.class);
    private final Map<ProducerTopicDistribution, KafkaProducer<String, EventCustomer>> producers;
    private final EventDistributer eventDistributer;

    public EventEmission(DistributionStrategy distributionStrategy, DistributionConfig config) {
        this.producers = new HashMap<>();

        this.eventDistributer = new EventDistributer(distributionStrategy, config);

        if (config.getOutput().isEmpty()) return;
        for (ProducerTopicDistribution topic : config.getOutput()) {
            BinscaleProducerConfig producerConfig = new BinscaleProducerConfig(topic.getName());
            KafkaProducer<String, EventCustomer> producer = new KafkaProducer<>(BinscaleProducerConfig.createProperties(producerConfig));
            this.producers.put(topic, producer);
        }
        logger.info("Initialized EventEmission with {} producers", this.producers.size());
    }

    public void process(ConsumerRecords<String, EventCustomer> events) {
        for (ConsumerRecord<String, EventCustomer> record : events) {
            TimedConsumerRecord<String, EventCustomer> timedRecord = new TimedConsumerRecord<>(record);
            List<ProducerTopicDistribution> targetTopics = eventDistributer.distribute(timedRecord);
            process(timedRecord, targetTopics);
        }
    }

    public void process(TimedConsumerRecord<String, EventCustomer> event, List<ProducerTopicDistribution> targetTopics) {
        processEvent(event);
        long emissionStartNanos = System.nanoTime();
        if (!targetTopics.isEmpty()) {
            AtomicInteger callbacksRemaining = new AtomicInteger(targetTopics.size());
            AtomicBoolean allSucceeded = new AtomicBoolean(true);

            for (ProducerTopicDistribution topic : targetTopics) {
                publish(topic, event, (metadata, exception) -> {
                    if (exception != null) {
                        allSucceeded.set(false);
                        logger.error("Failed to publish event {} to topic {}", event.key(), topic.getName(), exception);
                    }

                    if (callbacksRemaining.decrementAndGet() == 0 && allSucceeded.get()) {
                        double emissionTimeMillis =
                                (System.nanoTime() - emissionStartNanos) / 1_000_000.0;
                        MetricsCollector.getInstance()
                                .collectEmissionTime(event.partition(), emissionTimeMillis);
                    }
                });
            }
        }
        MetricsCollector.getInstance().collect(event);
    }

    private void processEvent(ConsumerRecord<String, EventCustomer> record) {
        double targetNanos = 1_000_000_000. / CONSUMPTION_RATE;
        if (Double.isFinite(targetNanos) && targetNanos > 0) {
            long startNanos = System.nanoTime();
            while (System.nanoTime() - startNanos < targetNanos) {
                // Busy-wait
            }
        }
    }

    public void publish(ProducerTopicDistribution topic, TimedConsumerRecord<String, EventCustomer> tcr) {
        publish(topic, tcr, null);
    }

    private boolean publish(ProducerTopicDistribution topic, TimedConsumerRecord<String, EventCustomer> tcr, Callback callback) {
        if (producers.isEmpty()) return false;
        KafkaProducer<String, EventCustomer> producer = producers.get(topic);
        ProducerRecord<String, EventCustomer> record = new ProducerRecord<>(
                topic.getName(),
                tcr.key(),
                tcr.value()
        );
        record.headers().add(HEADER_PREVIOUS_GROUP_ID_KEY, tcr.headers().lastHeader(HEADER_GROUP_ID_KEY).value());
        record.headers().add(HEADER_GROUP_ID_KEY, GROUP_ID.getBytes());
        record.headers().add(tcr.headers().lastHeader(HEADER_EVENT_ID));

        if (callback == null) {
            producer.send(record);
        } else {
            producer.send(record, callback);
        }
        return true;
    }

    public void close() {
        producers.values().forEach(KafkaProducer::close);
    }
}
