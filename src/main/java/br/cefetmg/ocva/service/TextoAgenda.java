package br.cefetmg.ocva.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Textos de data e hora usados nas notificações, ex.: "14/12 às 19h40". */
public class TextoAgenda {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH'h'mm");

    private TextoAgenda() {
    }

    public static String quando(LocalDate data, LocalTime hora) {
        return data.format(DIA) + " às " + hora.format(HORA);
    }

    public static String hora(LocalTime hora) {
        return hora.format(HORA);
    }
}
