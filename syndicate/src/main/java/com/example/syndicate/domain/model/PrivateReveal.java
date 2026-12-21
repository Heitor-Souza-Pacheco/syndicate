package com.example.syndicate.domain.model;

public record PrivateReveal(Player viewer, Player owner, Card card) {

    public PrivateReveal{
        if(viewer == null || owner == null || card == null){
            throw new IllegalArgumentException("Nenhum dos enuns podem ser nulos");
        }

        if(viewer == owner){
            throw new IllegalArgumentException("Ninguem espiona a propria mao");
        }
    }
}
