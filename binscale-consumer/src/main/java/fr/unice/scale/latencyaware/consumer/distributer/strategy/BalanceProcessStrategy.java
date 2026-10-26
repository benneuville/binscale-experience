package fr.unice.scale.latencyaware.consumer.distributer.strategy;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BalanceProcessStrategy extends DistributionStrategy {
    private static int currentTopicDistributionPosition = 0;

    public BalanceProcessStrategy() {
        super();
    }

    @Override
    public List<ProducerTopicDistribution> distributeFromConfig(DistributionConfig config, TimedConsumerRecord<String, EventCustomer> event) {
        if (!config.getOutput().isEmpty()) {
            currentTopicDistributionPosition = (currentTopicDistributionPosition + 1) % config.getOutput().size();
            return List.of(config.getOutput().get(currentTopicDistributionPosition));
        }
        return List.of();
    }

    @Deprecated
    @Override
    public Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributeBatchFromConfig(DistributionConfig config, TimedConsumerRecords<String, EventCustomer> events) {
        Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributedEvents = new HashMap<>();

        for (TimedConsumerRecord<String, EventCustomer> eventCustomer : events) {
            if (!config.getOutput().isEmpty()) {
                currentTopicDistributionPosition = (currentTopicDistributionPosition + 1) % config.getOutput().size();
                distributedEvents.put(eventCustomer, List.of(config.getOutput().get(currentTopicDistributionPosition)));
            }
        }
        return distributedEvents;
    }
}
