package br.cefetmg.ocva.dto;

import br.cefetmg.ocva.model.Aviso;
import lombok.Getter;

@Getter
public class AvisoResponseDTO {

    private final Long id;
    private final String titulo;
    private final String texto;
    private final MusicoResumoDTO autor;
    private final String dataPublicacao;
    private final boolean fixado;
    private final String dataExpiracao;

    public AvisoResponseDTO(Aviso aviso) {
        this.id = aviso.getId();
        this.titulo = aviso.getTitulo();
        this.texto = aviso.getTexto();
        this.autor = aviso.getAutor() == null ? null : new MusicoResumoDTO(aviso.getAutor());
        this.dataPublicacao = aviso.getDataPublicacao().toString();
        this.fixado = Boolean.TRUE.equals(aviso.getFixado());
        this.dataExpiracao = aviso.getDataExpiracao() == null ? null : aviso.getDataExpiracao().toString();
    }
}
