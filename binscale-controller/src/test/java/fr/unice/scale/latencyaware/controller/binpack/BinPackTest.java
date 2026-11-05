package fr.unice.scale.latencyaware.controller.binpack;


import fr.unice.scale.latencyaware.controller.MockConsumerGroup;
import fr.unice.scale.latencyaware.controller.bin_pack.BinPack;
import fr.unice.scale.latencyaware.controller.constant.Action;
import fr.unice.scale.latencyaware.controller.entity.Consumer;
import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.Partition;
import fr.unice.scale.latencyaware.controller.entity.calculation.PartitionCalculation;
import fr.unice.scale.latencyaware.controller.entity.decision.ScaleDecision;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;
import fr.unice.scale.latencyaware.controller.entity.meta_data.PartitionMetaData;
import fr.unice.scale.latencyaware.controller.scale_processor.ScalerProcessor;
import fr.unice.scale.latencyaware.controller.scale_processor.SeparateArrivalRateClassicScalerProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junitpioneer.jupiter.SetEnvironmentVariable;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static fr.unice.scale.latencyaware.common.constant.CommonVariables.EXTERNAL_GROUP_NAME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@ExtendWith(MockitoExtension.class)
public class BinPackTest {

    private ConsumerGroup consumerGroup;

    private CGMetaData cgMetaData;

    private Map<Partition, PartitionCalculation> partitionCalculations;

    private ScalerProcessor scaler = new SeparateArrivalRateClassicScalerProcessor();

    @BeforeEach
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    @SetEnvironmentVariable(key = "WLSA_MODE", value = "local")
    void setUp() {

        Consumer consumer = new Consumer("0");

        /** Max Processing Capacity : 100 events
         *  WSLA : .5 s
         *
         *
         */
        consumerGroup = new MockConsumerGroup("topic-test", 4, 1);

        consumerGroup.getTopicPartitions().forEach(consumer::assignPartition);

        consumerGroup.setAssignment(List.of(
                consumer
        ));

        consumerGroup.setNowLastUpScaleDecision();

        cgMetaData = new CGMetaData(consumerGroup, .5, 0);
        cgMetaData.setEmissionTime(0.001);

        consumerGroup.getTopicPartitions().forEach((p) -> {
                    cgMetaData.setPartitionMetaData(p, new PartitionMetaData(p, 0, 0));
                }
        );

        cgMetaData.getConsumerMetaData(consumer).setDynamicProcessingCapacity(200);

        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLatency(100);
            pmd.setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 10.0));
            pmd.setLag(10);
            pmd.setProcessingCount(200);
            pmd.setProcessingTime(1000);
        });
    }

    @Test
    void testDynamicDrainCapacitiesUseProcessingRateAndTimeBudget() {
        assertEquals(69.16, cgMetaData.getDynamicMaxDrainCapacity(), 0.0001);
        assertEquals(29.64, cgMetaData.getDynamicMinDrainCapacity(), 0.0001);
    }

    @Test
    void testDrainDemandIncludesArrivalDuringTimeBudget() {
        partitionCalculations = scaler.computeConsumer(cgMetaData);

        partitionCalculations.values().forEach(calculation -> {
            assertEquals(14.94, calculation.getIndexedDrainDemandUpScale(), 0.0001);
            assertEquals(14.94, calculation.getIndexedDrainDemandDownScale(), 0.0001);
        });
    }

    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    public void testUpscaleLag() {
        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLag(20);
        });
        partitionCalculations = scaler.computeConsumer(cgMetaData);
        ScaleDecision decision = BinPack.scaleDecisionEventConsumerWithLag(consumerGroup, cgMetaData, partitionCalculations);

        assertNotNull(decision);
        assertEquals(Action.UP, decision.getAction(), "Expected UP decision");
        assertEquals(2, decision.getAssociations().size(), "Expected 2");
    }

    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    public void testUpscaleArrivalRate() {
        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLag(5);
            pmd.setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 50.0));
        });
        partitionCalculations = scaler.computeConsumer(cgMetaData);
        ScaleDecision decision = BinPack.scaleDecisionEventConsumerWithLag(consumerGroup, cgMetaData, partitionCalculations);

        assertNotNull(decision);
        assertEquals(Action.UP, decision.getAction(), "Expected UP decision");
        assertEquals(2, decision.getAssociations().size(), "Expected 2");
    }

    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    @SetEnvironmentVariable(key = "REBALANCING_TIME", value = "0")
    public void testDownscale() {
        Consumer consumer1 = new Consumer("0");
        Consumer consumer2 = new Consumer("1");
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(0));
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(1));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(2));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(3));

        consumerGroup.setAssignment(List.of(
                consumer1, consumer2
        ));
        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLag(1);
            pmd.setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 5.0));
        });
        partitionCalculations = scaler.computeConsumer(cgMetaData);
        ScaleDecision decision = BinPack.scaleDecisionEventConsumerWithLag(consumerGroup, cgMetaData, partitionCalculations);

        assertNotNull(decision);
        assertEquals(Action.DOWN, decision.getAction(), "Expected DOWN decision");
        assertEquals(1, decision.getAssociations().size(), "Expected 1");
    }

    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    void testReassignment() {
        Consumer consumer1 = new Consumer("0");
        Consumer consumer2 = new Consumer("1");
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(0));
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(1));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(2));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(3));

        consumerGroup.setAssignment(List.of(
                consumer1, consumer2
        ));
        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLag(5);
            pmd.setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 10.0));
        });
        cgMetaData.getPartitionMetaData(0).setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 160.0));
        cgMetaData.getPartitionMetaData(0).setLag(24);
        partitionCalculations = scaler.computeConsumer(cgMetaData);

        ScaleDecision decision = BinPack.scaleDecisionEventConsumerWithLag(consumerGroup, cgMetaData, partitionCalculations);

        assertNotNull(decision);
        assertEquals(Action.REASS, decision.getAction(), "Expected REASS decision");
        assertEquals(2, decision.getAssociations().size(), "Expected 2");
    }

    @Test
    @SetEnvironmentVariable(key = "TOPIC", value = "test-topic")
    void testNone() {
        Consumer consumer1 = new Consumer("0");
        Consumer consumer2 = new Consumer("1");
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(0));
        consumer1.assignPartition(consumerGroup.getTopicPartitions().get(1));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(2));
        consumer2.assignPartition(consumerGroup.getTopicPartitions().get(3));

        consumerGroup.setAssignment(List.of(
                consumer1, consumer2
        ));
        cgMetaData.getPartitionsMetaData().forEach((p, pmd) -> {
            pmd.setLag(5);
            pmd.setArrivalRate(Map.of(EXTERNAL_GROUP_NAME, 20.0));
        });
        partitionCalculations = scaler.computeConsumer(cgMetaData);
        ScaleDecision decision = BinPack.scaleDecisionEventConsumerWithLag(consumerGroup, cgMetaData, partitionCalculations);

        assertNotNull(decision);
        assertEquals(Action.NONE, decision.getAction(), "Expected NONE decision");

    }
}
