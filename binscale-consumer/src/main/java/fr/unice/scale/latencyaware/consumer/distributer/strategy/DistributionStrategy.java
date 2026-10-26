package fr.unice.scale.latencyaware.consumer.distributer.strategy;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

public abstract class DistributionStrategy {

    protected final Logger logger = LoggerFactory.getLogger(DistributionStrategy.class);

    public DistributionStrategy() {
    }

    public abstract List<ProducerTopicDistribution> distributeFromConfig(DistributionConfig config, TimedConsumerRecord<String, EventCustomer> event);

    @Deprecated
    public abstract Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributeBatchFromConfig(DistributionConfig config, TimedConsumerRecords<String, EventCustomer> events);
}
