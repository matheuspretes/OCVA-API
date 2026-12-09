package br.cefetmg.ocva.seguranca;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Quem está fazendo a requisição, lido do token pelo {@link FiltroAutenticacao}.
 */
public record UsuarioLogado(Long id, String tipo) {

    static final String ATRIBUTO = "usuarioLogado";

    public boolean ehDiretoria() {
        return "diretoria".equalsIgnoreCase(tipo);
    }

    // Maestro ou diretoria: cuidam da agenda, dos avisos e das partituras
    public boolean ehEquipe() {
        return ehDiretoria() || "maestro".equalsIgnoreCase(tipo);
    }

    public boolean eh(Long outroId) {
        return outroId != null && outroId.equals(id);
    }

    /** Usuário da requisição atual (null nas rotas públicas). */
    public static UsuarioLogado da(HttpServletRequest requisicao) {
        return (UsuarioLogado) requisicao.getAttribute(ATRIBUTO);
    }
}
