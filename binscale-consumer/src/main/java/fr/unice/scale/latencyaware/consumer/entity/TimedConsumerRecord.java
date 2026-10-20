package fr.unice.scale.latencyaware.consumer.entity;

import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.sql.Timestamp;

public class TimedConsumerRecord<K, V> extends ConsumerRecord<K, V> {
    private Timestamp timestamp;

    public TimedConsumerRecord(ConsumerRecord<K, V> record, Timestamp timestamp) {
        super(record.topic(), record.partition(), record.offset(), record.key(), record.value());
        this.timestamp = timestamp;
    }

    public TimedConsumerRecord(ConsumerRecord<K, V> record) {
        super(record.topic(), record.partition(), record.offset(), record.key(), record.value());
        this.timestamp = new Timestamp(System.currentTimeMillis());
    }

    public TimedConsumerRecord() {
        super("", 0, 0, null, null);
        this.timestamp = new Timestamp(System.currentTimeMillis());
    }

    public Timestamp getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Timestamp timestamp) {
        this.timestamp = timestamp;
    }
}
