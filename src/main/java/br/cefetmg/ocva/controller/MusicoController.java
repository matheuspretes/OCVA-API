package br.cefetmg.ocva.controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.cefetmg.ocva.dto.LoginRequestDTO;
import br.cefetmg.ocva.dto.LoginResponseDTO;
import br.cefetmg.ocva.dto.MusicoRequestDTO;
import br.cefetmg.ocva.dto.MusicoResponseDTO;
import br.cefetmg.ocva.seguranca.UsuarioLogado;
import br.cefetmg.ocva.service.MusicoService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/musicos")
@CrossOrigin(origins = "*")
public class MusicoController {

    private final MusicoService service;

    public MusicoController(MusicoService service) {
        this.service = service;
    }

    @GetMapping
    public List<MusicoResponseDTO> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public MusicoResponseDTO buscarPorId(@PathVariable Long id) {
        return service.buscarPorId(id);
    }

    @PostMapping
    public MusicoResponseDTO inserir(@RequestBody MusicoRequestDTO dto) {
        return service.inserir(dto);
    }

    @PutMapping
    public MusicoResponseDTO atualizar(@RequestBody MusicoRequestDTO dto, HttpServletRequest requisicao) {
        return service.atualizar(dto, UsuarioLogado.da(requisicao));
    }

    @DeleteMapping("/{id}")
    public MusicoResponseDTO excluir(@PathVariable long id) {
        return service.excluir(id);
    }

    // Login e senha no corpo da requisição; devolve o token de acesso
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO dto) {
        return service.login(dto.getLogin(), dto.getSenha());
    }

    @GetMapping("/verificar/{login}")
    public boolean verificarLogin(@PathVariable String login) {
        return service.loginExiste(login);
    }
}
