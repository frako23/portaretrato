package com.frako.portarretrato;

import java.util.Arrays;

/**
 * Decide si la batería debe cargarse. Lógica pura, sin Android, para poder probarla.
 *
 * Lo que más envejece una batería de litio siempre enchufada es pasar meses al 100 % y con calor.
 * Por eso se carga solo hasta {@code max}, se deja en reposo y no se vuelve a cargar hasta {@code min};
 * y no se carga con la batería caliente o fría.
 *
 * En baterías viejas el medidor se descalibra (en la tablet real marcaba 99 % con 3.75 V, que es un
 * 20-35 %). Por eso se compara con el voltaje y, si se contradicen, manda el voltaje.
 *
 * El voltaje es del instante, pero la corriente llega promediada en unos 12 s: con cada pico de consumo
 * (girar la pantalla, conectar el cargador) no cuadran y el voltaje en reposo calculado salta. Por eso se
 * usa la mediana de varios minutos y no una lectura suelta.
 */
final class Cuidador {
    enum Estado { SIN_CABLE, CARGANDO, REPOSO, PAUSA_TEMPERATURA }

    static final class Lectura {
        final boolean enchufada;
        final int soc;   // %
        final int mv;    // milivoltios
        final int ma;    // corriente media: + entra a la batería, - sale de ella
        final int temp;  // décimas de °C

        Lectura(boolean enchufada, int soc, int mv, int ma, int temp) {
            this.enchufada = enchufada;
            this.soc = soc;
            this.mv = mv;
            this.ma = ma;
            this.temp = temp;
        }

        /** Voltaje aproximado sin la caída (o subida) que produce la corriente. */
        int mvReposo() { return mv - ma * MILIOHMIOS / 1000; }
    }

    static final int[] CURVA = {   // mV en reposo a 0, 5, 10... 100 %
            3270, 3610, 3690, 3710, 3730, 3750, 3770, 3790, 3800, 3820, 3840,
            3850, 3870, 3910, 3950, 3980, 4020, 4080, 4110, 4150, 4200};
    private static final int MILIOHMIOS = 225;    // resistencia medida en la GT-P3113 (98 mV al pasar de 0 a 435 mA)
    private static final int MV_LEGIBLE = 2500;   // menos que esto no es una medida (p. ej. el emulador da 0)
    // Puntos de diferencia con el voltaje para dejar de creer al medidor, y para volver a creerle.
    static final int DISCREPANCIA = 20, ACUERDO = 10;

    // Voltajes de una celda de 4.20 V
    static final int MV_TOPE = 4100;          // no seguir cargando, diga lo que diga el porcentaje
    static final int MV_BAJO = 3600;          // en reposo: cargar, diga lo que diga el porcentaje
    // Límites en reposo cuando el medidor no es creíble (~65 % y ~40 %).
    static final int MV_LLENA = 3920, MV_VACIA = 3800;
    static final int MUESTRAS = 15;           // ciclos que abarca la mediana: 5 min
    static final int MUESTRAS_MINIMAS = 3;    // con menos no se decide: se deja la carga normal
    // Si la resistencia real es otra, el voltaje calculado cambia al cargar o parar: esperar 10 min (de 20 s).
    // El tope, el mínimo y la temperatura no esperan.
    static final int CICLOS_MINIMOS = 30;

    // Temperaturas. El kernel tiene su propio corte más permisivo: 50 °C y -5 °C.
    static final int CALOR_PARA = 450, CALOR_SIGUE = 400;
    static final int FRIO_PARA = 50, FRIO_SIGUE = 80;
    static final int SOC_CRITICO = 15;        // con tan poca carga manda el límite de calor del kernel

    private int max = 60, min = 50;
    private Estado estado = Estado.SIN_CABLE;
    private int ciclos;   // cuántos lleva en este estado
    private boolean creible = true;
    private final int[] reposos = new int[MUESTRAS];   // últimos voltajes en reposo
    private int anotadas, soc;

    /** Acota los límites a valores sensatos: max entre 40 y 80, min entre 30 y max - 5. */
    void limites(int nuevoMin, int nuevoMax) {
        max = Math.max(40, Math.min(80, nuevoMax));
        min = Math.max(30, Math.min(max - 5, nuevoMin));
    }

    int max() { return max; }
    int min() { return min; }
    Estado estado() { return estado; }

    /** Añade la lectura de este ciclo. {@link #decidir} ya lo hace; sin control de carga hay que llamarlo aparte. */
    void anotar(Lectura l) {
        soc = l.soc;
        if (l.mv >= MV_LEGIBLE) reposos[anotadas++ % MUESTRAS] = l.mvReposo();
        // Con histéresis: si no, en la frontera pasaría de un criterio a otro y la carga alternaría.
        int margen = creible || anotadas <= MUESTRAS_MINIMAS ? DISCREPANCIA : ACUERDO;
        creible = anotadas == 0 || Math.abs(soc - socPorVoltaje(mvReposo())) <= margen;
    }

    /** Mediana de los últimos voltajes en reposo. */
    int mvReposo() {
        int[] v = Arrays.copyOf(reposos, Math.min(anotadas, MUESTRAS));
        Arrays.sort(v);
        return v.length == 0 ? 0 : v[v.length / 2];
    }

    boolean medidorCreible() { return creible; }

    /** El mejor porcentaje disponible. */
    int nivel() { return creible ? soc : socPorVoltaje(mvReposo()); }

    /** Porcentaje según la curva típica de una celda de 4.20 V. Es aproximado, sobre todo entre 30 y 60. */
    static int socPorVoltaje(int v) {
        if (v <= CURVA[0]) return 0;
        for (int i = 1; i < CURVA.length; i++)
            if (v < CURVA[i]) return (int) ((i - 1 + (v - CURVA[i - 1]) / (double) (CURVA[i] - CURVA[i - 1])) * 5);
        return 100;
    }

    /** @return true si se debe permitir la carga normal, false si hay que suspenderla. */
    boolean decidir(Lectura l) {
        anotar(l);
        Estado nuevo = siguiente(l);
        // Cargar por falta de muestras no es una decisión: la primera de verdad no tiene que esperar.
        ciclos = anotadas < MUESTRAS_MINIMAS ? CICLOS_MINIMOS : nuevo == estado ? ciclos + 1 : 0;
        estado = nuevo;
        return estado == Estado.CARGANDO || estado == Estado.SIN_CABLE;
    }

    private Estado siguiente(Lectura l) {
        if (!l.enchufada) return Estado.SIN_CABLE;

        int v = mvReposo();
        boolean critica = nivel() <= SOC_CRITICO || v <= MV_BAJO;
        boolean pausada = estado == Estado.PAUSA_TEMPERATURA;
        boolean calor = l.temp >= (pausada ? CALOR_SIGUE : CALOR_PARA);
        boolean frio = l.temp <= (pausada ? FRIO_SIGUE : FRIO_PARA);
        if (frio || (calor && !critica)) return Estado.PAUSA_TEMPERATURA;

        if (l.mv >= MV_TOPE) return Estado.REPOSO;
        if (v <= MV_BAJO || anotadas < MUESTRAS_MINIMAS) return Estado.CARGANDO;

        boolean reposo = estado == Estado.REPOSO;
        if (ciclos < CICLOS_MINIMOS && (reposo || estado == Estado.CARGANDO)) return estado;
        // Al arrancar o conectar el cable se carga hasta el máximo; solo tras llegar se espera a bajar al mínimo.
        boolean cargar = reposo ? (creible ? l.soc <= min : v <= MV_VACIA) : (creible ? l.soc < max : v < MV_LLENA);
        return cargar ? Estado.CARGANDO : Estado.REPOSO;
    }
}
