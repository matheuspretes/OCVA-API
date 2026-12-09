package br.cefetmg.ocva.dto;

import lombok.Getter;
import lombok.Setter;

// Login e senha vão no corpo da requisição (nunca na URL, que fica salva em históricos e logs)
@Getter
@Setter
public class LoginRequestDTO {
    private String login;
    private String senha;
}
