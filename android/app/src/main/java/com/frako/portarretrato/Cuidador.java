package com.frako.portarretrato;

/**
 * Decide si la batería debe cargarse. Lógica pura, sin Android, para poder probarla.
 *
 * Lo que más envejece una batería de litio siempre enchufada es pasar meses al 100 % y con calor.
 * Por eso se carga solo hasta {@code max}, se deja en reposo y no se vuelve a cargar hasta {@code min};
 * y no se carga con la batería caliente o fría.
 *
 * El voltaje acompaña siempre al porcentaje: en baterías viejas el medidor se descalibra, y el
 * voltaje es lo que de verdad daña la celda.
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
    }

    // Voltajes de una celda de 4.20 V
    static final int MV_TOPE = 4100;          // no seguir cargando, diga lo que diga el porcentaje
    static final int MV_LLENO_MINIMO = 3750;  // por debajo no me creo que ya llegó a max
    static final int MV_RECARGA = 3900;       // por encima no me creo que ya bajó a min
    static final int MV_BAJO = 3600;          // cargar, diga lo que diga el porcentaje

    // Temperaturas. El kernel tiene su propio corte más permisivo: 50 °C y -5 °C.
    static final int CALOR_PARA = 450, CALOR_SIGUE = 400;
    static final int FRIO_PARA = 50, FRIO_SIGUE = 80;
    static final int SOC_CRITICO = 15;        // con tan poca carga manda el límite de calor del kernel

    private int max = 60, min = 50;
    private Estado estado = Estado.SIN_CABLE;

    /** Acota los límites a valores sensatos: max entre 40 y 80, min entre 30 y max - 5. */
    void limites(int nuevoMin, int nuevoMax) {
        max = Math.max(40, Math.min(80, nuevoMax));
        min = Math.max(30, Math.min(max - 5, nuevoMin));
    }

    int max() { return max; }
    int min() { return min; }
    Estado estado() { return estado; }

    /** @return true si se debe permitir la carga normal, false si hay que suspenderla. */
    boolean decidir(Lectura l) {
        estado = siguiente(l);
        return estado == Estado.CARGANDO || estado == Estado.SIN_CABLE;
    }

    private Estado siguiente(Lectura l) {
        if (!l.enchufada) return Estado.SIN_CABLE;

        boolean critica = l.soc <= SOC_CRITICO || l.mv <= MV_BAJO;
        boolean pausada = estado == Estado.PAUSA_TEMPERATURA;
        boolean calor = l.temp >= (pausada ? CALOR_SIGUE : CALOR_PARA);
        boolean frio = l.temp <= (pausada ? FRIO_SIGUE : FRIO_PARA);
        if (frio || (calor && !critica)) return Estado.PAUSA_TEMPERATURA;

        boolean vacia = l.mv <= MV_BAJO || (l.soc <= min && l.mv < MV_RECARGA);
        boolean llena = l.mv >= MV_TOPE || (l.soc >= max && l.mv >= MV_LLENO_MINIMO);
        if (estado == Estado.CARGANDO) return llena ? Estado.REPOSO : Estado.CARGANDO;
        return vacia ? Estado.CARGANDO : Estado.REPOSO;
    }
}
