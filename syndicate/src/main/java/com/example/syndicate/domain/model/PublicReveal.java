package com.example.syndicate.domain.model;

public record PublicReveal(Player owner, Card card) {

    public PublicReveal{
        if(owner == null || card == null){
            throw new IllegalArgumentException("O jogador e a carta nao podem ser nulos");
        }
    }
}
