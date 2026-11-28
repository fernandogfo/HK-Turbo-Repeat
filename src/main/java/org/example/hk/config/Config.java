package org.example.hk.config;

import java.util.Set;

/** Configuração imutável carregada no início da execução. */
public record Config(
        int toggleVk,
        Set<Integer> excludedVks,
        Set<Integer> modifierComboVks,
        Set<Integer> repeatVks,
        int intervalMs,
        int holdMs,
        int jitterMs,
        boolean logEnabled,
        boolean soundEnabled,
        int maxConcurrentKeys
) {
    public Config {
        excludedVks = Set.copyOf(excludedVks);
        modifierComboVks = Set.copyOf(modifierComboVks);
        repeatVks = Set.copyOf(repeatVks);
    }
}
