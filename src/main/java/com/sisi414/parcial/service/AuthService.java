package com.sisi414.parcial.service;

import com.sisi414.parcial.common.PasswordHasher;
import com.sisi414.parcial.dto.LoginRequest;
import com.sisi414.parcial.dto.LoginResponse;
import com.sisi414.parcial.entity.Usuario;
import com.sisi414.parcial.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;

    public AuthService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public LoginResponse login(LoginRequest request) {

        Usuario usuario = usuarioRepository
                .findById(request.username().trim())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Usuario o contraseña incorrectos"
                ));

        boolean passwordCorrecta;

        try {
            passwordCorrecta = PasswordHasher.matches(
                    request.password(),
                    usuario.getPsw()
            );
        } catch (RuntimeException e) {
            passwordCorrecta = false;
        }

        if (!passwordCorrecta) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Usuario o contraseña incorrectos"
            );
        }

        return new LoginResponse(
                usuario.getUsuario(),
                usuario.getCompleto(),
                usuario.getDes(),
                usuario.getTipo(),
                usuario.getGrupo()
        );
    }
}