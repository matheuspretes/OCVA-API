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

import br.cefetmg.ocva.dto.AvisoRequestDTO;
import br.cefetmg.ocva.dto.AvisoResponseDTO;
import br.cefetmg.ocva.service.AvisoService;
import br.cefetmg.ocva.seguranca.UsuarioLogado;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/avisos")
@CrossOrigin(origins = "*")
public class AvisoController {

    private final AvisoService service;

    public AvisoController(AvisoService service) {
        this.service = service;
    }

    // Avisos que estão no mural (fixados primeiro)
    @GetMapping
    public List<AvisoResponseDTO> listar() {
        return service.listar();
    }

    @PostMapping
    public AvisoResponseDTO inserir(@RequestBody AvisoRequestDTO dto, HttpServletRequest requisicao) {
        // O autor é sempre quem está logado
        dto.setAutorId(UsuarioLogado.da(requisicao).id());
        return service.inserir(dto);
    }

    @PutMapping
    public AvisoResponseDTO atualizar(@RequestBody AvisoRequestDTO dto, HttpServletRequest requisicao) {
        dto.setAutorId(UsuarioLogado.da(requisicao).id());
        return service.atualizar(dto);
    }

    @DeleteMapping("/{id}")
    public void excluir(@PathVariable Long id, HttpServletRequest requisicao) {
        service.excluir(id, UsuarioLogado.da(requisicao).id());
    }
}
