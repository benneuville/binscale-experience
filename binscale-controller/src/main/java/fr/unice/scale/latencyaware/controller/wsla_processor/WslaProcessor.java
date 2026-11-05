package fr.unice.scale.latencyaware.controller.wsla_processor;

import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.graph.Graph;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;

import java.util.Map;

/**
 *
 */
public abstract class WslaProcessor {

    public abstract void processWsla(Graph<ConsumerGroup> graph, Map<ConsumerGroup, CGMetaData> datas);
}
