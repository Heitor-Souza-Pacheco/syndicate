package com.example.syndicate.service;

import com.example.syndicate.domain.model.Room;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RoomRegistry {

    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 5;
    private static final int MAX_ATTEMPTS = 10;

    private final ConcurrentHashMap<String, Room> rooms = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    private String generateCode(){

        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++){
            int indice = random.nextInt(ALPHABET.length());
            resultado.append(ALPHABET.charAt(indice));
        }

        return resultado.toString();
    }

    private String normalize(String code){
        return code.trim().toUpperCase();
    }

    public Room createRoom(){

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++){
            String code = generateCode();
            Room room = new Room(code);
            Room existing = rooms.putIfAbsent(code, room);

            if(existing == null){
                return room;
            }
        }
        throw new IllegalStateException("Nao foi possivel criar a sala");
    }

    public Optional<Room> find(String code){

        if(code == null || code.isBlank()){
            return Optional.empty();
        }

        String normalCode = normalize(code);
        return Optional.ofNullable(rooms.get(normalCode));
    }

    public void remove(String code){

        if(code == null || code.isBlank()){
            throw new IllegalArgumentException("O codigo precisa estar presente");
        }

        String normalCode = normalize(code);
        rooms.remove(normalCode);
    }

    public int size(){
        return rooms.size();
    }
}
