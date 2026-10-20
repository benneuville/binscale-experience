package fr.unice.scale.latencyaware.consumer.emission;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.config.BinscaleProducerConfig;
import fr.unice.scale.latencyaware.consumer.distributer.EventDistributer;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.DistributionStrategy;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;
import fr.unice.scale.latencyaware.consumer.metrics.MetricsCollector;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    public void process(TimedConsumerRecords<String, EventCustomer> events) {
        Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributionMap = eventDistributer.distribute(events);
        for (Map.Entry<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> entry : distributionMap.entrySet()) {
            process(entry.getKey(), entry.getValue());
        }
    }

    public void process(TimedConsumerRecord<String, EventCustomer> event, List<ProducerTopicDistribution> targetTopics) {
        processEvent(event);
        for (ProducerTopicDistribution topic : targetTopics) {
            publish(topic, event);
        }
        MetricsCollector.getInstance().collect(event);
    }

    private void processEvent(ConsumerRecord<String, EventCustomer> record) {
        double sleep = 1000. / CONSUMPTION_RATE;
        if (Double.isFinite(sleep)) {
            try {
                Thread.sleep((long) sleep);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    public void publish(ProducerTopicDistribution topic, TimedConsumerRecord<String, EventCustomer> tcr) {
        if (producers.isEmpty()) return;
        KafkaProducer<String, EventCustomer> producer = producers.get(topic);
        ProducerRecord<String, EventCustomer> record = new ProducerRecord<>(
                topic.getName(),
                tcr.key(),
                tcr.value()
        );
        record.headers().add(HEADER_PREVIOUS_GROUP_ID_KEY, tcr.headers().lastHeader(HEADER_GROUP_ID_KEY).value());
        record.headers().add(HEADER_GROUP_ID_KEY, GROUP_ID.getBytes());
        record.headers().add(tcr.headers().lastHeader(HEADER_EVENT_ID));

        producer.send(record);
//        producer.send(record, (metadata, exception) -> {
//            if (exception != null) {
//                MetricsCollector.getInstance().collect(tcr);
//            } else {
//                logger.debug("Record sent to topic {} partition {} offset {}", metadata.topic(), metadata.partition(), metadata.offset());
//            }
//        });
    }

    public void close() {
        producers.values().forEach(KafkaProducer::close);
    }
}
