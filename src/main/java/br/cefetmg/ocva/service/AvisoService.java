package br.cefetmg.ocva.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.cefetmg.ocva.dto.AvisoRequestDTO;
import br.cefetmg.ocva.dto.AvisoResponseDTO;
import br.cefetmg.ocva.model.Aviso;
import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.repository.AvisoRepository;
import br.cefetmg.ocva.repository.MusicoRepository;

/** Mural de avisos: a diretoria e os maestros publicam, todos leem. */
@Service
public class AvisoService {

    private final AvisoRepository avisoRepository;
    private final MusicoRepository musicoRepository;
    private final NotificacaoService notificacoes;

    public AvisoService(AvisoRepository avisoRepository, MusicoRepository musicoRepository,
            NotificacaoService notificacoes) {
        this.avisoRepository = avisoRepository;
        this.musicoRepository = musicoRepository;
        this.notificacoes = notificacoes;
    }

    /** Avisos que ainda estão no mural: fixados primeiro, depois do mais novo para o mais antigo. */
    @Transactional(readOnly = true)
    public List<AvisoResponseDTO> listar() {
        LocalDate hoje = EncontroConversor.hoje();
        List<AvisoResponseDTO> avisos = new ArrayList<>();
        for (Aviso aviso : avisoRepository.findAllByOrderByFixadoDescDataPublicacaoDesc()) {
            if (aviso.getDataExpiracao() == null || !aviso.getDataExpiracao().isBefore(hoje)) {
                avisos.add(new AvisoResponseDTO(aviso));
            }
        }
        return avisos;
    }

    @Transactional
    public AvisoResponseDTO inserir(AvisoRequestDTO dto) {
        Aviso aviso = new Aviso();
        aviso.setAutor(buscarResponsavel(dto.getAutorId()));
        aviso.setDataPublicacao(EncontroConversor.agora());
        preencher(aviso, dto);
        Aviso salvo = avisoRepository.save(aviso);

        notificacoes.enviarParaTodos("Novo aviso: " + salvo.getTitulo(), resumo(salvo.getTexto()), "/mural");
        return new AvisoResponseDTO(salvo);
    }

    @Transactional
    public AvisoResponseDTO atualizar(AvisoRequestDTO dto) {
        if (dto.getId() == null) {
            throw erro(HttpStatus.BAD_REQUEST, "id é obrigatório");
        }
        buscarResponsavel(dto.getAutorId());
        Aviso aviso = buscar(dto.getId());
        preencher(aviso, dto);
        return new AvisoResponseDTO(avisoRepository.save(aviso));
    }

    @Transactional
    public void excluir(Long id, Long usuarioId) {
        buscarResponsavel(usuarioId);
        avisoRepository.delete(buscar(id));
    }

    // ---------- Auxiliares ----------

    private void preencher(Aviso aviso, AvisoRequestDTO dto) {
        aviso.setTitulo(texto(dto.getTitulo(), "o título", 120));
        aviso.setTexto(texto(dto.getTexto(), "o texto do aviso", 2000));
        aviso.setFixado(Boolean.TRUE.equals(dto.getFixado()));
        aviso.setDataExpiracao(lerDataExpiracao(dto.getDataExpiracao()));
    }

    // Só maestro ou diretoria (ativos) podem publicar, editar e apagar
    private Musico buscarResponsavel(Long usuarioId) {
        if (usuarioId == null) {
            throw erro(HttpStatus.BAD_REQUEST, "Informe quem está publicando o aviso.");
        }
        Musico usuario = musicoRepository.findById(usuarioId)
                .orElseThrow(() -> erro(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
        String tipo = usuario.getTipo() == null ? "" : usuario.getTipo().toLowerCase();
        if (!usuario.estaAtivo() || !(tipo.equals("maestro") || tipo.equals("diretoria"))) {
            throw erro(HttpStatus.FORBIDDEN, "Só a diretoria e os maestros podem mexer no mural.");
        }
        return usuario;
    }

    private static LocalDate lerDataExpiracao(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        LocalDate data;
        try {
            data = LocalDate.parse(valor.length() > 10 ? valor.substring(0, 10) : valor);
        } catch (DateTimeParseException e) {
            throw erro(HttpStatus.BAD_REQUEST, "Data de saída do mural inválida. Use o formato aaaa-mm-dd.");
        }
        if (data.isBefore(EncontroConversor.hoje())) {
            throw erro(HttpStatus.BAD_REQUEST, "A data de saída do mural não pode ser no passado.");
        }
        return data;
    }

    private static String texto(String valor, String campo, int limite) {
        String limpo = valor == null ? "" : valor.trim();
        if (limpo.isEmpty()) {
            throw erro(HttpStatus.BAD_REQUEST, "Informe " + campo + ".");
        }
        if (limpo.length() > limite) {
            throw erro(HttpStatus.BAD_REQUEST, "O campo " + campo.substring(2) + " pode ter no máximo "
                    + limite + " caracteres.");
        }
        return limpo;
    }

    // Começo do texto, para caber na notificação
    private static String resumo(String texto) {
        return texto.length() > 120 ? texto.substring(0, 117) + "..." : texto;
    }

    private Aviso buscar(Long id) {
        return avisoRepository.findById(id).orElseThrow(() -> erro(HttpStatus.NOT_FOUND, "Aviso não encontrado."));
    }

    private static ResponseStatusException erro(HttpStatus status, String mensagem) {
        return new ResponseStatusException(status, mensagem);
    }
}
