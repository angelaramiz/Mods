package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F4: conducción entre materiales, conservación, radiación con distancia y muro. */
public class TransferenciaTermicaTest {

    private static double k(String id) {
        return Materiales.porId(id).orElseThrow().conduccionTermica();
    }

    @Test
    public void conduccionDeCobreMayorQueHierroYMayorQueLadrillo() {
        double kCobre = k("copper");
        double kHierro = k("iron");
        double kBrick = k("fire_brick");
        double cCobre = TransferenciaTermica.coeficienteConduccion(kCobre, kCobre);
        double cHierro = TransferenciaTermica.coeficienteConduccion(kHierro, kHierro);
        double cBrick = TransferenciaTermica.coeficienteConduccion(kBrick, kBrick);
        assertTrue("cobre conduce más que hierro", cCobre > cHierro);
        assertTrue("hierro conduce más que ladrillo refractario", cHierro > cBrick);
        assertTrue(cBrick > 0);
        double dCobre = TransferenciaTermica.transferencia(800, 100, kCobre, kCobre);
        double dHierro = TransferenciaTermica.transferencia(800, 100, kHierro, kHierro);
        double dBrick = TransferenciaTermica.transferencia(800, 100, kBrick, kBrick);
        assertTrue(dCobre > dHierro && dHierro > dBrick);
        assertTrue("el calor va del caliente al frío", dCobre > 0);
        assertEquals("frío no cede al caliente",
                -TransferenciaTermica.transferencia(100, 800, kCobre, kCobre),
                TransferenciaTermica.transferencia(800, 100, kCobre, kCobre), 1e-9);
    }

    @Test
    public void conduccionConservaTemperaturaYNoCruceNiNegativos() {
        double kA = k("iron"), kB = k("copper");
        for (double[] caso : new double[][]{{800, 100}, {100, 800}, {50, 50}, {1500, 20}}) {
            double[] r = TransferenciaTermica.aplicarTransferencia(caso[0], caso[1], kA, kB, 1.0);
            assertEquals("conserva la suma", caso[0] + caso[1], r[0] + r[1], 1e-9);
            assertTrue(r[0] >= 0 && r[1] >= 0);
            if (caso[0] > caso[1]) {
                assertTrue(r[0] <= caso[0] && r[0] >= r[1]);
            } else if (caso[1] > caso[0]) {
                assertTrue(r[1] <= caso[1] && r[1] >= r[0]);
            }
        }
        // límites
        assertEquals(0.0, TransferenciaTermica.transferencia(100, 100, kA, kB), 1e-12);
        assertEquals(20.0, TransferenciaTermica.limitar(-5, 20, 2000), 1e-9);
        assertEquals(2000.0, TransferenciaTermica.limitar(9999, 20, 2000), 1e-9);
        assertEquals(20.0, TransferenciaTermica.limitar(Double.NaN, 20, 2000), 1e-9);
    }

    @Test
    public void radiacionCaeConLaDistanciaYSeBloqueaConMuro() {
        assertEquals(1.0, TransferenciaTermica.atenuacionRadiacion(1), 1e-9);
        assertEquals(0.25, TransferenciaTermica.atenuacionRadiacion(2), 1e-9);
        double d3 = TransferenciaTermica.atenuacionRadiacion(3);
        assertTrue(d3 > 0 && d3 < 0.25);
        assertEquals("radio máximo 3", 0.0, TransferenciaTermica.atenuacionRadiacion(4), 1e-12);
        assertEquals(0.0, TransferenciaTermica.atenuacionRadiacion(0), 1e-12);

        double r1 = TransferenciaTermica.transferenciaRadiacion(1000, 100, 1, false);
        double r2 = TransferenciaTermica.transferenciaRadiacion(1000, 100, 2, false);
        double r3 = TransferenciaTermica.transferenciaRadiacion(1000, 100, 3, false);
        assertTrue(r1 > r2 && r2 > r3 && r3 > 0);
        assertEquals("un muro bloquea la radiación",
                0.0, TransferenciaTermica.transferenciaRadiacion(1000, 100, 1, true), 1e-12);
        assertEquals("fuera de radio máximo",
                0.0, TransferenciaTermica.transferenciaRadiacion(1000, 100, 4, false), 1e-12);
        assertEquals("receptor más caliente no recibe",
                0.0, TransferenciaTermica.transferenciaRadiacion(100, 1000, 1, false), 1e-12);
        // un muro refractario reduce (factor configurable)
        double conMuro = TransferenciaTermica.transferenciaRadiacion(1000, 100, 1, false, 3, 0.02, 0.3);
        assertTrue(conMuro < r1 && conMuro > 0);
        // parámetros y límites sanos
        TransferenciaTermica.Parametros p = new TransferenciaTermica.Parametros(99, -2, 0, -1, Double.NaN, 0).seguros();
        assertTrue(p.radioRadiacion() <= 8 && p.saltosConduccion() >= 0);
        assertTrue(p.intervaloTicks() >= 1 && p.coeficienteConduccion() > 0);
        assertTrue(p.temperaturaMaximaC() > 100);
    }
}
