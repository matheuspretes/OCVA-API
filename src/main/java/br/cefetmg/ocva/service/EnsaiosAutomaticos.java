package br.cefetmg.ocva.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import br.cefetmg.ocva.model.Encontro;
import br.cefetmg.ocva.model.EventoMarcado;
import br.cefetmg.ocva.model.TipoEncontro;
import br.cefetmg.ocva.repository.EncontroRepository;
import br.cefetmg.ocva.repository.TipoEncontroRepository;

/**
 * Marca os ensaios de um evento assim que ele é cadastrado:
 * - toda segunda e quarta-feira de hoje até a véspera do evento ("Ensaio 1", "Ensaio 2", ...);
 * - um ensaio na véspera do evento (se a véspera já for segunda ou quarta, não repete);
 * - a "Passagem de som", uma hora antes do evento.
 * Os ensaios ficam no mesmo horário do evento, com o mesmo maestro, e ligados a ele.
 * Horários que já passaram são pulados.
 */
@Component
public class EnsaiosAutomaticos {

    private final EncontroRepository encontroRepository;
    private final TipoEncontroRepository tipoRepository;

    public EnsaiosAutomaticos(EncontroRepository encontroRepository, TipoEncontroRepository tipoRepository) {
        this.encontroRepository = encontroRepository;
        this.tipoRepository = tipoRepository;
    }

    public void marcar(EventoMarcado evento) {
        TipoEncontro ensaio = tipoRepository.findFirstByNomeIgnoreCase("Ensaio")
                .orElseGet(() -> tipoRepository.save(new TipoEncontro(null, "Ensaio")));

        int numero = 1;
        for (LocalDate dia : diasDeEnsaio(evento.getData())) {
            LocalDateTime quando = LocalDateTime.of(dia, evento.getHora());
            if (quando.isAfter(EncontroConversor.agora())) {
                salvar(evento, ensaio, quando, "Ensaio " + numero, "Ensaio para " + evento.getTitulo());
                numero++;
            }
        }

        LocalDateTime passagem = LocalDateTime.of(evento.getData(), evento.getHora()).minusHours(1);
        if (passagem.isAfter(EncontroConversor.agora())) {
            salvar(evento, ensaio, passagem, "Passagem de som", "Passagem de som de " + evento.getTitulo());
        }
    }

    /** Segundas e quartas antes do evento, mais a véspera, em ordem e sem repetir. */
    private static List<LocalDate> diasDeEnsaio(LocalDate diaDoEvento) {
        List<LocalDate> dias = new ArrayList<>();
        LocalDate vespera = diaDoEvento.minusDays(1);

        for (LocalDate dia = EncontroConversor.hoje(); !dia.isAfter(vespera); dia = dia.plusDays(1)) {
            boolean segundaOuQuarta = dia.getDayOfWeek() == DayOfWeek.MONDAY
                    || dia.getDayOfWeek() == DayOfWeek.WEDNESDAY;
            if (segundaOuQuarta || dia.equals(vespera)) {
                dias.add(dia);
            }
        }
        return dias;
    }

    private void salvar(EventoMarcado evento, TipoEncontro tipo, LocalDateTime quando, String titulo, String descricao) {
        Encontro encontro = new Encontro();
        encontro.setData(quando.toLocalDate());
        encontro.setHora(quando.toLocalTime());
        encontro.setTitulo(titulo);
        encontro.setDescricao(descricao.length() > 255 ? descricao.substring(0, 255) : descricao);
        encontro.setTipo(tipo);
        encontro.setMaestro(evento.getMaestro());
        encontro.setCriador(evento.getCriador());
        encontro.setEventoMarcado(evento);
        encontro.setInteressados(new ArrayList<>());
        encontro.setRecusados(new ArrayList<>());
        encontroRepository.save(encontro);
    }
}
