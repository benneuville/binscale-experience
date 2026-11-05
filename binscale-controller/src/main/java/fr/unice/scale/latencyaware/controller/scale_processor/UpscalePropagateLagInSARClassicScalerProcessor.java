package fr.unice.scale.latencyaware.controller.scale_processor;

import fr.unice.scale.latencyaware.controller.constant.Action;
import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.decision.ScaleDecision;
import fr.unice.scale.latencyaware.controller.entity.graph.BranchingFactor;
import fr.unice.scale.latencyaware.controller.entity.graph.Graph;
import fr.unice.scale.latencyaware.controller.entity.graph.Vertex;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;
import fr.unice.scale.latencyaware.controller.entity.meta_data.PartitionMetaData;
import fr.unice.scale.latencyaware.controller.entity.meta_data.PropagatedMetaData;

import java.util.Map;

public class UpscalePropagateLagInSARClassicScalerProcessor extends SeparateArrivalRateClassicScalerProcessor {

    /**
     * This method is used to compute and repropagate the lag of the target consumer group to each of its children and applying this with the Branching Factor
     *
     * @param graph
     * @param cgdatas
     * @param sourceMetaDataNode
     * @param targetDecision
     */
    @Override
    protected void recomputeAfterScaleDecision(Graph<ConsumerGroup> graph, Map<ConsumerGroup, CGMetaData> cgdatas, CGMetaData sourceMetaDataNode, ScaleDecision targetDecision) {
        if (targetDecision.getAction().equals(Action.UP)) {
            propagateLag(graph, cgdatas, sourceMetaDataNode, sourceMetaDataNode.getLag());
        }
    }

    private void propagateLag(Graph<ConsumerGroup> graph, Map<ConsumerGroup, CGMetaData> cgdatas, CGMetaData sourceMetaDataNode, double lag) {
        for (Vertex<ConsumerGroup> child : graph.getChildVertices(sourceMetaDataNode.getConsumerGroup().getConsumerName())) {
            CGMetaData childData = cgdatas.get(child.getGroup());
            BranchingFactor<ConsumerGroup> bf = graph.getBranchingFactor(
                            graph.getVertex(sourceMetaDataNode.getConsumerGroup().getGroupName()), child)
                    .orElse(new BranchingFactor<>(null, 0.));
            double propagatedLag = lag * bf.getFactor();

            childData.setPropagatedLag(sourceMetaDataNode.getConsumerGroup(), propagatedLag);
            for (Map.Entry<ConsumerGroup, PropagatedMetaData> entry : sourceMetaDataNode.getPropagatedMetaData().entrySet()) {
                if (entry.getValue().getLag() > 0)
                    childData.setPropagatedLag(entry.getKey(), entry.getValue().getLag() * bf.getFactor());
            }
        }
    }

    @Override
    protected double getArrivalRateForPartitionCalculation(CGMetaData data, PartitionMetaData partitionMetaData) {
        return data.getAvgParentArrivalRate() + partitionMetaData.getTotalExternalArrivalRate() + data.getAvgMaxPropagatedLag();
    }
}
