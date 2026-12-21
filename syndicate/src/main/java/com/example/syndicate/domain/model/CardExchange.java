package com.example.syndicate.domain.model;

public record CardExchange(Player player, int keep) {

    public CardExchange{
        if(player == null || keep < 1){
            throw new IllegalArgumentException("O jogador nao pode ser nulo e a quantidade de cartas nao pode ser menor que 1");
        }
    }
}
