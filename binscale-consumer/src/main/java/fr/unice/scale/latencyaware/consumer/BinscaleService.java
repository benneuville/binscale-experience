package fr.unice.scale.latencyaware.consumer;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.common.prometheus.PrometheusUtils;
import fr.unice.scale.latencyaware.consumer.config.BinscaleConsumerConfig;
import fr.unice.scale.latencyaware.consumer.config.DistributionConfigBuilder;
import fr.unice.scale.latencyaware.consumer.emission.EventEmission;
import fr.unice.scale.latencyaware.consumer.entity.DistributionConfig;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecords;
import fr.unice.scale.latencyaware.consumer.ingestion.EventIngestion;
import fr.unice.scale.latencyaware.consumer.metrics.MetricsCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

import static fr.unice.scale.latencyaware.consumer.constant.Variables.*;

public class BinscaleService implements Runnable {
    private final Logger log = LoggerFactory.getLogger(BinscaleService.class);

    private final EventIngestion consumer;
    private final EventEmission eventEmission;
    private volatile boolean running = true;

    public BinscaleService(EventIngestion consumer,
                           EventEmission eventEmission) {
        this.consumer = consumer;
        this.eventEmission = eventEmission;
    }

    public BinscaleService() {
        DistributionConfig config = DistributionConfigBuilder.fromEnv();
        this.consumer = new EventIngestion(BinscaleConsumerConfig.fromEnv());
        this.eventEmission = new EventEmission(PROCESSING_STRATEGY.getStrategyInstance(), config);
    }

    public void addShutDownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread() {
            public void run() {
                log.info("Starting exit...");
                consumer.wakeup();
                try {
                    this.join();
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        });
    }

    @Override
    public void run() {
        log.info("Starting Binscale Consumer Service...");
        if (TIME_BEFORE_AVAILABILITY != 0L) {
            try {
                log.info("Consumer in launch phase, waiting {} ms before being available", TIME_BEFORE_AVAILABILITY);
                Thread.sleep(TIME_BEFORE_AVAILABILITY);
            } catch (InterruptedException e) {
                shutdown();
                throw new RuntimeException(e);
            }
        }

        try {
            while (running) {
                TimedConsumerRecords<String, EventCustomer> events = new TimedConsumerRecords<>(consumer.poll(Duration.ofMillis(TIME_TO_COMMIT.longValue())));
                if (!events.isEmpty()) {
                    events.forEach(e -> {
                        if (e.headers().lastHeader(HEADER_GROUP_ID_KEY) == null)
                            e.headers().add(HEADER_GROUP_ID_KEY, EXTERNAL_GROUP_NAME.getBytes());
                        if (e.headers().lastHeader(HEADER_PREVIOUS_GROUP_ID_KEY) == null)
                            e.headers().add(HEADER_PREVIOUS_GROUP_ID_KEY, EXTERNAL_GROUP_NAME.getBytes());
                    });

                    eventEmission.process(events);

                    consumer.commit();
                } else {
                    MetricsCollector.getInstance().resetLatency();
                }
            }
        } catch (Exception e) {
            shutdown();
            throw new RuntimeException(e);
        } finally {
            shutdown();
        }
    }

    public void init() {
        log.info("Init Binscale Consumer Service...");
        PrometheusUtils.initPrometheus();
    }

    public void shutdown() {
        log.info("Shutdown Binscale Consumer Service...");
        running = false;
        consumer.close();
    }
}