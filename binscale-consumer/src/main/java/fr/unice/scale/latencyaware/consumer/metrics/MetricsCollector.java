package fr.unice.scale.latencyaware.consumer.metrics;

import fr.unice.scale.latencyaware.common.entity.EventCustomer;
import fr.unice.scale.latencyaware.common.prometheus.PrometheusUtils;
import fr.unice.scale.latencyaware.consumer.entity.TimedConsumerRecord;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Timestamp;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static fr.unice.scale.latencyaware.common.constant.CommonVariables.EXTERNAL_GROUP_NAME;
import static fr.unice.scale.latencyaware.common.constant.CommonVariables.HEADER_GROUP_ID_KEY;
import static fr.unice.scale.latencyaware.common.utils.MetricUtils.MetricVariables;
import static fr.unice.scale.latencyaware.common.utils.MetricUtils.MetricVariables.*;
import static fr.unice.scale.latencyaware.consumer.constant.Variables.GROUP_ID;
import static fr.unice.scale.latencyaware.consumer.constant.Variables.TOPIC;

public class MetricsCollector {
    private static final Logger logger = LoggerFactory.getLogger(MetricsCollector.class);
    public static Map<Integer, TimeMeasure> latencygaugemeasure;
    /**
     * This MeterProvider(DistributionSummary) give for each partition of a topic, the sum of processingTime/ the number (count) of processed events
     */
    public static Meter.MeterProvider<DistributionSummary> processingTimeSummary;
    public static Meter.MeterProvider<DistributionSummary> emissionTimeSummary;
    private static MetricsCollector INSTANCE;

    protected MetricsCollector() {
        latencygaugemeasure = new HashMap<>();

        processingTimeSummary = DistributionSummary.builder(EVENTS_PROCESSING_TIME)
                .tag(MetricVariables.TAG_TOPIC, TOPIC)
                .tag(MetricVariables.TAG_GROUP_ID, GROUP_ID)
                .withRegistry(PrometheusUtils.prometheusRegistry);
        emissionTimeSummary = DistributionSummary.builder(EMISSION_TIME)
                .tag(MetricVariables.TAG_TOPIC, TOPIC)
                .tag(MetricVariables.TAG_GROUP_ID, GROUP_ID)
                .withRegistry(PrometheusUtils.prometheusRegistry);
    }

    public static MetricsCollector getInstance() {
        if (INSTANCE == null) {
            logger.info("Creating MetricsCollector instance");
            INSTANCE = new MetricsCollector();
        }
        return INSTANCE;
    }

    public TimeMeasure getLatencyTimeMeasureByPartition(int partition) {
        TimeMeasure timeMeasure = latencygaugemeasure.get(partition);
        if (timeMeasure == null) {
            TimeMeasure latencyMeasure = new TimeMeasure(0.0);
            Gauge.builder(LATENCY_GAUGE,
                            latencyMeasure,
                            TimeMeasure::getDuration)
                    .tag(MetricVariables.TAG_TOPIC, TOPIC)
                    .tag(MetricVariables.TAG_GROUP_ID, GROUP_ID)
                    .tag(MetricVariables.TAG_KAFKA_PARTITION, String.valueOf(partition))
                    .register(PrometheusUtils.prometheusRegistry);
            latencygaugemeasure.put(partition, latencyMeasure);
            return latencyMeasure;
        }
        return timeMeasure;
    }

    public void collectLatencyTime(TimedConsumerRecord<String, EventCustomer> tcr) {
        long currentTimeMillis = System.currentTimeMillis();
        Date currentDate = new Date(currentTimeMillis);

        Timestamp timestamp = new Timestamp(tcr.timestamp());
        Date insertionDate = new Date(timestamp.getTime());

        double processTime = System.currentTimeMillis() - insertionDate.getTime();

        Header groupIdHeader = tcr.headers().lastHeader(HEADER_GROUP_ID_KEY);
        String groupId = EXTERNAL_GROUP_NAME;
        if (groupIdHeader != null) {
            groupId = new String(groupIdHeader.value());
        }

        // export data in logs for Filebeat
/*        logger.info("{} latency is {}, insertion time is {}, processing time is {}, event come from partition {} and position {} time for process {} and it is from node {} ",
                tcr.key(),
                currentTimeMillis - tcr.timestamp(),
                DATE_FORMAT.format(insertionDate),
                DATE_FORMAT.format(currentDate),
                tcr.partition(),
                tcr.offset(),
                processTime,
                groupId);*/

        getLatencyTimeMeasureByPartition(tcr.partition())
                .setDuration(System.currentTimeMillis() - tcr.timestamp());
    }

    public void collectProcessingTime(TimedConsumerRecord<String, EventCustomer> tcr) {
        Header groupIdHeader = tcr.headers().lastHeader(HEADER_GROUP_ID_KEY);
        String groupId = EXTERNAL_GROUP_NAME;
        if (groupIdHeader != null) {
            groupId = new String(groupIdHeader.value());
        }
        processingTimeSummary.withTags(TAG_KAFKA_PARTITION, String.valueOf(tcr.partition()), TAG_PROVIDER_GROUP_ID, groupId).record(System.currentTimeMillis() - tcr.getTimestamp().getTime());

    }

    public void collectEmissionTime(int partition, double emissionTimeMillis) {
        emissionTimeSummary.withTag(TAG_KAFKA_PARTITION, String.valueOf(partition))
                .record(emissionTimeMillis);
    }

    public void collect(TimedConsumerRecord<String, EventCustomer> tcr) {
        collectLatencyTime(tcr);
        collectProcessingTime(tcr);
    }

    public void resetLatency() {
        latencygaugemeasure.forEach((integer, timeMeasure) -> timeMeasure.setDuration(0.0));
    }
}
