package com.frako.portarretrato;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.frako.portarretrato.Recepcion.Entrada;
import com.frako.portarretrato.Recepcion.Entrega;
import com.frako.portarretrato.Recepcion.Estado;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class RecepcionTest {
    private static final long MINUTO = 60000;

    private long ahora = 1000;
    private final Recepcion r = new Recepcion(() -> ahora);
    private final byte[] foto = {1, 2, 3};

    private static String id(int n) { return String.format("%032x", n); }
    private String otroCodigo() { return r.codigo().equals("000000") ? "000001" : "000000"; }
    private String llave() { return r.entrar(r.codigo()).llave; }
    private Entrega entregar(int n) { return r.entregar(id(n), foto.clone()); }
    private void resolver(int n, String resultado) { assertNotNull(r.tomar(id(n))); assertTrue(r.resultado(id(n), resultado)); }

    /* ---- abrir y cerrar ---- */

    @Test public void empiezaCerrada() {
        assertFalse(r.abierta());
        assertEquals("{\"abierta\":false}", r.estadoJson("http://192.168.1.2:8080"));
        assertNull(r.entrar("000000").llave);
    }

    @Test public void codigoDeSeisCifrasYNuevoEnCadaApertura() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            r.abrir(1280);
            assertTrue(r.codigo(), r.codigo().matches("[0-9]{6}"));
            vistos.add(r.codigo());
        }
        assertTrue(vistos.size() > 45);
    }

    @Test public void elLadoSeAcota() {
        r.abrir(10);
        assertEquals(320, r.lado());
        r.abrir(100000);
        assertEquals(4096, r.lado());
        r.abrir(1280);
        assertEquals(1280, r.lado());
    }

    @Test public void estadoEnJson() {
        r.abrir(1280);
        assertEquals("{\"abierta\":true,\"direccion\":\"http://192.168.1.2:8080\",\"codigo\":\"" + r.codigo()
                        + "\",\"equipos\":0,\"recibiendo\":false,\"recibidas\":0,\"pendiente\":null}",
                r.estadoJson("http://192.168.1.2:8080"));
        assertTrue(r.estadoJson(null).contains("\"direccion\":null"));
        llave();
        r.empezar();
        entregar(1);
        String j = r.estadoJson(null);
        assertTrue(j, j.contains("\"equipos\":1,\"recibiendo\":true,\"recibidas\":0,\"pendiente\":\"" + id(1) + "\""));
        r.cerrar();
        assertEquals("{\"abierta\":false}", r.estadoJson(null));
    }

    /* ---- código y llaves ---- */

    @Test public void elCodigoCorrectoDaUnaLlaveYElEquivocadoNo() {
        r.abrir(1280);
        assertNull(r.entrar(otroCodigo()).llave);
        assertNull(r.entrar(null).llave);
        String a = llave(), b = llave();
        assertTrue(a, a.matches("[0-9a-f]{32}"));
        assertNotEquals(a, b);
        assertTrue(r.vale(a));
        assertTrue(r.vale(b));
        assertFalse(r.vale(id(7)));
        assertFalse(r.vale(null));
    }

    @Test public void alCerrarYAbrirNoValeNadaDeLoAnterior() {
        r.abrir(1280);
        String codigo = r.codigo(), llave = llave();
        r.cerrar();
        assertFalse(r.vale(llave));
        assertNull(r.entrar(codigo).llave);
        r.abrir(1280);
        assertFalse(r.vale(llave));
    }

    @Test public void cincoFallosBloqueanUnMinutoSinEcharAQuienYaEntro() {
        r.abrir(1280);
        String llave = llave();
        for (int i = 0; i < 5; i++) assertEquals(0, r.entrar(otroCodigo()).espera);
        Entrada e = r.entrar(r.codigo());
        assertNull(e.llave);
        assertEquals(60, e.espera);
        assertTrue(r.vale(llave));
        ahora += 18000;
        assertEquals(42, r.entrar(r.codigo()).espera);
        ahora += 42000;
        assertNotNull(llave());
    }

    @Test public void unAciertoPoneLosFallosACero() {
        r.abrir(1280);
        for (int i = 0; i < 4; i++) r.entrar(otroCodigo());
        llave();
        for (int i = 0; i < 4; i++) r.entrar(otroCodigo());
        assertNotNull(llave());
    }

    /* ---- entregas ---- */

    @Test public void unaEntregaSeRecogeYSeGuarda() {
        r.abrir(1280);
        Entrega e = entregar(1);
        assertEquals(Estado.ESPERANDO, e.estado);
        assertArrayEquals(foto, r.tomar(id(1)));
        assertEquals(Estado.GUARDANDO, e.estado);
        assertNull("los datos se sueltan al recogerlos", e.datos);
        assertNull(r.tomar(id(1)));
        assertTrue(r.resultado(id(1), "guardada"));
        assertEquals(Estado.GUARDADA, e.estado);
        assertTrue(r.estadoJson(null).contains("\"recibidas\":1"));
    }

    @Test public void lasIlegiblesNoCuentan() {
        r.abrir(1280);
        entregar(1);
        resolver(1, "ilegible");
        assertTrue(r.estadoJson(null).contains("\"recibidas\":0"));
    }

    @Test public void resultadosInvalidosNoSeAceptan() {
        r.abrir(1280);
        entregar(1);
        assertFalse(r.resultado(id(1), "guardada"));   // todavía no la recogió nadie
        r.tomar(id(1));
        assertFalse(r.resultado(id(1), "otra cosa"));
        assertFalse(r.resultado(id(9), "guardada"));
        assertNull(r.tomar(id(9)));
    }

    @Test public void seRecogenPorOrdenDeLlegada() {
        r.abrir(1280);
        entregar(5);
        entregar(3);
        assertTrue(r.estadoJson(null).contains("\"pendiente\":\"" + id(5) + "\""));
        r.tomar(id(5));
        assertTrue(r.estadoJson(null).contains("\"pendiente\":\"" + id(3) + "\""));
    }

    @Test public void reintentarNoRepite() {
        r.abrir(1280);
        Entrega e = entregar(1);
        assertSame(e, entregar(1));
        r.tomar(id(1));
        assertSame(e, entregar(1));
        assertEquals(Estado.GUARDANDO, e.estado);
        r.resultado(id(1), "guardada");
        assertSame(e, entregar(1));
        assertEquals(Estado.GUARDADA, e.estado);
        assertNull(e.datos);
        assertTrue(r.estadoJson(null).contains("\"recibidas\":1"));
    }

    @Test public void unaIlegibleSeRespondeIgual() {
        r.abrir(1280);
        entregar(1);
        resolver(1, "ilegible");
        assertEquals(Estado.ILEGIBLE, entregar(1).estado);
    }

    @Test public void sinEspacioOFalloVuelvenAEsperar() {
        r.abrir(1280);
        for (String resultado : new String[]{"lleno", "fallo"}) {
            int n = resultado.equals("lleno") ? 1 : 2;
            entregar(n);
            resolver(n, resultado);
            Entrega e = entregar(n);
            assertEquals(Estado.ESPERANDO, e.estado);
            assertArrayEquals(foto, r.tomar(id(n)));
            r.resultado(id(n), "guardada");
        }
    }

    @Test public void alCerrarLoNoRecogidoSeCancelaYLoRecogidoAdmiteResultado() {
        r.abrir(1280);
        Entrega a = entregar(1), b = entregar(2);
        r.tomar(id(1));
        r.cerrar();
        assertTrue(b.cortada);
        assertNull(b.datos);
        assertNull(r.tomar(id(2)));
        assertTrue(r.resultado(id(1), "guardada"));
        assertEquals(Estado.GUARDADA, a.estado);
    }

    @Test public void siNadieLaRecogeSeSueltan() {
        r.abrir(1280);
        Entrega e = entregar(1);
        assertEquals(Estado.FALLO, r.esperar(e, 20, 20));
        assertNull(e.datos);
        assertEquals(Estado.ESPERANDO, entregar(1).estado);
    }

    @Test public void siSeRecogioPeroNoHayResultadoSigueGuardando() {
        r.abrir(1280);
        Entrega e = entregar(1);
        r.tomar(id(1));
        assertEquals(Estado.GUARDANDO, r.esperar(e, 20, 20));
        r.resultado(id(1), "guardada");
        assertEquals(Estado.GUARDADA, r.esperar(entregar(1), 20, 20));
    }

    /* ---- caducidad ---- */

    @Test public void caducaALos10MinutosSinActividad() {
        r.abrir(1280);
        ahora += 10 * MINUTO - 1;
        assertFalse(r.caducar());
        ahora += 1;
        assertTrue(r.caducar());
        assertFalse(r.abierta());
        assertFalse(r.caducar());
    }

    @Test public void preguntarOFallarNoCuentaComoActividad() {
        r.abrir(1280);
        ahora += 9 * MINUTO;
        r.estadoJson(null);
        r.entrar(otroCodigo());
        ahora += MINUTO;
        assertTrue(r.caducar());
    }

    @Test public void aceptarUnCodigoYRecibirFotosRenuevanElPlazo() {
        r.abrir(1280);
        ahora += 9 * MINUTO;
        llave();
        ahora += 9 * MINUTO;
        assertFalse(r.caducar());
        entregar(1);
        ahora += 9 * MINUTO;
        assertFalse(r.caducar());
        resolver(1, "guardada");
        ahora += 9 * MINUTO;
        assertFalse(r.caducar());
        ahora += MINUTO;
        assertTrue(r.caducar());
    }

    @Test public void noCaducaMientrasRecibe() {
        r.abrir(1280);
        r.empezar();
        ahora += 30 * MINUTO;
        assertFalse(r.caducar());
        r.terminar();
        assertTrue(r.caducar());
    }
}
