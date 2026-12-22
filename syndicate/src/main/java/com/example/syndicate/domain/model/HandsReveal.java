package com.example.syndicate.domain.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fotografia das maos ocultas que um jogador viu (SABOTAGEM_DE_DADOS).
 * Dado sensivel: so o {@code viewer} pode receber este conteudo.
 * O mapa e as listas sao copias imutaveis, e o toString nao expoe as cartas.
 */
public record HandsReveal(Player viewer, Map<Player, List<Card>> hands) {

    public HandsReveal {
        if (viewer == null || hands == null) {
            throw new IllegalArgumentException("O observador e as maos nao podem ser nulos");
        }
        if (hands.isEmpty()) {
            throw new IllegalArgumentException("As maos reveladas nao podem estar vazias");
        }
        if (hands.containsKey(viewer)) {
            throw new IllegalArgumentException("O observador nao pode estar entre as maos reveladas");
        }

        Map<Player, List<Card>> copy = new HashMap<>();
        for (Map.Entry<Player, List<Card>> entry : hands.entrySet()) {
            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        hands = Map.copyOf(copy);
    }

    @Override
    public String toString() {
        return "HandsReveal[viewer=" + viewer.getName() + ", hands=<ocultas>]";
    }
}
