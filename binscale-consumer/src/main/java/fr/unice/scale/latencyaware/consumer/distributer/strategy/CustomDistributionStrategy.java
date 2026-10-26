package fr.unice.scale.latencyaware.consumer.distributer.strategy;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.ProducerTopicDistribution;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;
import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fr.unice.scale.latencyaware.consumer.constant.Variables.CONSUMPTION_RATE;

public class CustomDistributionStrategy extends DistributionStrategy {
    private long distributedEventCount;

    public CustomDistributionStrategy() {
        super();
    }

    @Override
    public List<ProducerTopicDistribution> distributeFromConfig(DistributionConfig config, TimedConsumerRecord<String, EventCustomer> event) {
        List<ProducerTopicDistribution> distributedTopics = new ArrayList<>();

        for (ProducerTopicDistribution topic : config.getOutput()) {
            long previousTopicCount = Math.round(distributedEventCount * (double) topic.getRatio());
            long currentTopicCount = Math.round((distributedEventCount + 1) * (double) topic.getRatio());

            for (long i = previousTopicCount; i < currentTopicCount; i++) {
                distributedTopics.add(topic);
            }
        }

        distributedEventCount = (distributedEventCount + 1) % CONSUMPTION_RATE;
        return distributedTopics;
    }

    @Deprecated
    @Override
    public Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributeBatchFromConfig(DistributionConfig config, TimedConsumerRecords<String, EventCustomer> events) {
        Map<TimedConsumerRecord<String, EventCustomer>, List<ProducerTopicDistribution>> distributedEvents = new HashMap<>();
        List<TimedConsumerRecord<String, EventCustomer>> eventList = new ArrayList<>();

        if (events.isEmpty()) {
            return distributedEvents;
        }

        for (TimedConsumerRecord<String, EventCustomer> eventCustomer : events) {
            eventList.add(eventCustomer);
            distributedEvents.put(eventCustomer, new ArrayList<>());
        }

        int eventCount = eventList.size();

        int index = 0;
        for (ProducerTopicDistribution topic : config.getOutput()) {
            int numberEventsForTopic = Math.round(eventCount * topic.getRatio());
            for (int i = 0; i < numberEventsForTopic; i++) {
                ConsumerRecord<String, EventCustomer> event = eventList.get((index + i) % eventCount);
                distributedEvents.get(event).add(topic);
            }
            index = (index + numberEventsForTopic) % eventCount;
        }

        return distributedEvents;
    }

}
