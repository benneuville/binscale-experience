package fr.unice.scale.latencyaware.consumer.entity;

import fr.unice.scale.latencyaware.common.error.exception.NotFoundException;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.BalanceProcessStrategy;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.CustomDistributionStrategy;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.DistributionStrategy;
import fr.unice.scale.latencyaware.consumer.distributer.strategy.DuplicateDistributionStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

public enum ProcessStrategyMapping {
    BALANCED("balanced", new BalanceProcessStrategy()),
    DUPLICATED("duplicated", new DuplicateDistributionStrategy()),
    CUSTOM("custom", new CustomDistributionStrategy());

    public final static ProcessStrategyMapping defaultStrategy = BALANCED;
    private final Logger logger = LoggerFactory.getLogger(ProcessStrategyMapping.class);
    private final String name;
    private final DistributionStrategy strategyInstance;

    private ProcessStrategyMapping(String strategyName, DistributionStrategy strategyInstance) {
        this.name = strategyName;
        this.strategyInstance = strategyInstance;
    }

    public static ProcessStrategyMapping getByName(String name) {
        return Arrays.stream(ProcessStrategyMapping.values()).filter(w -> w.getName().equals(name)).findFirst().orElseThrow(() -> new NotFoundException(name + " not found in " + ProcessStrategyMapping.class.getName()));
    }

    public String getName() {
        return name;
    }

    public DistributionStrategy getStrategyInstance() {
        return strategyInstance;
    }
}
