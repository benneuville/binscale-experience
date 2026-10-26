package fr.unice.scale.latencyaware.consumer.distributer;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.DistributionStrategy;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

public class EventDistributer {
    private final Logger log = LoggerFactory.getLogger(EventDistributer.class);
    private final DistributionStrategy distributionStrategy;
    private final DistributionConfig config;

    public EventDistributer(DistributionStrategy distributionStrategy, DistributionConfig config) {
        this.distributionStrategy = distributionStrategy;
        this.config = config;
    }

    public List<ProducerTopicDistribution> distribute(TimedConsumerRecord<String, EventCustomer> event) {
        return distributionStrategy.distributeFromConfig(config, event);
    }

    @Deprecated
    public Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributeBatch(TimedConsumerRecords<String, EventCustomer> events) {
        log.info("Processing {} events using strategy {}",
                events.size(),
                distributionStrategy.getClass().getSimpleName());
        return distributionStrategy.distributeBatchFromConfig(config, events);
    }
}
