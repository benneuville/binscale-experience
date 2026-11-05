package fr.unice.scale.latencyaware.controller.wsla_processor;

import java.util.function.Supplier;

public enum WslaModeMapper {
    LOCAL("local", StaticLocalWslaProcessor::new),
    E2E("e2e", E2EWslaProcessor::new);

    private final String name;
    private final Supplier<WslaProcessor> wslaProcessorSupplier;

    WslaModeMapper(String name, Supplier<WslaProcessor> wslaProcessorSupplier) {
        this.name = name;
        this.wslaProcessorSupplier = wslaProcessorSupplier;
    }

    public static WslaModeMapper getByName(String name) {
        for (WslaModeMapper strategy : WslaModeMapper.values()) {
            if (strategy.name.equalsIgnoreCase(name)) {
                return strategy;
            }
        }
        return null;
    }

    public String getName() {
        return name;
    }

    public WslaProcessor getProcessor() {
        return wslaProcessorSupplier.get();
    }
}
