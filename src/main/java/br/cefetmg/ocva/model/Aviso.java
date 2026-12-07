package br.cefetmg.ocva.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Recado publicado no mural pela diretoria ou por um maestro. */
@NoArgsConstructor
@Data
@Entity
@Table(name = "aviso")
public class Aviso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 120, nullable = false)
    private String titulo;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String texto;

    @ManyToOne
    @JoinColumn(name = "autor_id")
    private Musico autor;

    @Column(nullable = false)
    private LocalDateTime dataPublicacao;

    // Avisos fixados ficam no topo do mural e aparecem no Início
    @Column(nullable = false)
    private Boolean fixado = false;

    // Último dia em que o aviso aparece no mural (vazio = fica até ser apagado)
    private LocalDate dataExpiracao;
}
