package com.example.syndicate.domain.model;

public record Block(Player blocker, Card claimed, boolean aegis) {

    public Block {
        if (blocker == null || claimed == null) {
            throw new IllegalArgumentException("O bloqueador e a carta nao podem ser nulos");
        }
    }

    public Block(Player blocker, Card claimed) {
        this(blocker, claimed, false);
    }
}