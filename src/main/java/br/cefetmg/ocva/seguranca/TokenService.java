package br.cefetmg.ocva.seguranca;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Date;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import br.cefetmg.ocva.model.Musico;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Gera e confere o token (JWT) que o site manda em cada requisição depois do login.
 *
 * A chave vem da variável de ambiente JWT_SECRET (configurada no Render, com pelo menos 32 caracteres).
 * Sem ela, uma chave aleatória é criada ao ligar a API: funciona, mas todos precisam entrar de novo
 * sempre que a API reinicia.
 */
@Service
public class TokenService {

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final Duration VALIDADE = Duration.ofDays(7);

    private final SecretKey chave;

    public TokenService(@Value("${JWT_SECRET:}") String segredo) {
        if (segredo == null || segredo.length() < 32) {
            log.warn("JWT_SECRET não configurada (ou com menos de 32 caracteres): usando uma chave temporária.");
            byte[] aleatoria = new byte[64];
            new SecureRandom().nextBytes(aleatoria);
            this.chave = Keys.hmacShaKeyFor(aleatoria);
        } else {
            this.chave = Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8));
        }
    }

    public String gerar(Musico musico) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(musico.getId()))
                .claim("tipo", musico.getTipo() == null ? "" : musico.getTipo().toLowerCase())
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + VALIDADE.toMillis()))
                .signWith(chave)
                .compact();
    }

    /** Devolve o usuário do token, ou null se o token for inválido ou estiver vencido. */
    public UsuarioLogado ler(String token) {
        try {
            Claims dados = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            return new UsuarioLogado(Long.valueOf(dados.getSubject()), dados.get("tipo", String.class));
        } catch (Exception e) {
            return null;
        }
    }
}
