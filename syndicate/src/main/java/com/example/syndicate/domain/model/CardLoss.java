package com.example.syndicate.domain.model;

public record CardLoss(Player loser, Outcome outcome) {

    public enum Outcome {END_TURN, APPLY_ACTION, PROCEED_TO_BLOCK, END_TURN_THEN_AEGIS}

    public CardLoss {
        if (loser == null || outcome == null) {
            throw new IllegalArgumentException("Quem perde a carta e o desfecho sao obrigatorios");
        }
    }
}
