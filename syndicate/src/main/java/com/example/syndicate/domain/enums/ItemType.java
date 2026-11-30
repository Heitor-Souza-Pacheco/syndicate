package com.example.syndicate.domain.enums;

public enum ItemType {
    ESCUDO_BIOMETRICO(3),
    INFORMANTE_ANONIMO(2),
    INJETOR_ADRENALINA(4);

    private final int cost;

    ItemType(int cost){
        this.cost = cost;
    }

    public int getCost() {
        return cost;
    }
}
