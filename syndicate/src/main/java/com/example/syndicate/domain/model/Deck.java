package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.CardType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//classe não é thread-safe e o lock fica na Room
public class Deck {

    private static final int COPIES_PER_TYPE = 3;
    private final List<Card> cards = new ArrayList<>();

    public Deck(){
        for (CardType type : CardType.values()){
            for (int i = 0; i<COPIES_PER_TYPE; i++){
                cards.add(new Card(type));
            }
        }

        Collections.shuffle(cards);
    }

    public int size(){
        return cards.size();
    }

    public Card draw(){

        if(cards.isEmpty()){
            throw new IllegalStateException("O deck nao possui cartas para remover");
        }
        return cards.remove(cards.size()-1);
    }

    public List<Card> draw(int count){

        if(count < 1){
            throw new IllegalArgumentException("A quantidade de cartas nao pode ser menor que 1");
        }
        if(count> cards.size()){
            throw new IllegalStateException("A quantidade de cartas nao pode ser maior que o tamanho do deck");
        }

        List<Card> result = new ArrayList<>();

        for (int i = 0; i<count; i++){
            result.add(draw());
        }

        return result;

    }

    public void returnCards(List<Card> returned){

        if(returned == null || returned.isEmpty()){
            throw new IllegalArgumentException("A lista de cartas nao pode ser vazia ou nula");
        }

        cards.addAll(returned);
        Collections.shuffle(cards);
    }

}
