package com.frako.portarretrato;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.frako.portarretrato.Cuidador.Estado;
import com.frako.portarretrato.Cuidador.Lectura;

import org.junit.Test;

import java.util.Random;

public class CuidadorTest {
    private final Cuidador c = new Cuidador();

    private static Lectura en(int soc, int mv) { return new Lectura(true, soc, mv, 0, 300); }
    private static Lectura a(int soc, int mv, int temp) { return new Lectura(true, soc, mv, 0, temp); }

    private void espera(Estado e, Lectura l) {
        boolean permitir = c.decidir(l);
        assertEquals(e, c.estado());
        assertEquals(e == Estado.CARGANDO || e == Estado.SIN_CABLE, permitir);
    }

    private void repetir(int n, Lectura l) { for (int i = 0; i < n; i++) c.decidir(l); }

    /** Con la lectura estable el tiempo suficiente para que cuente y pase la espera mínima. */
    private void estable(Estado e, Lectura l) { repetir(Cuidador.CICLOS_MINIMOS + Cuidador.MUESTRAS, l); espera(e, l); }

    @Test public void cargaHastaMaxYNoVuelveHastaMin() {
        estable(Estado.CARGANDO, en(30, 3750));
        estable(Estado.CARGANDO, en(59, 3865));
        estable(Estado.REPOSO, en(60, 3870));
        estable(Estado.REPOSO, en(51, 3843));
        estable(Estado.CARGANDO, en(50, 3840));
        estable(Estado.CARGANDO, en(55, 3850));
    }

    @Test public void alArrancarEntreLimitesCarga() { estable(Estado.CARGANDO, en(55, 3850)); }

    @Test public void alArrancarLlenaNoCarga() { espera(Estado.REPOSO, en(100, 4190)); }

    @Test public void noDecideHastaTenerMuestras() {
        for (int i = 1; i < Cuidador.MUESTRAS_MINIMAS; i++) espera(Estado.CARGANDO, en(65, 3900));
        espera(Estado.REPOSO, en(65, 3900));   // y entonces no espera los 10 min
    }

    @Test public void sinCableDejaLaCargaNormalYAlVolverDecideDeNuevo() {
        espera(Estado.CARGANDO, en(40, 3780));
        espera(Estado.SIN_CABLE, new Lectura(false, 58, 3850, -500, 300));
        espera(Estado.CARGANDO, en(57, 3850));
        espera(Estado.SIN_CABLE, new Lectura(false, 62, 3850, -500, 300));
        espera(Estado.REPOSO, en(62, 3870));
    }

    /** Lo que se midió en la GT-P3113 real: 99 % con 3.746 V y 74 mA entrando. */
    @Test public void medidorDescalibradoDeLaTabletReal() {
        estable(Estado.CARGANDO, new Lectura(true, 99, 3746, 74, 300));
        assertFalse(c.medidorCreible());
        assertTrue("nivel " + c.nivel(), c.nivel() >= 15 && c.nivel() <= 35);
        estable(Estado.CARGANDO, new Lectura(true, 99, 4050, 600, 300));   // 3.915 V en reposo
        estable(Estado.REPOSO, new Lectura(true, 99, 4055, 600, 300));     // 3.92 V en reposo
        estable(Estado.REPOSO, en(99, 3810));
        estable(Estado.CARGANDO, en(99, 3800));
    }

    /** Medido en la tablet: con la pantalla encendida, apagada o sin carga, la batería es la misma. */
    @Test public void laCorrienteNoCambiaElNivel() {
        for (int[] mvMa : new int[][]{{3737, -165}, {3839, 250}, {3778, 0}}) {
            Cuidador x = new Cuidador();
            for (int i = 0; i < 20; i++) x.anotar(new Lectura(true, 60, mvMa[0], mvMa[1], 300));
            assertTrue(mvMa[1] + " mA: " + x.nivel(), Math.abs(x.nivel() - 32) <= 3);
        }
    }

    /** Una tablet con batería, consumo con picos y la corriente promediada como la da el chip. */
    private static final class Tablet {
        final Cuidador cuidador = new Cuidador();
        final Random azar = new Random(1);
        final double ohmios;
        double mah, mediaMa;
        int soc = -1;             // -1: medidor perfecto
        int cargador, consumo = 500, picos;
        boolean pasoDirecto = true, permitir = true;

        Tablet(double carga, double ohmios) { mah = carga * 40; this.ohmios = ohmios; }

        double carga() { return mah / 40; }

        void ciclo() {   // 20 s
            // un pico cada 8 ciclos de media; la corriente promediada casi no lo ve
            int total = consumo + (picos > 0 && azar.nextInt(8) == 0 ? azar.nextInt(picos) : 0), medio = consumo + picos / 16;
            double media = permitir ? cargador - medio : cargador > 0 && pasoDirecto ? -1 : -medio;
            double ma = permitir ? cargador - total : cargador > 0 && pasoDirecto ? -1 : -total;
            mah += media * 20 / 3600;
            mediaMa += (media - mediaMa) * 0.82;   // constante de tiempo de unos 12 s
            double i = Math.max(0, Math.min(99.99, carga())) / 5;
            double reposo = Cuidador.CURVA[(int) i] + (i - (int) i) * (Cuidador.CURVA[(int) i + 1] - Cuidador.CURVA[(int) i]);
            permitir = cuidador.decidir(new Lectura(cargador > 0, soc < 0 ? (int) carga() : soc,
                    (int) (reposo + ma * ohmios), (int) mediaMa, 330));
        }
    }

    /** Girar la pantalla hacía saltar el porcentaje entre 9 y 64. */
    @Test public void losPicosDeConsumoNoMuevenElNivel() {
        Tablet t = new Tablet(38, 0.225);
        t.soc = 64;
        t.cargador = 560;
        t.picos = 900;
        for (int i = 0; i < 6; i++) t.ciclo();
        int min = 100, max = 0;
        for (int i = 0; i < 60; i++) {
            t.ciclo();
            min = Math.min(min, t.cuidador.nivel());
            max = Math.max(max, t.cuidador.nivel());
        }
        assertTrue(min + "-" + max + " %", min >= 34 && max <= 42);
    }

    @Test public void alConectarUnCargadorDeParedEmpiezaACargar() {
        for (int ciclos = 1; ciclos <= 60; ciclos += 7) {   // también recién abierta
            Tablet t = new Tablet(36, 0.225);
            t.soc = 62;
            for (int i = 0; i < ciclos; i++) t.ciclo();
            t.cargador = 1500;
            for (int i = 0; i < 90; i++) {
                t.ciclo();
                assertEquals("ciclo " + i, Estado.CARGANDO, t.cuidador.estado());
            }
        }
    }

    @Test public void elVoltajeParaLaCargaAunqueElMedidorDigaPoco() {
        estable(Estado.CARGANDO, en(20, 3750));
        espera(Estado.REPOSO, en(20, 4100));   // enseguida: el tope no espera
        estable(Estado.REPOSO, en(20, 3850));
    }

    @Test public void elVoltajeBajoObligaACargarSinEsperar() {
        estable(Estado.REPOSO, en(99, 3930));
        estable(Estado.REPOSO, en(99, 3900));
        espera(Estado.REPOSO, en(99, 3500));    // un pico suelto no cuenta
        int n = 0;
        while (!c.decidir(en(99, 3600))) n++;
        assertTrue("tardó " + n, n < Cuidador.MUESTRAS);
    }

    @Test public void noAlternaRapido() {
        estable(Estado.CARGANDO, en(99, 3700));
        repetir(Cuidador.MUESTRAS, en(99, 3930));
        espera(Estado.REPOSO, en(99, 3930));
        int n = 0;
        while (!c.decidir(en(99, 3750))) n++;
        assertTrue("reposo de " + n, n >= 20 && n <= Cuidador.CICLOS_MINIMOS);
    }

    /** En la frontera entre creer o no al medidor, los dos criterios nunca piden cosas opuestas. */
    @Test public void cambiarDeCriterioNoHaceAlternar() {
        for (int soc = 0; soc <= 100; soc++) for (int mv = 3610; mv < 4100; mv++) {
            Cuidador x = new Cuidador();
            Lectura l = en(soc, mv);
            for (int i = 0; i < Cuidador.MUESTRAS_MINIMAS; i++) x.decidir(l);
            boolean uno = x.estado() == Estado.CARGANDO, dos = trasUnRato(x, l);
            assertEquals("soc " + soc + " mv " + mv, uno, dos);
            for (int d = -3; d <= 3; d += 6) {
                boolean cerca = trasUnRato(x, en(soc, mv + d)), vuelve = trasUnRato(x, l);
                assertTrue("soc " + soc + " mv " + mv, !(dos != cerca && cerca != vuelve));
            }
        }
    }

    private static boolean trasUnRato(Cuidador x, Lectura l) {
        for (int i = 0; i < Cuidador.CICLOS_MINIMOS + Cuidador.MUESTRAS; i++) x.decidir(l);
        return x.decidir(l);
    }

    private boolean creibleCon(int soc, int mv) { repetir(Cuidador.MUESTRAS, en(soc, mv)); return c.medidorCreible(); }

    @Test public void volverACreerAlMedidorExigeMasAcuerdo() {
        assertTrue(creibleCon(60, 3800));    // 40 % por voltaje: 20 puntos
        assertFalse(creibleCon(60, 3796));
        assertFalse(creibleCon(60, 3800));
        assertTrue(creibleCon(60, 3840));    // 50 %: 10 puntos
    }

    @Test public void sinVoltajeSeUsaElMedidor() {
        c.anotar(en(70, 0));
        assertEquals(70, c.nivel());
    }

    @Test public void pausaPorCalorConHisteresis() {
        espera(Estado.CARGANDO, a(40, 3800, 449));
        espera(Estado.PAUSA_TEMPERATURA, a(41, 3810, 450));
        espera(Estado.PAUSA_TEMPERATURA, a(41, 3790, 400));
        espera(Estado.CARGANDO, a(41, 3790, 399));
    }

    @Test public void conPocaCargaElCalorNoImpideCargar() {
        espera(Estado.CARGANDO, a(15, 3650, 470));
        espera(Estado.PAUSA_TEMPERATURA, a(16, 3700, 470));
    }

    @Test public void pausaPorFrio() {
        espera(Estado.PAUSA_TEMPERATURA, a(10, 3500, 50));
        espera(Estado.PAUSA_TEMPERATURA, a(10, 3500, 80));
        espera(Estado.CARGANDO, a(10, 3500, 81));
    }

    @Test public void losLimitesSeAcotan() {
        c.limites(0, 100);
        assertEquals(80, c.max());
        assertEquals(30, c.min());
        c.limites(90, 60);
        assertEquals(60, c.max());
        assertEquals(55, c.min());
        c.limites(10, 10);
        assertEquals(40, c.max());
        assertEquals(30, c.min());
    }

    @Test public void unMesConMedidorBueno() {
        for (boolean pasoDirecto : new boolean[]{true, false}) {
            int[] r = unMes(pasoDirecto, 0.225, false);
            assertTrue("max " + r[1], r[1] <= 60);
            assertTrue("min " + r[0], r[0] >= 49);
            assertTrue("cambios " + r[2], r[2] > 0 && (!pasoDirecto || r[2] <= 6));
        }
    }

    /** Resistencia distinta de la supuesta (nueva o gastada) y medidor clavado en 99 %. */
    @Test public void unMesEnMalasCondiciones() {
        for (boolean pasoDirecto : new boolean[]{true, false}) for (boolean clavado : new boolean[]{false, true})
            for (double ohmios : new double[]{0.15, 0.225, 0.4}) {
                int[] r = unMes(pasoDirecto, ohmios, clavado);
                String caso = "directo " + pasoDirecto + ", " + ohmios + " ohm, clavado " + clavado + ": "
                        + r[0] + "-" + r[1] + " %, " + r[2] + " cambios, reposo mínimo " + r[3] + " ciclos";
                System.out.println(caso);
                assertTrue(caso, r[1] <= 80 && r[0] >= 20);
                assertTrue(caso, r[3] >= 20);   // unos 7 min; la carga puede cortarse antes: el tope no espera
            }
    }

    /** Un mes de 4000 mAh. @return {carga mínima, carga máxima, cambios, reposo más corto en ciclos}; salvo los cambios, tras el primer día. */
    private static int[] unMes(boolean pasoDirecto, double ohmios, boolean clavado) {
        Tablet t = new Tablet(30, ohmios);
        t.pasoDirecto = pasoDirecto;
        t.cargador = 1300;
        t.picos = 700;
        if (clavado) t.soc = 99;
        int[] r = {100, 0, 0, Integer.MAX_VALUE};
        int enReposo = 0;
        for (int paso = 0; paso < 30 * 24 * 180; paso++) {
            boolean antes = t.permitir, medir = paso > 24 * 180;
            t.ciclo();
            if (t.permitir != antes) r[2]++;
            if (t.permitir && !antes && medir) r[3] = Math.min(r[3], enReposo);
            enReposo = t.permitir ? 0 : enReposo + 1;
            if (medir) { r[0] = Math.min(r[0], (int) t.carga()); r[1] = Math.max(r[1], (int) t.carga()); }
        }
        return r;
    }
}
