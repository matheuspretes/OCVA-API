package br.cefetmg.ocva.service;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.cefetmg.ocva.model.Aviso;
import br.cefetmg.ocva.model.CodigoAcesso;
import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.dto.LoginResponseDTO;
import br.cefetmg.ocva.dto.MusicoRequestDTO;
import br.cefetmg.ocva.dto.MusicoResponseDTO;
import br.cefetmg.ocva.repository.AvisoRepository;
import br.cefetmg.ocva.repository.CodigoAcessoRepository;
import br.cefetmg.ocva.repository.DispositivoNotificacaoRepository;
import br.cefetmg.ocva.repository.MusicoRepository;
import br.cefetmg.ocva.seguranca.TokenService;
import br.cefetmg.ocva.seguranca.UsuarioLogado;

@Service
public class MusicoService {

    private final MusicoRepository musicoRepository;
    private final CodigoAcessoRepository codigoAcessoRepository;
    private final DispositivoNotificacaoRepository dispositivoRepository;
    private final AvisoRepository avisoRepository;
    private final TokenService tokenService;

    // As senhas são guardadas com BCrypt (hash com "sal"): nem quem vê o banco descobre a senha
    private final BCryptPasswordEncoder criptografia = new BCryptPasswordEncoder();

    public MusicoService(MusicoRepository musicoRepository, CodigoAcessoRepository codigoAcessoRepository,
            DispositivoNotificacaoRepository dispositivoRepository, AvisoRepository avisoRepository,
            TokenService tokenService) {
        this.musicoRepository = musicoRepository;
        this.codigoAcessoRepository = codigoAcessoRepository;
        this.dispositivoRepository = dispositivoRepository;
        this.avisoRepository = avisoRepository;
        this.tokenService = tokenService;
    }

    @Transactional(readOnly = true)
    public List<MusicoResponseDTO> listar() {
        return musicoRepository.findAll().stream().map(MusicoResponseDTO::new).toList();
    }

    @Transactional(readOnly = true)
    public MusicoResponseDTO buscarPorId(Long id) {
        return musicoRepository.findById(id).map(MusicoResponseDTO::new).orElse(null);
    }

    /**
     * Cadastro público (tela de cadastro): a pessoa entra sempre como músico.
     * A diretoria muda o tipo depois, na tela de Músicos.
     * Exceção: enquanto não existe nenhuma diretoria, o primeiro cadastro pode escolher o tipo.
     */
    @Transactional
    public MusicoResponseDTO inserir(MusicoRequestDTO dto) {
        if (dto.getSenha() == null || dto.getSenha().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a senha.");
        }
        if (musicoRepository.findByLogin(dto.getLogin()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esse login já existe.");
        }
        Musico musico = converter(dto);
        musico.setId(null);
        musico.setAtivo(true);
        musico.setSenha(criptografia.encode(dto.getSenha()));
        if (existeDiretoria()) {
            musico.setTipo("musico");
        }

        Musico salvo = musicoRepository.save(musico);
        associarCodigoDeAcesso(salvo, musico.getCodigoAcesso());
        return new MusicoResponseDTO(salvo);
    }

    /**
     * Cada um edita os próprios dados; a diretoria edita qualquer usuário.
     * Só a diretoria muda o tipo (músico, maestro, diretoria) e ativa/desativa usuários.
     */
    @Transactional
    public MusicoResponseDTO atualizar(MusicoRequestDTO dto, UsuarioLogado usuario) {
        if (dto.getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id é obrigatório");
        }
        if (!usuario.ehDiretoria() && !usuario.eh(dto.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode editar os seus próprios dados.");
        }

        Musico musico = musicoRepository.findById(dto.getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Musico com id: " + dto.getId() + " não encontrado"));
        String senhaAtual = musico.getSenha();
        Musico dados = converter(dto);
        musico.setNome(dados.getNome());
        musico.setIdade(dados.getIdade());
        musico.setLogin(dados.getLogin());
        musico.setSenha(dados.getSenha() == null || dados.getSenha().isBlank()
                ? senhaAtual : criptografia.encode(dados.getSenha()));
        if (usuario.ehDiretoria()) {
            musico.setTipo(dados.getTipo());
        }
        // Se a lista de instrumentos não veio, mantém a atual
        if (!dados.getInstrumentos().isEmpty()) {
            musico.setInstrumentos(dados.getInstrumentos());
            musico.setInstrumento(dados.getInstrumento());
        }
        if (usuario.ehDiretoria()) {
            musico.setAtivo(dados.getAtivo() == null ? true : dados.getAtivo());
        }
        if (!musicoRepository.existsById(musico.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Musico com id: " + musico.getId() + " não encontrado");
        }
        return new MusicoResponseDTO(musicoRepository.save(musico));
    }

    @Transactional
    public MusicoResponseDTO excluir(long id) {
        Musico musico = musicoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Musico com id: " + id + " não encontrado"));
        // Os aparelhos cadastrados para notificações são apagados junto com o usuário
        dispositivoRepository.deleteAll(dispositivoRepository.findByMusicoId(id));
        // Os avisos que ele publicou continuam no mural, sem autor
        for (Aviso aviso : avisoRepository.findByAutorId(id)) {
            aviso.setAutor(null);
        }
        musicoRepository.delete(musico);
        return new MusicoResponseDTO(musico);
    }

    /**
     * Confere login e senha e devolve o token de acesso.
     * Senhas antigas, salvas sem criptografia, são criptografadas no primeiro login certo.
     */
    @Transactional
    public LoginResponseDTO login(String login, String senha) {
        Musico musico = musicoRepository.findByLogin(login == null ? "" : login.trim()).orElse(null);
        if (musico == null || senha == null || !senhaConfere(musico, senha)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login ou senha inválidos");
        }
        if (!musico.estaAtivo()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário desativado");
        }
        return new LoginResponseDTO(tokenService.gerar(musico), new MusicoResponseDTO(musico));
    }

    private boolean senhaConfere(Musico musico, String senha) {
        String salva = musico.getSenha() == null ? "" : musico.getSenha();
        if (salva.startsWith("$2")) {
            return criptografia.matches(senha, salva);
        }
        // Senha antiga em texto puro: confere e já troca pela versão criptografada
        if (salva.equals(senha)) {
            musico.setSenha(criptografia.encode(senha));
            musicoRepository.save(musico);
            return true;
        }
        return false;
    }

    private boolean existeDiretoria() {
        for (Musico musico : musicoRepository.findAll()) {
            if ("diretoria".equalsIgnoreCase(musico.getTipo()) && musico.estaAtivo()) {
                return true;
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public boolean loginExiste(String login) {
        return musicoRepository.findByLogin(login).isPresent();
    }

    private void associarCodigoDeAcesso(Musico musico, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return;
        }

        CodigoAcesso codigoAcesso = codigoAcessoRepository
                .findByCodigo(codigo.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Código de acesso não encontrado."));

        if (codigoAcesso.FoiUtilizado()
                || (codigoAcesso.getDataExpiracao() != null
                && codigoAcesso.getDataExpiracao().isBefore(LocalDateTime.now()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Código de acesso já utilizado ou expirado.");
        }

        codigoAcesso.setStatus("utilizado");
        codigoAcesso.setDataUso(LocalDateTime.now());
        codigoAcesso.setUsuarioId(musico.getId());
        codigoAcesso.setUsuarioNome(musico.getNome());
        codigoAcessoRepository.save(codigoAcesso);
    }

    /**
     * Aceita a lista "instrumentos" ou o campo antigo "instrumento".
     * O primeiro da lista fica como instrumento principal.
     */
    private void definirInstrumentos(Musico musico, MusicoRequestDTO dto) {
        List<String> lista = new ArrayList<>();
        if (dto.getInstrumentos() != null) {
            for (String nome : dto.getInstrumentos()) {
                adicionarInstrumento(lista, nome);
            }
        }
        if (lista.isEmpty()) {
            adicionarInstrumento(lista, dto.getInstrumento());
        }

        musico.setInstrumentos(lista);
        musico.setInstrumento(lista.isEmpty() ? null : lista.get(0));
    }

    private void adicionarInstrumento(List<String> lista, String nome) {
        if (nome == null || nome.isBlank()) {
            return;
        }
        String limpo = nome.trim();
        if (limpo.length() > 60) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O nome do instrumento pode ter no máximo 60 caracteres.");
        }
        for (String item : lista) {
            if (item.equalsIgnoreCase(limpo)) {
                return;
            }
        }
        lista.add(limpo);
    }

    private Musico converter(MusicoRequestDTO dto) {
        Musico musico = new Musico();
        musico.setIdade(dto.getIdade());
        musico.setNome(dto.getNome());
        musico.setLogin(dto.getLogin());
        musico.setSenha(dto.getSenha());
        musico.setTipo(dto.getTipo());
        definirInstrumentos(musico, dto);
        musico.setCodigoAcesso(dto.getCodigoAcesso());
        musico.setAtivo(dto.getAtivo());
        return musico;
    }
}
