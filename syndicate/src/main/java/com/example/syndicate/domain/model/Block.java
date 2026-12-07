package com.example.syndicate.domain.model;

public record Block(Player blocker, Card claimed) {

    public Block {
        if (blocker == null || claimed == null) {
            throw new IllegalArgumentException("O bloqueador e a carta nao podem ser nulos");
        }
    }
}
