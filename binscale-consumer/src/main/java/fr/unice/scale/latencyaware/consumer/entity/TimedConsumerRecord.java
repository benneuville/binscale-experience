package fr.unice.scale.latencyaware.consumer.entity;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Headers;
import org.apache.kafka.common.record.TimestampType;

import java.sql.Timestamp;
import java.util.Optional;

public class TimedConsumerRecord<K, V> extends ConsumerRecord<K, V> {
    private Timestamp timestamp = new Timestamp(System.currentTimeMillis());

    public TimedConsumerRecord(String topic, int partition, long offset, K key, V value) {
        super(topic, partition, offset, key, value);
    }

    public TimedConsumerRecord(ConsumerRecord<K, V> record) {
        super( record.topic(), record.partition(), record.offset(), record.timestamp(), record.timestampType(), record.serializedKeySize(), record.serializedValueSize(), record.key(), record.value(), record.headers(), record.leaderEpoch());
    }

    public Timestamp getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Timestamp timestamp) {
        this.timestamp = timestamp;
    }
}
