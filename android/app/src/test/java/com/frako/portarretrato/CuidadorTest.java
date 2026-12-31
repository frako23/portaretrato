package com.frako.portarretrato;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.frako.portarretrato.Cuidador.Estado;
import com.frako.portarretrato.Cuidador.Lectura;

import org.junit.Test;

public class CuidadorTest {
    private final Cuidador c = new Cuidador();

    private static Lectura en(int soc, int mv) { return new Lectura(true, soc, mv, 0, 300); }
    private static Lectura a(int soc, int mv, int temp) { return new Lectura(true, soc, mv, 0, temp); }

    private void espera(Estado e, Lectura l) {
        boolean permitir = c.decidir(l);
        assertEquals(e, c.estado());
        assertEquals(e == Estado.CARGANDO || e == Estado.SIN_CABLE, permitir);
    }

    @Test public void cargaHastaMaxYNoVuelveHastaMin() {
        espera(Estado.CARGANDO, en(30, 3750));
        repetir(40, en(59, 3950));
        espera(Estado.CARGANDO, en(59, 3950));
        espera(Estado.REPOSO, en(60, 3960));
        repetir(40, en(51, 3830));
        espera(Estado.REPOSO, en(51, 3830));
        espera(Estado.CARGANDO, en(50, 3820));
        espera(Estado.CARGANDO, en(55, 3930));
    }

    @Test public void alArrancarEntreLimitesNoCarga() { espera(Estado.REPOSO, en(55, 3850)); }

    @Test public void alArrancarLlenaNoCarga() { espera(Estado.REPOSO, en(100, 4190)); }

    @Test public void sinCableDejaLaCargaNormalYAlVolverDecideDeNuevo() {
        espera(Estado.CARGANDO, en(40, 3780));
        espera(Estado.SIN_CABLE, new Lectura(false, 58, 3850, -500, 300));
        espera(Estado.REPOSO, en(57, 3850));
    }

    private void repetir(int n, Lectura l) { for (int i = 0; i < n; i++) c.decidir(l); }

    /** Lo que se midió en la GT-P3113 real: 99 % con 3.746 V y 74 mA entrando. */
    @Test public void medidorDescalibradoDeLaTabletReal() {
        Lectura real = new Lectura(true, 99, 3746, 74, 300);
        assertFalse(c.medidorCreible(real));
        assertTrue("nivel " + c.nivel(real), c.nivel(real) >= 15 && c.nivel(real) <= 35);
        espera(Estado.CARGANDO, real);
        repetir(40, real);
        espera(Estado.CARGANDO, new Lectura(true, 99, 3950, 600, 300));   // 3.86 V en reposo
        espera(Estado.REPOSO, new Lectura(true, 99, 4010, 600, 300));     // 3.92 V en reposo
        repetir(40, en(99, 3890));
        espera(Estado.REPOSO, en(99, 3810));
        espera(Estado.CARGANDO, en(99, 3800));
    }

    @Test public void elVoltajeParaLaCargaAunqueElMedidorDigaPoco() {
        espera(Estado.CARGANDO, en(20, 3750));
        espera(Estado.REPOSO, en(20, 4100));   // enseguida: el tope no espera
        repetir(40, en(20, 4000));
        espera(Estado.REPOSO, en(20, 3850));
    }

    @Test public void elVoltajeBajoObligaACargarEnseguida() {
        espera(Estado.REPOSO, en(99, 3900));
        espera(Estado.CARGANDO, en(99, 3600));
    }

    @Test public void noAlternaRapido() {
        espera(Estado.CARGANDO, en(99, 3700));
        for (int i = 0; i < Cuidador.CICLOS_MINIMOS; i++) espera(Estado.CARGANDO, en(99, 3930));
        espera(Estado.REPOSO, en(99, 3930));
        for (int i = 0; i < Cuidador.CICLOS_MINIMOS; i++) espera(Estado.REPOSO, en(99, 3750));
        espera(Estado.CARGANDO, en(99, 3750));
    }

    /** En la frontera entre creer o no al medidor, los dos criterios nunca piden cosas opuestas. */
    @Test public void cambiarDeCriterioNoHaceAlternar() {
        for (int soc = 0; soc <= 100; soc++) for (int mv = 3610; mv < 4100; mv++) {
            Cuidador x = new Cuidador();
            boolean uno = x.decidir(en(soc, mv));
            for (int i = 0; i < 80; i++) x.decidir(en(soc, mv));
            boolean dos = x.decidir(en(soc, mv));
            for (int d = -3; d <= 3; d += 6) {
                boolean cerca = x.decidir(en(soc, mv + d));
                for (int i = 0; i < 40; i++) x.decidir(en(soc, mv + d));
                boolean vuelve = x.decidir(en(soc, mv));
                assertTrue("soc " + soc + " mv " + mv, !(dos != cerca && cerca != vuelve));
            }
            assertEquals("soc " + soc + " mv " + mv, uno, dos);
        }
    }

    @Test public void volverACreerAlMedidorExigeMasAcuerdo() {
        assertTrue(c.medidorCreible(en(65, 3800)));    // 40 % por voltaje: 25 puntos
        assertFalse(c.medidorCreible(en(65, 3796)));
        assertFalse(c.medidorCreible(en(65, 3800)));
        assertTrue(c.medidorCreible(en(65, 3840)));    // 50 %: 15 puntos
    }

    @Test public void sinVoltajeSeUsaElMedidor() { assertEquals(70, c.nivel(en(70, 0))); }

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
        for (int maEnReposo : new int[]{-3, -600}) {   // con y sin paso directo del cargador a la tablet
            int[] r = unMes(maEnReposo, 0.15, false);
            assertTrue("max " + r[1], r[1] <= 60);
            assertTrue("min " + r[0], r[0] >= 49);
            assertTrue("cambios " + r[2], r[2] > 0 && (maEnReposo != -3 || r[2] <= 12));
        }
    }

    /** Batería gastada (el doble de resistencia que la supuesta) y medidor clavado en 99 %. */
    @Test public void unMesEnMalasCondiciones() {
        for (int maEnReposo : new int[]{-3, -600}) for (boolean clavado : new boolean[]{false, true})
            for (double ohmios : new double[]{0.15, 0.30}) {
                int[] r = unMes(maEnReposo, ohmios, clavado);
                String caso = maEnReposo + " mA, " + ohmios + " ohm, clavado " + clavado + ": " + r[0] + "-" + r[1] + " %, " + r[2] + " cambios, reposo mínimo " + r[3] + " ciclos";
                System.out.println(caso);
                assertTrue(caso, r[1] <= 70 && r[0] >= 35);
                assertTrue(caso, r[2] > 0 && r[3] >= Cuidador.CICLOS_MINIMOS);   // la carga puede cortarse antes: el tope no espera
            }
    }

    /** Un mes simulado de 4000 mAh. @return {carga mínima, carga máxima, cambios, reposo más corto en ciclos}; salvo los cambios, tras el primer día. */
    private static int[] unMes(int maEnReposo, double ohmios, boolean clavado) {
        Cuidador s = new Cuidador();
        double mah = 1200;
        int[] r = {100, 0, 0, Integer.MAX_VALUE};
        int enReposo = 0;
        boolean antes = true;
        for (int paso = 0; paso < 30 * 24 * 180; paso++) {   // ciclos de 20 s
            int soc = (int) (mah / 40), ma = antes ? 800 : maEnReposo;
            int mv = (int) (3500 + soc * 6.5 + ma * ohmios);   // voltaje aproximado
            boolean permitir = s.decidir(new Lectura(true, clavado ? 99 : soc, mv, ma, 330));
            if (permitir != antes) r[2]++;
            if (permitir && !antes && paso > 24 * 180) r[3] = Math.min(r[3], enReposo);
            enReposo = permitir ? 0 : enReposo + 1;
            antes = permitir;
            mah += (permitir ? 800 : maEnReposo) * 20 / 3600.0;
            if (paso > 24 * 180) { r[0] = Math.min(r[0], soc); r[1] = Math.max(r[1], soc); }
        }
        return r;
    }
}
