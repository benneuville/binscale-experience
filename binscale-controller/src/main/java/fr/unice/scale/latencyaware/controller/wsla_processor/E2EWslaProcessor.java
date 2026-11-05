package fr.unice.scale.latencyaware.controller.wsla_processor;

import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.graph.BranchingFactor;
import fr.unice.scale.latencyaware.controller.entity.graph.Graph;
import fr.unice.scale.latencyaware.controller.entity.graph.Vertex;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;

import java.util.*;

public class E2EWslaProcessor extends WslaProcessor {
    @Override
    public void processWsla(Graph<ConsumerGroup> graph, Map<ConsumerGroup, CGMetaData> datas) {
        if (graph == null || datas == null || datas.isEmpty()) {
            return;
        }

        List<Vertex<ConsumerGroup>> vertices = graph.topologicalSort();
        Map<Vertex<ConsumerGroup>, Double> weights = new HashMap<>();
        Map<Vertex<ConsumerGroup>, Integer> componentByVertex = new HashMap<>();
        Map<Vertex<ConsumerGroup>, Double> longestPathToVertex = new HashMap<>();
        Map<Integer, Double> longestPathByComponent = new HashMap<>();

        // Weight Computation
        for (Vertex<ConsumerGroup> vertex : vertices) {
            CGMetaData data = datas.get(vertex.getGroup());
            double processingRate = data.getConsumerGroupDynamicProcessingCapacity();
            double emissionTime = data.getEmissionTime();
            double processingTime = 1.0 / processingRate;
            weights.put(vertex, processingTime + emissionTime);
        }

        // Mark different DAG if so
        int componentId = 0;
        Set<Vertex<ConsumerGroup>> visited = new HashSet<>();
        for (Vertex<ConsumerGroup> vertex : vertices) {
            if (visited.contains(vertex)) {
                continue;
            }
            Queue<Vertex<ConsumerGroup>> queue = new ArrayDeque<>();
            queue.add(vertex);
            visited.add(vertex);
            while (!queue.isEmpty()) {
                Vertex<ConsumerGroup> current = queue.remove();
                componentByVertex.put(current, componentId);
                graph.getChildVertices(current)
                        .forEach(neighbor -> addToComponent(neighbor, visited, queue));
                graph.getDirectParent(current).stream()
                        .map(BranchingFactor::getVertex)
                        .forEach(neighbor -> addToComponent(neighbor, visited, queue));
            }
            componentId++;
        }

        // Longest path
        Map<Vertex<ConsumerGroup>, Integer> inDegree = new HashMap<>();
        Queue<Vertex<ConsumerGroup>> ready = new ArrayDeque<>();
        for (Vertex<ConsumerGroup> vertex : vertices) {
            int degree = graph.getDirectParent(vertex).size();
            inDegree.put(vertex, degree);
            longestPathToVertex.put(vertex, weights.get(vertex));
            if (degree == 0) {
                ready.add(vertex);
            }
        }

        int visitedCount = 0;
        while (!ready.isEmpty()) {
            Vertex<ConsumerGroup> current = ready.remove();
            visitedCount++;
            int currentComponent = componentByVertex.get(current);
            longestPathByComponent.merge(currentComponent, longestPathToVertex.get(current), Math::max);

            for (BranchingFactor<ConsumerGroup> childBranch : graph.getChildBranchingFactors(current)) {
                Vertex<ConsumerGroup> child = childBranch.getVertex();
                longestPathToVertex.merge(child,
                        longestPathToVertex.get(current) + weights.get(child),
                        Math::max);
                int remainingParents = inDegree.compute(child, (ignored, degree) -> degree - 1);
                if (remainingParents == 0) {
                    ready.add(child);
                }
            }
        }
        if (visitedCount != vertices.size()) {
            throw new IllegalStateException("Cannot compute end-to-end WSLA for a graph containing a cycle");
        }

        double globalWsla = graph.getWsla();
        for (Vertex<ConsumerGroup> vertex : vertices) {
            CGMetaData data = datas.get(vertex.getGroup());
            if (data == null) {
                continue;
            }
            double longestPath = longestPathByComponent.get(componentByVertex.get(vertex));
            double wsla = longestPath > 0.0
                    ? globalWsla * weights.get(vertex) / longestPath
                    : 0.0;
            data.setWsla(wsla);
        }
    }

    private void addToComponent(Vertex<ConsumerGroup> vertex,
                                Set<Vertex<ConsumerGroup>> visited,
                                Queue<Vertex<ConsumerGroup>> queue) {
        if (visited.add(vertex)) {
            queue.add(vertex);
        }
    }
}
