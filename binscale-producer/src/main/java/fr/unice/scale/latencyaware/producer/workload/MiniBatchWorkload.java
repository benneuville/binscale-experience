package fr.unice.scale.latencyaware.producer.workload;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.producer.config.BinscaleKafkaProducerConfig;
import fr.unice.scale.latencyaware.producer.entity.Workload;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static fr.unice.scale.latencyaware.common.constant.CommonVariables.HEADER_EVENT_ID;
import static fr.unice.scale.latencyaware.producer.constant.Variables.MINI_BATCH_COUNT;
import static fr.unice.scale.latencyaware.producer.constant.Variables.PARTITION_WEIGHTS;
import static fr.unice.scale.latencyaware.producer.constant.Variables.PRODUCER_ID;

public class MiniBatchWorkload extends AbstractWorkload {
    private static final Logger log = LogManager.getLogger(MiniBatchWorkload.class);

    @Override
    public void startWorkload(BinscaleKafkaProducerConfig config, KafkaProducer<String, EventCustomer> producer) throws IOException, URISyntaxException, InterruptedException {
        Workload workload = new Workload();
        Random random = new Random();
        List<Integer> partitionWeights = PARTITION_WEIGHTS;
        int totalWeight = partitionWeights.stream().mapToInt(Integer::intValue).sum();
        Map<Integer, Long> partitionMessageCounts = new HashMap<>();

        if (MINI_BATCH_COUNT <= 0) {
            throw new IllegalArgumentException("MINI_BATCH_COUNT must be greater than zero");
        }

        for (int i = 0; i < partitionWeights.size(); i++) {
            partitionMessageCounts.put(i, 0L);
        }

        long periodNanos = TimeUnit.MILLISECONDS.toNanos(config.getDelay());
        for (int i = 0; i < workload.getTimestamps().size(); i++) {
            ArrivalRate = (float) Math.ceil(workload.getRate(i));
            long totalMessages = Math.round(ArrivalRate);
            long intervalStart = System.nanoTime();

            log.info("sending {} mini-batches containing {} events over {} ms",
                    MINI_BATCH_COUNT, totalMessages, config.getDelay());
            for (int batchIndex = 0; batchIndex < MINI_BATCH_COUNT; batchIndex++) {
                long batchSize = totalMessages / MINI_BATCH_COUNT;
                if (batchIndex < totalMessages % MINI_BATCH_COUNT) {
                    batchSize++;
                }
                sendBatch(config, producer, random, partitionWeights, totalWeight,
                        batchSize, partitionMessageCounts);

                long nextOffset = periodNanos / MINI_BATCH_COUNT * (batchIndex + 1)
                        + periodNanos % MINI_BATCH_COUNT * (batchIndex + 1) / MINI_BATCH_COUNT;
                awaitEventTime(intervalStart, nextOffset);
            }
        }

        log.info("Total number of messages sent to each partition:");
        for (Map.Entry<Integer, Long> entry : partitionMessageCounts.entrySet()) {
            log.info("Partition {}: {} messages", entry.getKey(), entry.getValue());
        }
    }

    private static void sendBatch(BinscaleKafkaProducerConfig config,
                                  KafkaProducer<String, EventCustomer> producer,
                                  Random random,
                                  List<Integer> partitionWeights,
                                  int totalWeight,
                                  long totalMessages,
                                  Map<Integer, Long> partitionMessageCounts) {
        for (int partitionIndex = 0; partitionIndex < partitionWeights.size(); partitionIndex++) {
            int weight = partitionWeights.get(partitionIndex);
            long messagesPerPartition = totalMessages * weight / totalWeight;

            for (long j = 0; j < messagesPerPartition; j++) {
                sendEvent(config, producer, random, partitionIndex);
                partitionMessageCounts.put(partitionIndex, partitionMessageCounts.get(partitionIndex) + 1);
            }
        }

        long remainingMessages = totalMessages % totalWeight;
        for (long j = 0; j < remainingMessages; j++) {
            int partition = (int) (j % partitionWeights.size());
            sendEvent(config, producer, random, partition);
            partitionMessageCounts.put(partition, partitionMessageCounts.get(partition) + 1);
        }
    }

    private static void sendEvent(BinscaleKafkaProducerConfig config,
                                 KafkaProducer<String, EventCustomer> producer,
                                 Random random,
                                 int partition) {
        String id = PRODUCER_ID + "-" + UUID.randomUUID();
        EventCustomer customer = new EventCustomer(random.nextInt(), id);
        ProducerRecord<String, EventCustomer> event = new ProducerRecord<>(
                config.getTopic(), partition, null, id, customer);
        event.headers().add(HEADER_EVENT_ID, id.getBytes());
        producer.send(event);
    }

    private static void awaitEventTime(long intervalStart, long offsetNanos) throws InterruptedException {
        long remainingNanos = intervalStart + offsetNanos - System.nanoTime();
        if (remainingNanos > 0) {
            long milliseconds = TimeUnit.NANOSECONDS.toMillis(remainingNanos);
            int nanoseconds = (int) (remainingNanos - TimeUnit.MILLISECONDS.toNanos(milliseconds));
            Thread.sleep(milliseconds, nanoseconds);
        }
    }
}
