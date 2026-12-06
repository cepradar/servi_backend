package com.inventory.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Convierte montos a letras en español (Colombia): "SESENTA MIL PESOS M/CTE". */
public final class NumeroALetras {

    private static final String[] UNIDADES = {"CERO", "UNO", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE",
            "OCHO", "NUEVE", "DIEZ", "ONCE", "DOCE", "TRECE", "CATORCE", "QUINCE", "DIECISEIS", "DIECISIETE",
            "DIECIOCHO", "DIECINUEVE", "VEINTE", "VEINTIUNO", "VEINTIDOS", "VEINTITRES", "VEINTICUATRO",
            "VEINTICINCO", "VEINTISEIS", "VEINTISIETE", "VEINTIOCHO", "VEINTINUEVE"};
    private static final String[] DECENAS = {"", "", "", "TREINTA", "CUARENTA", "CINCUENTA", "SESENTA", "SETENTA",
            "OCHENTA", "NOVENTA"};
    private static final String[] CENTENAS = {"", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS",
            "QUINIENTOS", "SEISCIENTOS", "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"};

    private NumeroALetras() {}

    public static String pesos(BigDecimal monto) {
        BigDecimal m = (monto == null ? BigDecimal.ZERO : monto).setScale(2, RoundingMode.HALF_UP);
        long enteros = m.longValue();
        int centavos = m.remainder(BigDecimal.ONE).movePointRight(2).abs().intValue();
        String letras = enteros >= 1_000_000_000L ? String.valueOf(enteros) : convertir((int) enteros);
        boolean redondoMillon = enteros >= 1_000_000L && enteros % 1_000_000L == 0;
        String texto = letras + (redondoMillon ? " DE PESOS" : " PESOS");
        if (centavos > 0) {
            texto += " CON " + String.format("%02d", centavos) + "/100";
        }
        return texto + " M/CTE";
    }

    private static String convertir(int n) {
        if (n == 0) return "CERO";
        StringBuilder sb = new StringBuilder();
        int millones = n / 1_000_000;
        int miles = (n / 1000) % 1000;
        int resto = n % 1000;
        if (millones > 0) {
            sb.append(millones == 1 ? "UN MILLON" : menorMil(millones, true) + " MILLONES");
        }
        if (miles > 0) {
            append(sb, miles == 1 ? "MIL" : menorMil(miles, true) + " MIL");
        }
        if (resto > 0) {
            append(sb, menorMil(resto, false));
        }
        return sb.toString();
    }

    private static void append(StringBuilder sb, String s) {
        if (sb.length() > 0) sb.append(' ');
        sb.append(s);
    }

    // n entre 1 y 999; apocope convierte UNO en UN delante de MIL/MILLONES
    private static String menorMil(int n, boolean apocope) {
        if (n == 100) return "CIEN";
        StringBuilder sb = new StringBuilder();
        int c = n / 100;
        int r = n % 100;
        if (c > 0) sb.append(CENTENAS[c]);
        if (r > 0) {
            String parte;
            if (r < 30) {
                parte = UNIDADES[r];
            } else {
                parte = DECENAS[r / 10] + (r % 10 > 0 ? " Y " + UNIDADES[r % 10] : "");
            }
            if (apocope) {
                if (parte.endsWith("UNO")) parte = parte.substring(0, parte.length() - 1);
            }
            append(sb, parte);
        }
        return sb.toString();
    }
}
