package br.cefetmg.ocva.model;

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

/**
 * Aparelho (navegador ou celular) que recebe notificações de um usuário.
 * O token é gerado pelo Firebase no aparelho e enviado pelo front.
 */
@NoArgsConstructor
@Data
@Entity
@Table(name = "dispositivo_notificacao")
public class DispositivoNotificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 512, nullable = false, unique = true)
    private String token;

    @ManyToOne(optional = false)
    @JoinColumn(name = "musico_id")
    private Musico musico;

    @Column(nullable = false)
    private LocalDateTime dataCadastro;
}
