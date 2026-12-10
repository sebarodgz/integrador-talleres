package edu.unam.talleres.servicio;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class EncabezadosCsv {

    private static final Set<String> NOMBRES = Set.of("nombre", "nombre y apellido",
            "nombre completo", "apellido y nombre", "nombre y apellidos");
    private static final Set<String> DOCUMENTOS = Set.of("documento", "dni",
            "documento de identidad", "numero de documento", "nro documento",
            "nro de documento", "numero de dni");
    private static final Set<String> MARCAS_TEMPORALES = Set.of("marca temporal", "timestamp");

    private EncabezadosCsv() {
    }

    // UC-008 BR-002: reconoce los encabezados sin distinguir mayúsculas, tildes ni comillas.
    static String normalizar(String valor) {
        if (valor == null) {
            return "";
        }
        String limpio = valor.replace("\uFEFF", "").strip();
        if (limpio.length() >= 2 && limpio.startsWith("\"") && limpio.endsWith("\"")) {
            limpio = limpio.substring(1, limpio.length() - 1);
        }
        limpio = Normalizer.normalize(limpio, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return limpio.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    static int indiceNombre(List<String> encabezados) {
        return indice(encabezados, NOMBRES);
    }

    static int indiceDocumento(List<String> encabezados) {
        return indice(encabezados, DOCUMENTOS);
    }

    static boolean tieneMarcaTemporal(List<String> encabezados) {
        return indice(encabezados, MARCAS_TEMPORALES) >= 0;
    }

    static String valor(List<String> fila, int indice) {
        if (indice < 0 || indice >= fila.size()) {
            return "";
        }
        String valor = fila.get(indice);
        return valor == null ? "" : valor.strip();
    }

    private static int indice(List<String> encabezados, Set<String> aceptados) {
        for (int i = 0; i < encabezados.size(); i++) {
            if (aceptados.contains(normalizar(encabezados.get(i)))) {
                return i;
            }
        }
        return -1;
    }
}
