package fr.unice.scale.latencyaware.controller.bin_pack;

import fr.unice.scale.latencyaware.controller.constant.Action;
import fr.unice.scale.latencyaware.controller.entity.Consumer;
import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.Partition;
import fr.unice.scale.latencyaware.controller.entity.calculation.ConsumerCalculation;
import fr.unice.scale.latencyaware.controller.entity.calculation.PartitionCalculation;
import fr.unice.scale.latencyaware.controller.entity.decision.ScaleDecision;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;
import fr.unice.scale.latencyaware.controller.utils.ConsumerConverter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class BinPack {
    private static final Logger log = LogManager.getLogger(BinPack.class);

    public static ScaleDecision scaleDecisionEventConsumerWithLag(ConsumerGroup group, CGMetaData cgdata, Map<Partition, PartitionCalculation> parts) {
        double maxLagCapacity = cgdata.getDynamicMaxDrainCapacity();
        double maxArrivalRate = cgdata.getDynamicMaxAverageArrivalRate();

        double minLagCapacity = cgdata.getDynamicMinDrainCapacity();
        double minArrivalRate = cgdata.getDynamicMinAverageArrivalRate();

        List<ConsumerCalculation> upScaled = binPackAndScale(new ArrayList<>(parts.values()),
                maxLagCapacity,
                maxArrivalRate,
                PartitionCalculation::getIndexedDrainDemandUpScale,
                PartitionCalculation::getIndexedArrivalRateUpScale);
        // UP
        if (upScaled.size() > group.getAssignment().size()) {
            log.info("Binpack (UP) from {} to {}", group.getAssignment().size(), upScaled.size());
            log.info("New assignment {}", upScaled.toString());

            return new ScaleDecision(upScaled, Action.UP);
        }

        List<ConsumerCalculation> downScaled = binPackAndScale(new ArrayList<>(parts.values()),
                minLagCapacity,
                minArrivalRate,
                PartitionCalculation::getIndexedDrainDemandDownScale,
                PartitionCalculation::getIndexedArrivalRateDownScale);

        // DOWN
        if (downScaled.size() < group.getAssignment().size()) {
            log.info("Binpack (DOWN) from {} to {}", group.getAssignment().size(), downScaled.size());
            log.info("New assignment {}", downScaled.toString());
            return new ScaleDecision(downScaled, Action.DOWN);
        }

        // REASS
        if (assignmentViolatesTheSLA(parts, group, maxLagCapacity, maxArrivalRate)) {
            log.info("Binpack (REASS) {}", group.getKafkaGroupName());
            return new ScaleDecision(reassignedPartitions(new ArrayList<>(parts.values()), group), Action.REASS);
        }

        log.info("Binpack (NONE) {}", group.getKafkaGroupName());
        // NOTHING
        log.info("Assignment {}", group.getAssignment());
        return new ScaleDecision(ConsumerConverter.convert(group.getAssignment(), parts, maxLagCapacity, maxArrivalRate), Action.NONE);
    }

    public static List<ConsumerCalculation> binPackAndScale(List<PartitionCalculation> parts,
                                                            double maxLagCapacity,
                                                            double maxProcessingCapacity,
                                                            Function<PartitionCalculation, Double> getAvgLagCapacity,
                                                            Function<PartitionCalculation, Double> getAvgArrivalRate) {
        parts.sort(Collections.reverseOrder());

        int consumerCount = 1;
        List<ConsumerCalculation> consumers = new ArrayList<>();
        while (true) {
            int j;
            consumers.clear();
            for (int t = 0; t < consumerCount; t++) {
                consumers.add(new ConsumerCalculation(String.valueOf(t), maxLagCapacity, maxProcessingCapacity));
            }
            log.info("Creating {} consumers for binpack", consumerCount);

            for (j = 0; j < parts.size(); j++) {
                int i;
                consumers.sort(Collections.reverseOrder());
                PartitionCalculation currentPartCalc = parts.get(j);
                for (i = 0; i < consumerCount; i++) {
                    if (consumers.get(i).getRemainingLagCapacity() >= getAvgLagCapacity.apply(currentPartCalc)
                            && consumers.get(i).getRemainingProcessingCapacity() >= getAvgArrivalRate.apply(currentPartCalc)) {
                        consumers.get(i).assignPartition(currentPartCalc.getPartition(),
                                getAvgLagCapacity.apply(currentPartCalc),
                                getAvgArrivalRate.apply(currentPartCalc));
                        break;
                    }
                }
                if (i == consumerCount) {
                    consumerCount++;
                    break;
                }
            }
            if (j == parts.size()) break;
        }

        return consumers;
    }

    public static boolean assignmentViolatesTheSLA(Map<Partition, PartitionCalculation> parts,
                                                   ConsumerGroup group,
                                                   double maxLagCapacity,
                                                   double maxProcessingCapacity) {
        for (Consumer c : group.getAssignment()) {
            double sumProcessingCapacityRate = 0;
            double sumLag = 0;
            for (Partition p : c.getAssignedPartitions()) {
                PartitionCalculation pc = parts.get(p);
                sumLag += pc.getLag();
                sumProcessingCapacityRate += pc.getArrivalRate();
            }
            if (sumLag > maxLagCapacity || sumProcessingCapacityRate > maxProcessingCapacity)
                return true;
        }
        return false;
    }

    public static List<ConsumerCalculation> reassignedPartitions(List<PartitionCalculation> parts,
                                                                 ConsumerGroup group) {
        List<ConsumerCalculation> consumers = ConsumerConverter.convert(group.getAssignment());
        for (PartitionCalculation currentPartCalc : parts) {
            int i;
            consumers.sort(Collections.reverseOrder());
            for (i = 0; i < group.getAssignment().size(); i++) {
                if (consumers.get(i).getRemainingLagCapacity() >= currentPartCalc.getIndexedDrainDemandUpScale()
                        && consumers.get(i).getRemainingProcessingCapacity() >= currentPartCalc.getIndexedArrivalRateUpScale()) {
                    consumers.get(i).assignPartition(currentPartCalc.getPartition(),
                            currentPartCalc.getIndexedDrainDemandUpScale(),
                            currentPartCalc.getIndexedArrivalRateUpScale());
                    break;
                }
            }
        }
        return consumers;
    }
}
