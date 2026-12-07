package br.cefetmg.ocva.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.cefetmg.ocva.model.Aviso;

public interface AvisoRepository extends JpaRepository<Aviso, Long> {

    // Fixados primeiro, depois do mais novo para o mais antigo
    List<Aviso> findAllByOrderByFixadoDescDataPublicacaoDesc();

    List<Aviso> findByAutorId(Long autorId);
}
