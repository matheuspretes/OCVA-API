package br.cefetmg.ocva.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AvisoRequestDTO {
    private Long id;
    private String titulo;
    private String texto;
    // Quem está publicando ou editando (precisa ser maestro ou diretoria)
    private Long autorId;
    private Boolean fixado;
    // aaaa-mm-dd ou vazio
    private String dataExpiracao;
}
