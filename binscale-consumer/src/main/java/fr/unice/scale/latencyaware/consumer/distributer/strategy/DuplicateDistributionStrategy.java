package fr.unice.scale.latencyaware.consumer.distributer.strategy;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DuplicateDistributionStrategy extends DistributionStrategy {
    public DuplicateDistributionStrategy() {
    }

    @Override
    public List<ProducerTopicDistribution> distributeFromConfig(DistributionConfig config, TimedConsumerRecord<String, EventCustomer> event) {
        return config.getOutput();
    }

    @Deprecated
    @Override
    public Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributeBatchFromConfig(DistributionConfig config, TimedConsumerRecords<String, EventCustomer> events) {
        Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributedEvents = new HashMap<>();
        for (TimedConsumerRecord<String, EventCustomer> event : events) {
            distributedEvents.put(event, config.getOutput());
        }
        return distributedEvents;
    }
}
