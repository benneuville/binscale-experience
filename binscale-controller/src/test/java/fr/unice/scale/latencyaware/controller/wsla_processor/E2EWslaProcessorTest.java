package fr.unice.scale.latencyaware.controller.wsla_processor;

import fr.unice.scale.latencyaware.controller.MockConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.ConsumerGroup;
import fr.unice.scale.latencyaware.controller.entity.graph.Graph;
import fr.unice.scale.latencyaware.controller.entity.meta_data.CGMetaData;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class E2EWslaProcessorTest {

    private final E2EWslaProcessor processor = new E2EWslaProcessor();

    @Test
    void allocatesWslaUsingWeightedLongestPathRatherThanPathLength() {
        Graph<ConsumerGroup> graph = new Graph<>();
        graph.setWsla(100.0);

        ConsumerGroup root = addGroup(graph, "root");
        ConsumerGroup slow = addGroup(graph, "slow");
        ConsumerGroup light1 = addGroup(graph, "light-1");
        ConsumerGroup light2 = addGroup(graph, "light-2");
        ConsumerGroup light3 = addGroup(graph, "light-3");

        graph.addEdge(root.getName(), slow.getName(), 1.0);
        graph.addEdge(root.getName(), light1.getName(), 1.0);
        graph.addEdge(light1.getName(), light2.getName(), 1.0);
        graph.addEdge(light2.getName(), light3.getName(), 1.0);

        Map<ConsumerGroup, CGMetaData> data = new HashMap<>();
        data.put(root, metadata(root, 1.0, 0.5));
        data.put(slow, metadata(slow, 5.5, 0.5));
        data.put(light1, metadata(light1, 0.1, 0.2));
        data.put(light2, metadata(light2, 0.1, 0.2));
        data.put(light3, metadata(light3, 0.1, 0.2));

        processor.processWsla(graph, data);

        assertEquals(100.0 * 1.5 / 32.1, data.get(root).getWsla(), 0.0001);
        assertEquals(100.0 * (1.0 / 5.5 + 0.5) / 32.1, data.get(slow).getWsla(), 0.0001);
        assertEquals(100.0 * 10.2 / 32.1, data.get(light1).getWsla(), 0.0001);
        assertEquals(100.0 * 10.2 / 32.1, data.get(light2).getWsla(), 0.0001);
        assertEquals(100.0 * 10.2 / 32.1, data.get(light3).getWsla(), 0.0001);
        assertEquals(100.0,
                data.get(root).getWsla() + data.get(light1).getWsla()
                        + data.get(light2).getWsla() + data.get(light3).getWsla(),
                0.0001);
    }

    @Test
    void computesLongestPathSeparatelyForEachDisconnectedDagUsingSameGlobalWsla() {
        Graph<ConsumerGroup> graph = new Graph<>();
        graph.setWsla(100.0);

        ConsumerGroup first = addGroup(graph, "first");
        ConsumerGroup second = addGroup(graph, "second");
        ConsumerGroup third = addGroup(graph, "third");
        ConsumerGroup fourth = addGroup(graph, "fourth");
        graph.addEdge(first.getName(), second.getName(), 1.0);
        graph.addEdge(third.getName(), fourth.getName(), 1.0);

        Map<ConsumerGroup, CGMetaData> data = new HashMap<>();
        data.put(first, metadata(first, 2.0, 0.5));
        data.put(second, metadata(second, 3.0, 0.5));
        data.put(third, metadata(third, 3.0, 1.0));
        data.put(fourth, metadata(fourth, 1.0, 0.5));

        processor.processWsla(graph, data);

        assertEquals(100.0 * 1.0 / (1.0 + 1.0 / 3.0 + 0.5), data.get(first).getWsla(), 0.0001);
        assertEquals(100.0 * (1.0 / 3.0 + 0.5) / (1.0 + 1.0 / 3.0 + 0.5), data.get(second).getWsla(), 0.0001);
        assertEquals(100.0 * (1.0 / 3.0 + 1.0) / (1.0 / 3.0 + 1.0 + 1.5), data.get(third).getWsla(), 0.0001);
        assertEquals(100.0 * 1.5 / (1.0 / 3.0 + 1.0 + 1.5), data.get(fourth).getWsla(), 0.0001);
    }

    @Test
    void selectsHeavierBranchWhenDagPathsHaveDifferentProcessingTimes() {
        Graph<ConsumerGroup> graph = new Graph<>();
        graph.setWsla(100.0);

        ConsumerGroup a = addGroup(graph, "A");
        ConsumerGroup b = addGroup(graph, "B");
        ConsumerGroup c = addGroup(graph, "C");
        ConsumerGroup d = addGroup(graph, "D");
        ConsumerGroup e = addGroup(graph, "E");

        graph.addEdge(a.getName(), b.getName(), 1.0);
        graph.addEdge(b.getName(), c.getName(), 1.0);
        graph.addEdge(b.getName(), d.getName(), 1.0);
        graph.addEdge(c.getName(), e.getName(), 1.0);
        graph.addEdge(d.getName(), e.getName(), 1.0);

        Map<ConsumerGroup, CGMetaData> data = new HashMap<>();
        data.put(a, metadata(a, 1.0, 0.5));
        data.put(b, metadata(b, 2.0, 0.5));
        data.put(c, metadata(c, 2.0, 0.5));
        data.put(d, metadata(d, 5.0, 0.5));
        data.put(e, metadata(e, 0.2, 0.5));

        processor.processWsla(graph, data);

        assertEquals(100.0 * 1.5 / 9.0, data.get(a).getWsla(), 0.0001);
        assertEquals(100.0 * 1.0 / 9.0, data.get(b).getWsla(), 0.0001);
        assertEquals(100.0 * 1.0 / 9.0, data.get(c).getWsla(), 0.0001);
        assertEquals(100.0 * 0.7 / 9.0, data.get(d).getWsla(), 0.0001);
        assertEquals(100.0 * 5.5 / 9.0, data.get(e).getWsla(), 0.0001);

        assertEquals(graph.getWsla(),
                data.get(a).getWsla() + data.get(b).getWsla()
                        + data.get(c).getWsla() + data.get(e).getWsla(),
                0.0001);
    }

    private ConsumerGroup addGroup(Graph<ConsumerGroup> graph, String name) {
        ConsumerGroup group = new MockConsumerGroup(name, 1, 1);
        graph.addVertex(group.getName(), group);
        return group;
    }

    private CGMetaData metadata(ConsumerGroup group, double processingRate, double emissionTime) {
        CGMetaData metadata = new CGMetaData(group, 0.0, 0.0);
        metadata.getConsumersMetaData().values().forEach(
                consumerMetadata -> consumerMetadata.setDynamicProcessingCapacity(processingRate));
        metadata.setEmissionTime(emissionTime);
        return metadata;
    }
}
