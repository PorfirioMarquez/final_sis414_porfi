package com.sisi414.parcial.dto;

public record LoginResponse(
        String usuario,
        String completo,
        String des,
        Boolean tipo,
        String grupo
) {
}