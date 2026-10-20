package fr.unice.scale.latencyaware.consumer.entity;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;

import java.util.ArrayList;

public class TimedConsumerRecords<K, V> extends ArrayList<TimedConsumerRecord<K, V>> {

    public TimedConsumerRecords(ConsumerRecords<K, V> consumerRecords) {
        for (ConsumerRecord<K, V> record : consumerRecords) {
            if (record == null) continue;
            add(new TimedConsumerRecord<>(record));
        }
    }

}
