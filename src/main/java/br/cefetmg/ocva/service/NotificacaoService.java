package br.cefetmg.ocva.service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.google.firebase.messaging.WebpushConfig;

import br.cefetmg.ocva.model.DispositivoNotificacao;
import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.repository.DispositivoNotificacaoRepository;
import br.cefetmg.ocva.repository.MusicoRepository;

/**
 * Envia notificações push pelo Firebase Cloud Messaging.
 *
 * A chave do Firebase vem da variável de ambiente FIREBASE_CREDENTIALS (configurada no Render).
 * Sem ela, as notificações ficam desligadas e o resto da API funciona normalmente.
 * Um erro ao enviar nunca impede a operação que gerou a notificação.
 */
@Service
public class NotificacaoService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);
    private static final int LIMITE_POR_ENVIO = 500;

    private final DispositivoNotificacaoRepository dispositivoRepository;
    private final MusicoRepository musicoRepository;
    private FirebaseMessaging messaging;

    public NotificacaoService(DispositivoNotificacaoRepository dispositivoRepository, MusicoRepository musicoRepository,
            @Value("${FIREBASE_CREDENTIALS:}") String credenciais) {
        this.dispositivoRepository = dispositivoRepository;
        this.musicoRepository = musicoRepository;
        this.messaging = iniciarFirebase(credenciais);
    }

    private static FirebaseMessaging iniciarFirebase(String credenciais) {
        if (credenciais == null || credenciais.isBlank()) {
            log.warn("FIREBASE_CREDENTIALS não configurada: notificações desligadas.");
            return null;
        }
        try {
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                    ? FirebaseApp.initializeApp(FirebaseOptions.builder()
                            .setCredentials(GoogleCredentials.fromStream(
                                    new ByteArrayInputStream(credenciais.getBytes(StandardCharsets.UTF_8))))
                            .build())
                    : FirebaseApp.getInstance();
            log.info("Notificações do Firebase ligadas.");
            return FirebaseMessaging.getInstance(app);
        } catch (Exception e) {
            log.error("Não foi possível iniciar o Firebase: notificações desligadas.", e);
            return null;
        }
    }

    public boolean estaAtivo() {
        return messaging != null;
    }

    // ---------- Aparelhos ----------

    @Transactional
    public void registrarDispositivo(Long musicoId, String token) {
        if (musicoId == null || token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o usuário e o token do aparelho.");
        }
        Musico musico = musicoRepository.findById(musicoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));

        // O mesmo aparelho pode trocar de usuário (ex.: outra pessoa entrou no mesmo navegador)
        DispositivoNotificacao dispositivo = dispositivoRepository.findByToken(token.trim())
                .orElseGet(DispositivoNotificacao::new);
        dispositivo.setToken(token.trim());
        dispositivo.setMusico(musico);
        dispositivo.setDataCadastro(LocalDateTime.now(EncontroConversor.FUSO));
        dispositivoRepository.save(dispositivo);
    }

    @Transactional
    public void removerDispositivo(String token) {
        if (token != null) {
            dispositivoRepository.findByToken(token.trim()).ifPresent(dispositivoRepository::delete);
        }
    }

    // ---------- Envio ----------

    /** Envia para todos os usuários ativos. */
    @Transactional
    public void enviarParaTodos(String titulo, String corpo, String link) {
        List<Musico> ativos = new ArrayList<>();
        for (Musico musico : musicoRepository.findAll()) {
            if (musico.estaAtivo()) {
                ativos.add(musico);
            }
        }
        enviar(ativos, titulo, corpo, link);
    }

    /** Envia para os usuários informados (os desativados são ignorados). Devolve quantos aparelhos receberam. */
    @Transactional
    public int enviar(List<Musico> destinatarios, String titulo, String corpo, String link) {
        if (!estaAtivo() || destinatarios == null || destinatarios.isEmpty()) {
            return 0;
        }
        List<Long> ids = new ArrayList<>();
        for (Musico musico : destinatarios) {
            if (musico.estaAtivo()) {
                ids.add(musico.getId());
            }
        }
        if (ids.isEmpty()) {
            return 0;
        }

        List<DispositivoNotificacao> dispositivos = dispositivoRepository.findByMusicoIdIn(ids);
        int enviados = 0;
        for (int inicio = 0; inicio < dispositivos.size(); inicio += LIMITE_POR_ENVIO) {
            List<DispositivoNotificacao> lote = dispositivos.subList(inicio,
                    Math.min(inicio + LIMITE_POR_ENVIO, dispositivos.size()));
            enviados += enviarLote(lote, titulo, corpo, link);
        }
        return enviados;
    }

    private int enviarLote(List<DispositivoNotificacao> lote, String titulo, String corpo, String link) {
        List<String> tokens = new ArrayList<>();
        for (DispositivoNotificacao dispositivo : lote) {
            tokens.add(dispositivo.getToken());
        }

        // Mensagem só com dados: o service worker do site monta a notificação e abre o link ao clicar
        MulticastMessage mensagem = MulticastMessage.builder()
                .addAllTokens(tokens)
                .putAllData(Map.of("titulo", titulo, "corpo", corpo, "link", link == null ? "/inicio" : link))
                .setWebpushConfig(WebpushConfig.builder()
                        .putHeader("Urgency", "high")
                        .putHeader("TTL", "86400")
                        .build())
                .build();

        try {
            BatchResponse resposta = messaging.sendEachForMulticast(mensagem);
            removerTokensInvalidos(lote, resposta.getResponses());
            return resposta.getSuccessCount();
        } catch (Exception e) {
            log.error("Erro ao enviar notificação \"{}\".", titulo, e);
            return 0;
        }
    }

    // Aparelhos que desinstalaram ou bloquearam as notificações deixam de receber
    private void removerTokensInvalidos(List<DispositivoNotificacao> lote, List<SendResponse> respostas) {
        for (int i = 0; i < respostas.size(); i++) {
            SendResponse resposta = respostas.get(i);
            if (resposta.isSuccessful() || resposta.getException() == null) {
                continue;
            }
            MessagingErrorCode codigo = resposta.getException().getMessagingErrorCode();
            if (codigo == MessagingErrorCode.UNREGISTERED || codigo == MessagingErrorCode.INVALID_ARGUMENT) {
                dispositivoRepository.delete(lote.get(i));
            }
        }
    }
}
