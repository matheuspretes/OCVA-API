package br.cefetmg.ocva.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.cefetmg.ocva.model.Encontro;
import br.cefetmg.ocva.model.EventoMarcado;
import br.cefetmg.ocva.model.Musico;
import br.cefetmg.ocva.repository.EncontroRepository;
import br.cefetmg.ocva.repository.EventoMarcadoRepository;
import br.cefetmg.ocva.repository.MusicoRepository;

/**
 * Lembretes de encontros, ensaios e eventos marcados. Roda a cada 5 minutos.
 * - Até 24h antes: avisa quem vai e pede resposta de quem ainda não respondeu à enquete.
 * - Até 2h antes: avisa todos, menos quem respondeu "Não vou".
 * Cada lembrete é enviado uma vez só.
 */
@Component
public class LembretesAgenda {

    private static final long MINUTOS_VESPERA = 24 * 60;
    private static final long MINUTOS_PROXIMO = 2 * 60;

    private final EncontroRepository encontroRepository;
    private final EventoMarcadoRepository eventoMarcadoRepository;
    private final MusicoRepository musicoRepository;
    private final NotificacaoService notificacoes;

    public LembretesAgenda(EncontroRepository encontroRepository, EventoMarcadoRepository eventoMarcadoRepository,
            MusicoRepository musicoRepository, NotificacaoService notificacoes) {
        this.encontroRepository = encontroRepository;
        this.eventoMarcadoRepository = eventoMarcadoRepository;
        this.musicoRepository = musicoRepository;
        this.notificacoes = notificacoes;
    }

    @Scheduled(fixedDelay = 5 * 60 * 1000, initialDelay = 2 * 60 * 1000)
    @Transactional
    public void enviarLembretes() {
        if (!notificacoes.estaAtivo()) {
            return;
        }
        List<Musico> ativos = new ArrayList<>();
        for (Musico musico : musicoRepository.findAll()) {
            if (musico.estaAtivo()) {
                ativos.add(musico);
            }
        }

        for (Encontro encontro : encontroRepository.findAllByOrderByDataAscHoraAsc()) {
            boolean ehEnsaio = encontro.getTipo() != null && encontro.getTipo().ehEnsaio();
            String link = ehEnsaio ? "/ensaios" : "/encontros";
            long minutos = minutosAte(encontro.getData(), encontro.getHora());

            if (minutos >= 0 && minutos <= MINUTOS_PROXIMO && !Boolean.TRUE.equals(encontro.getLembreteProximoEnviado())) {
                notificacoes.enviar(menos(ativos, encontro.getRecusados()), "Daqui a pouco: " + encontro.getTitulo(),
                        "Hoje às " + TextoAgenda.hora(encontro.getHora()) + ". Até lá!", link);
                encontro.setLembreteProximoEnviado(true);
                encontro.setLembreteVesperaEnviado(true);
            } else if (minutos > MINUTOS_PROXIMO && minutos <= MINUTOS_VESPERA
                    && !Boolean.TRUE.equals(encontro.getLembreteVesperaEnviado())) {
                String quando = TextoAgenda.quando(encontro.getData(), encontro.getHora());
                notificacoes.enviar(encontro.getInteressados(), "Lembrete: " + encontro.getTitulo(), quando + ".", link);
                notificacoes.enviar(semResposta(ativos, encontro.getInteressados(), encontro.getRecusados()),
                        "Você vai? " + encontro.getTitulo(),
                        quando + ". Você ainda não respondeu se vai. Responda no app.", "/inicio");
                encontro.setLembreteVesperaEnviado(true);
            }
        }

        for (EventoMarcado evento : eventoMarcadoRepository.findAllByOrderByDataAscHoraAsc()) {
            long minutos = minutosAte(evento.getData(), evento.getHora());

            if (minutos >= 0 && minutos <= MINUTOS_PROXIMO && !Boolean.TRUE.equals(evento.getLembreteProximoEnviado())) {
                notificacoes.enviar(menos(ativos, evento.getRecusados()), "Hoje: " + evento.getTitulo(),
                        "Às " + TextoAgenda.hora(evento.getHora()) + " em " + evento.getLocal() + ". Boa apresentação!",
                        "/eventos");
                evento.setLembreteProximoEnviado(true);
                evento.setLembreteVesperaEnviado(true);
            } else if (minutos > MINUTOS_PROXIMO && minutos <= MINUTOS_VESPERA
                    && !Boolean.TRUE.equals(evento.getLembreteVesperaEnviado())) {
                String quando = TextoAgenda.quando(evento.getData(), evento.getHora()) + " em " + evento.getLocal();
                notificacoes.enviar(evento.getInteressados(), "Amanhã: " + evento.getTitulo(), quando + ".", "/eventos");
                notificacoes.enviar(semResposta(ativos, evento.getInteressados(), evento.getRecusados()),
                        "Você vai? " + evento.getTitulo(),
                        quando + ". Você ainda não respondeu se vai. Responda no app.", "/inicio");
                evento.setLembreteVesperaEnviado(true);
            }
        }
    }

    private static long minutosAte(LocalDate data, LocalTime hora) {
        return Duration.between(EncontroConversor.agora(), LocalDateTime.of(data, hora)).toMinutes();
    }

    // Todos da lista, menos os que aparecem em "tirar"
    private static List<Musico> menos(List<Musico> todos, List<Musico> tirar) {
        List<Musico> resultado = new ArrayList<>();
        for (Musico musico : todos) {
            if (!contem(tirar, musico)) {
                resultado.add(musico);
            }
        }
        return resultado;
    }

    private static List<Musico> semResposta(List<Musico> todos, List<Musico> vao, List<Musico> naoVao) {
        return menos(menos(todos, vao), naoVao);
    }

    private static boolean contem(List<Musico> lista, Musico musico) {
        if (lista == null) {
            return false;
        }
        for (Musico item : lista) {
            if (item.getId().equals(musico.getId())) {
                return true;
            }
        }
        return false;
    }
}
