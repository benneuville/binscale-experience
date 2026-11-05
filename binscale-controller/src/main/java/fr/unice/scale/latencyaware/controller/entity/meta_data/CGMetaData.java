package fr.unice.scale.latencyaware.controller.entity.meta_data;

import fr.unice.scale.latencyaware.controller.entity.Consumer;
import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.Partition;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import static fr.unice.scale.latencyaware.controller.entity.meta_data.PropagatedMetaData.DEFAULT_PROPAGATED_MD;

public class CGMetaData {
    private ConsumerGroup consumerGroup;
    private Double wsla;
    private Double emissionTime;

    private Map<Partition, PartitionMetaData> partitionsMetaData = new HashMap<>();
    private Map<Consumer, ConsumerMetaData> consumersMetaData = new HashMap<>();
    private Map<ConsumerGroup, PropagatedMetaData> propagatedMetaData = new HashMap<>();

    public CGMetaData(ConsumerGroup consumerGroup, double rebalancingTime, double ttsConsumer) {
        this.consumerGroup = consumerGroup;
        for (Partition p : consumerGroup.getTopicPartitions()) {
            partitionsMetaData.put(p, new PartitionMetaData(p, rebalancingTime, ttsConsumer));
        }

        for (Consumer c : consumerGroup.getAssignment()) {
            consumersMetaData.put(c, new ConsumerMetaData(c, 0));
        }
        //By default, set it at the static value
        this.wsla = consumerGroup.getStaticLocalWsla();
        this.emissionTime = 0.;
    }

    public double getLag() { // lag requested by partition is the rate during DI
        return partitionsMetaData.values().stream().map(PartitionMetaData::getLag).reduce(0L, Long::sum);
    }

    public Map<ConsumerGroup, PropagatedMetaData> getPropagatedMetaData() {
        return propagatedMetaData;
    }

    public double getWsla() {
        return wsla;
    }

    public void setWsla(double wsla) {
        this.wsla = wsla;
    }

    public double getDynamicWsla() {
        return wsla;
    }

    public double getTBudget() {
        return wsla - 1 / getConsumerGroupDynamicProcessingCapacity() - emissionTime;
    }

    public Double getEmissionTime() {
        return emissionTime;
    }

    public void setEmissionTime(double emissionTime) {
        this.emissionTime = emissionTime;
    }

    public double getAvgTotalInputArrivalRate() {
        if (partitionsMetaData.isEmpty()) {
            return 0.0;
        }
        return getTotalInputArrivalRate() / partitionsMetaData.size();
    }

    public double getAvgTotalExternalArrivalRate() {
        if (partitionsMetaData.isEmpty()) {
            return 0.0;
        }
        return getTotalExternalArrivalRate() / partitionsMetaData.size();
    }

    public double getAvgLag() {
        if (partitionsMetaData.isEmpty()) {
            return 0.0;
        }
        return getLag() / partitionsMetaData.size();
    }

    public Map<Consumer, ConsumerMetaData> getConsumersMetaData() {
        return consumersMetaData;
    }

    public void setConsumersMetaData(Map<Consumer, ConsumerMetaData> consumersMetaData) {
        this.consumersMetaData = consumersMetaData;
    }

    public ConsumerMetaData getConsumerMetaData(Consumer consumer) {
        return consumersMetaData.get(consumer);
    }

    public double getParentArrivalRate() {
        return this.propagatedMetaData.values().stream().reduce(0.0, (sum, md) -> sum + md.getArrivalRate(), Double::sum);
    }

    public double getAvgParentArrivalRate() {
        if (partitionsMetaData.isEmpty()) {
            return 0.0;
        }
        return this.getParentArrivalRate() / partitionsMetaData.size();
    }

    public void setParentArrivalRate(ConsumerGroup cg, double arrivalRate) {
        this.propagatedMetaData.put(cg, new PropagatedMetaData(cg, arrivalRate, this.propagatedMetaData.getOrDefault(cg, DEFAULT_PROPAGATED_MD).getLag()));
    }

    public double getTotalMaxPropagatedLag() {
        return this.propagatedMetaData.values().stream().max(Comparator.comparingDouble(PropagatedMetaData::getLag)).orElse(DEFAULT_PROPAGATED_MD).getLag();
    }

    public double getAvgMaxPropagatedLag() {
        return this.propagatedMetaData.values().stream().max(Comparator.comparingDouble(PropagatedMetaData::getLag)).orElse(DEFAULT_PROPAGATED_MD).getLag() / this.partitionsMetaData.size();
    }

    public void setPropagatedLag(ConsumerGroup cg, double lag) {
        this.propagatedMetaData.put(cg, new PropagatedMetaData(cg, this.propagatedMetaData.getOrDefault(cg, DEFAULT_PROPAGATED_MD).getArrivalRate(), lag));
    }

    public ConsumerGroup getConsumerGroup() {
        return consumerGroup;
    }

    public void setConsumerGroup(ConsumerGroup consumerGroup) {
        this.consumerGroup = consumerGroup;
    }

    public Map<Partition, PartitionMetaData> getPartitionsMetaData() {
        return partitionsMetaData;
    }

    public void setPartitionsMetaData(Map<Partition, PartitionMetaData> partitionsMetaData) {
        this.partitionsMetaData = partitionsMetaData;
    }

    public PartitionMetaData getPartitionMetaData(Partition partition) {
        return partitionsMetaData.get(partition);
    }

    public PartitionMetaData getPartitionMetaData(int partitionId) {
        for (Partition p : partitionsMetaData.keySet()) {
            if (p.getId() == partitionId) {
                return partitionsMetaData.get(p);
            }
        }
        return null;
    }

    public void setPartitionMetaData(Partition partition, PartitionMetaData metaData) {
        this.partitionsMetaData.put(partition, metaData);
    }

    public Double getTotalInputArrivalRate() {
        return this.partitionsMetaData.values().stream().map(PartitionMetaData::getTotalInputArrivalRate).reduce(0.0, Double::sum);
    }

    public Double getTotalExternalArrivalRate() {
        return this.partitionsMetaData.values().stream().map(PartitionMetaData::getTotalExternalArrivalRate).reduce(0.0, Double::sum);
    }

    public void resetParentalArrivalRate() {
        this.propagatedMetaData = new HashMap<>();
    }

    public double getFallBackMaxDrainCapacity() {
        return this.consumerGroup.getProcessingRateFallBack() * this.getDynamicWsla() * this.getConsumerGroup().getFup();
    }

    public double getFallBackMaxAverageArrivalRate() {
        return this.consumerGroup.getProcessingRateFallBack() * this.getConsumerGroup().getFup();
    }

    public double getFallBackMinDrainCapacity() {
        return this.consumerGroup.getProcessingRateFallBack() * this.getDynamicWsla() * this.getConsumerGroup().getFdown();
    }

    public double getFallBackMinAverageArrivalRate() {
        return this.consumerGroup.getProcessingRateFallBack() * this.getConsumerGroup().getFdown();
    }

    public double getConsumerGroupDynamicProcessingCapacity() {
        double avgProcessingRate = this.consumersMetaData.values().stream().map(ConsumerMetaData::getDynamicProcessingCapacity).filter(d -> d > 0).reduce(0.0, Double::sum) / this.consumersMetaData.size();
        if (avgProcessingRate > 0)
            this.consumerGroup.setProcessingRateFallBack(avgProcessingRate);
        return this.consumerGroup.getProcessingRateFallBack();
    }

    public double getDynamicMaxDrainCapacity() {
        return getTBudget() * this.getConsumerGroupDynamicProcessingCapacity() * this.getConsumerGroup().getFup();
    }

    public double getDynamicMaxAverageArrivalRate() {
        return getConsumerGroupDynamicProcessingCapacity() * this.getConsumerGroup().getFup();
    }

    public double getDynamicMinDrainCapacity() {
        return getTBudget() * this.getConsumerGroupDynamicProcessingCapacity() * this.getConsumerGroup().getFdown();
    }

    public double getDynamicMinAverageArrivalRate() {
        return getConsumerGroupDynamicProcessingCapacity() * this.getConsumerGroup().getFdown();
    }

    @Override
    public String toString() {
        return "ConsumerGroupMetaData{" +
                "consumerGroup=" + consumerGroup.getGroupName() +
                ", partitionsMetaData=" + partitionsMetaData +
                ", consumersMetaData=" + consumersMetaData +
                ", parentArrivalRate=" + getParentArrivalRate() +
                '}';
    }
}
