package br.cefetmg.ocva.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// Resposta do login: o token (vai em todas as próximas requisições) e os dados do usuário
@Getter
@AllArgsConstructor
public class LoginResponseDTO {
    private final String token;
    private final MusicoResponseDTO usuario;
}
