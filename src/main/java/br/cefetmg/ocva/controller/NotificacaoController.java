package br.cefetmg.ocva.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.cefetmg.ocva.dto.DispositivoRequestDTO;
import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.repository.MusicoRepository;
import br.cefetmg.ocva.service.NotificacaoService;
import br.cefetmg.ocva.seguranca.UsuarioLogado;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/notificacoes")
@CrossOrigin(origins = "*")
public class NotificacaoController {

    private final NotificacaoService service;
    private final MusicoRepository musicoRepository;

    public NotificacaoController(NotificacaoService service, MusicoRepository musicoRepository) {
        this.service = service;
        this.musicoRepository = musicoRepository;
    }

    // Diz se o servidor está com o Firebase configurado
    @GetMapping("/status")
    public Map<String, Boolean> status() {
        return Map.of("ativo", service.estaAtivo());
    }

    // O front chama ao ativar as notificações no aparelho
    @PostMapping("/dispositivos")
    public void registrar(@RequestBody DispositivoRequestDTO dto, HttpServletRequest requisicao) {
        // O aparelho é sempre cadastrado para quem está logado
        service.registrarDispositivo(UsuarioLogado.da(requisicao).id(), dto.getToken());
    }

    // O front chama ao desativar as notificações ou sair da conta
    @PostMapping("/dispositivos/remover")
    public void remover(@RequestBody DispositivoRequestDTO dto) {
        service.removerDispositivo(dto.getToken());
    }

    // Manda uma notificação de teste para os aparelhos do usuário
    @PostMapping("/teste/{musicoId}")
    public Map<String, Object> teste(@PathVariable Long musicoId) {
        Musico musico = musicoRepository.findById(musicoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
        int enviados = service.enviar(List.of(musico), "Notificações ativadas",
                "Você vai receber avisos de ensaios, encontros e eventos da OCVA.", "/inicio");
        return Map.of("ativo", service.estaAtivo(), "enviados", enviados);
    }
}
