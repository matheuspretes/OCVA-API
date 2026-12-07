package br.cefetmg.ocva.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.cefetmg.ocva.model.DispositivoNotificacao;

public interface DispositivoNotificacaoRepository extends JpaRepository<DispositivoNotificacao, Long> {

    Optional<DispositivoNotificacao> findByToken(String token);

    List<DispositivoNotificacao> findByMusicoId(Long musicoId);

    List<DispositivoNotificacao> findByMusicoIdIn(List<Long> musicoIds);
}
