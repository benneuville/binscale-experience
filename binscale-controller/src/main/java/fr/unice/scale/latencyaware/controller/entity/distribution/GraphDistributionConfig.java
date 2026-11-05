package fr.unice.scale.latencyaware.controller.entity.distribution;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GraphDistributionConfig {
    private List<EdgeDistribution> topics;

    private List<NodeDistribution> nodes;

    // the end-to-end latency WSLA defined
    private Double WSLA = .0;

    public GraphDistributionConfig() {
        this.topics = new ArrayList<>();
    }

    @JsonCreator
    public GraphDistributionConfig(@JsonProperty("topics") List<EdgeDistribution> topics,
                                   @JsonProperty("nodes") List<NodeDistribution> nodes,
                                   @JsonProperty("wsla") Double WSLA) {
        this.topics = Objects.requireNonNullElseGet(topics, ArrayList::new);
        this.nodes = nodes;
        this.WSLA = WSLA / 1000.0;
    }

    public List<EdgeDistribution> getEdges() {
        return topics;
    }


    public void setEdges(List<EdgeDistribution> topics) {
        this.topics = topics;
    }

    public List<NodeDistribution> getNodes() {
        return nodes;
    }

    public void setNodes(List<NodeDistribution> nodes) {
        this.nodes = nodes;
    }

    public Double getWSLA() {
        return WSLA;
    }

    public void setWSLA(Double WSLA) {
        this.WSLA = WSLA;
    }
}
