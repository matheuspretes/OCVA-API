package br.cefetmg.ocva.seguranca;

import java.io.IOException;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.repository.MusicoRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Confere o token de cada requisição e quem pode fazer o quê.
 *
 * - Sem login: entrar, se cadastrar e conferir login/código de acesso.
 * - Qualquer usuário logado: ver tudo, responder às enquetes, marcar a própria presença,
 *   editar os próprios dados e cuidar das próprias notificações.
 * - Maestro e diretoria: marcar, editar e apagar encontros, ensaios, eventos, avisos e partituras.
 * - Diretoria: códigos de acesso e editar ou excluir outros usuários.
 *
 * O usuário é lido do banco a cada requisição: quem for desativado perde o acesso na hora.
 */
@Component
public class FiltroAutenticacao extends OncePerRequestFilter {

    private static final AntPathMatcher CAMINHO = new AntPathMatcher();

    private final TokenService tokenService;
    private final MusicoRepository musicoRepository;

    public FiltroAutenticacao(TokenService tokenService, MusicoRepository musicoRepository) {
        this.tokenService = tokenService;
        this.musicoRepository = musicoRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String metodo = requisicao.getMethod();
        String caminho = requisicao.getRequestURI();

        if (!caminho.startsWith("/api/") || "OPTIONS".equals(metodo) || ehPublica(metodo, caminho)) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }

        UsuarioLogado usuario = lerUsuario(requisicao.getHeader("Authorization"));
        if (usuario == null) {
            responderErro(resposta, 401, "Faça login para continuar.");
            return;
        }
        if (!podeAcessar(metodo, caminho, usuario)) {
            responderErro(resposta, 403, "Você não tem permissão para fazer isso.");
            return;
        }

        requisicao.setAttribute(UsuarioLogado.ATRIBUTO, usuario);
        cadeia.doFilter(requisicao, resposta);
    }

    // ---------- Rotas sem login ----------

    private static boolean ehPublica(String metodo, String caminho) {
        return (metodo.equals("POST") && (caminho.equals("/api/v1/musicos/login") || caminho.equals("/api/v1/musicos")))
                || (metodo.equals("GET") && (combina("/api/v1/musicos/verificar/*", caminho)
                        || combina("/api/v1/codigos-acesso/verificar/*", caminho)
                        || caminho.equals("/api/v1/notificacoes/status")));
    }

    // ---------- Quem pode o quê ----------

    private static boolean podeAcessar(String metodo, String caminho, UsuarioLogado usuario) {
        // Consultas: qualquer usuário logado (menos a lista de códigos de acesso)
        if (metodo.equals("GET")) {
            return !caminho.startsWith("/api/v1/codigos-acesso") || usuario.ehDiretoria();
        }

        // Respostas às enquetes e presença: a própria pessoa, ou maestro/diretoria para qualquer músico
        Map<String, String> partes = extrair(caminho,
                "/api/v1/encontros/*/interesse/{musicoId}",
                "/api/v1/eventos-marcados/*/interesse/{musicoId}",
                "/api/v1/ensaios/*/presenca/{musicoId}",
                "/api/v1/eventos/*/presenca/{musicoId}",
                "/api/v1/notificacoes/teste/{musicoId}");
        if (partes != null) {
            return usuario.ehEquipe() || usuario.eh(Long.valueOf(partes.get("musicoId")));
        }

        // Notificações do próprio aparelho (o controller confere que é o próprio usuário)
        if (caminho.startsWith("/api/v1/notificacoes/dispositivos")) {
            return true;
        }

        // Dados do próprio usuário: o MusicoController confere quem é quem
        if (caminho.equals("/api/v1/musicos") && metodo.equals("PUT")) {
            return true;
        }
        Map<String, String> musico = extrair(caminho, "/api/v1/musicos/{id}");
        if (musico != null && metodo.equals("DELETE")) {
            return usuario.ehDiretoria() || usuario.eh(Long.valueOf(musico.get("id")));
        }

        // Códigos de acesso: só a diretoria (validar um código é do próprio usuário)
        if (caminho.startsWith("/api/v1/codigos-acesso")) {
            return caminho.equals("/api/v1/codigos-acesso/validar") || usuario.ehDiretoria();
        }

        // Todo o resto que altera dados: maestro ou diretoria
        return usuario.ehEquipe();
    }

    // ---------- Auxiliares ----------

    private UsuarioLogado lerUsuario(String cabecalho) {
        if (cabecalho == null || !cabecalho.startsWith("Bearer ")) {
            return null;
        }
        UsuarioLogado doToken = tokenService.ler(cabecalho.substring(7).trim());
        if (doToken == null) {
            return null;
        }
        Musico musico = musicoRepository.findById(doToken.id()).orElse(null);
        if (musico == null || !musico.estaAtivo()) {
            return null;
        }
        return new UsuarioLogado(musico.getId(), musico.getTipo() == null ? "" : musico.getTipo().toLowerCase());
    }

    private static boolean combina(String modelo, String caminho) {
        return CAMINHO.match(modelo, caminho);
    }

    private static Map<String, String> extrair(String caminho, String... modelos) {
        for (String modelo : modelos) {
            if (CAMINHO.match(modelo, caminho)) {
                try {
                    Map<String, String> partes = CAMINHO.extractUriTemplateVariables(modelo, caminho);
                    Long.valueOf(partes.values().iterator().next());
                    return partes;
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    // Resposta de erro com CORS liberado, para o site conseguir ler a mensagem
    private static void responderErro(HttpServletResponse resposta, int status, String mensagem) throws IOException {
        resposta.setStatus(status);
        resposta.setHeader("Access-Control-Allow-Origin", "*");
        resposta.setContentType("application/json;charset=UTF-8");
        resposta.getWriter().write("{\"status\":" + status + ",\"message\":\"" + mensagem + "\"}");
    }
}
