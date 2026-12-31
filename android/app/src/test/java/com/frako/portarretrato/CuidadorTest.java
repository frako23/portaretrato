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
        espera(Estado.CARGANDO, en(59, 3950));
        espera(Estado.REPOSO, en(60, 3960));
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

    @Test public void elVoltajeParaLaCargaAunqueElMedidorDigaPoco() {
        espera(Estado.CARGANDO, en(35, 3800));
        espera(Estado.REPOSO, en(40, 4100));
        espera(Estado.REPOSO, en(40, 4050));   // el medidor miente: sigue llena
        espera(Estado.REPOSO, en(40, 3900));
        espera(Estado.CARGANDO, en(40, 3890));
    }

    @Test public void elVoltajeBajoObligaACargarAunqueElMedidorDigaMucho() {
        espera(Estado.REPOSO, en(80, 3700));
        espera(Estado.CARGANDO, en(80, 3600));
        espera(Estado.CARGANDO, en(80, 3700));
        espera(Estado.REPOSO, en(80, 3750));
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

    /** Un mes simulado de 4000 mAh, con y sin paso directo del cargador a la tablet. */
    @Test public void simulacionDeUnMes() {
        for (int maEnReposo : new int[]{-3, -600}) {
            Cuidador s = new Cuidador();
            double mah = 1200;
            int cambios = 0, max = 0, min = 100;
            boolean antes = true;
            for (int paso = 0; paso < 30 * 24 * 180; paso++) {   // ciclos de 20 s
                int soc = (int) (mah / 40);
                double reposo = 3500 + soc * 6.5;                // voltaje aproximado sin carga
                boolean permitir = s.decidir(new Lectura(true, soc,
                        (int) (reposo + (antes ? 800 : maEnReposo) * 0.15), 0, 330));
                if (permitir != antes) cambios++;
                antes = permitir;
                mah += (permitir ? 800 : maEnReposo) * 20 / 3600.0;
                if (paso > 24 * 180) { max = Math.max(max, soc); min = Math.min(min, soc); }
            }
            assertTrue("max " + max, max <= 60);
            assertTrue("min " + min, min >= 49);
            if (maEnReposo == -3) assertTrue("cambios " + cambios, cambios <= 12);
            assertFalse(cambios == 0);
        }
    }
}
