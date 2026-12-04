package br.cefetmg.ocva.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.cefetmg.ocva.model.TipoEncontro;

public interface TipoEncontroRepository extends JpaRepository<TipoEncontro, Long> {
    boolean existsByNomeIgnoreCase(String nome);

    Optional<TipoEncontro> findFirstByNomeIgnoreCase(String nome);

    List<TipoEncontro> findAllByOrderByIdAsc();
}
