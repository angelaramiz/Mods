package com.angel.erosionflow.atmos;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** H6-F3: dispersión por altura de chimenea, viento, conservación y obstrucción. */
public class HumosTest {

    private static Emisiones.Tasa muestra() {
        return new Emisiones.Tasa(180, 0, 0, 50, 0, 0, 0, 40, 80);
    }

    @Test
    public void dispersion_creceConLaAlturaHastaElTope() {
        float h1 = Humos.dispersionParaAltura(1, 1f, 32);
        float h8 = Humos.dispersionParaAltura(8, 1f, 32);
        float h16 = Humos.dispersionParaAltura(16, 1f, 32);
        float h32 = Humos.dispersionParaAltura(32, 1f, 32);
        float h999 = Humos.dispersionParaAltura(999, 1f, 32);
        assertTrue(h1 > 0 && h1 < h8 && h8 < h16 && h16 < h32);
        assertEquals(Humos.DISPERSION_MAX, h32, 1e-6f);
        assertEquals(h32, h999, 1e-6f);
        assertEquals(0f, Humos.dispersionParaAltura(0, 1f, 32), 0f);
        assertTrue(Humos.alcance(32, 32) > Humos.alcance(1, 32));
    }

    @Test
    public void mismaFuente_masAltaMenorContaminacionLocal() {
        Emisiones.Tasa entrada = muestra();
        int local1 = Humos.repartir(entrada, 1, 1f, 0f, 32, false).stream()
                .filter(r -> r.dx() == 0 && r.dz() == 0).findFirst().orElseThrow().tasa().totalDanino();
        int local8 = Humos.repartir(entrada, 8, 1f, 0f, 32, false).stream()
                .filter(r -> r.dx() == 0 && r.dz() == 0).findFirst().orElseThrow().tasa().totalDanino();
        int local32 = Humos.repartir(entrada, 32, 1f, 0f, 32, false).stream()
                .filter(r -> r.dx() == 0 && r.dz() == 0).findFirst().orElseThrow().tasa().totalDanino();
        assertTrue(local1 > local8);
        assertTrue(local8 > local32);
        assertTrue(local32 >= 0);
    }

    @Test
    public void chimeneaNoDuplicaNiEliminaEmision() {
        Emisiones.Tasa entrada = muestra();
        for (int h : new int[]{0, 1, 4, 8, 16, 32}) {
            for (float ang : new float[]{0f, (float) Math.PI / 2f, 1.1f}) {
                List<Humos.Reparto> partes = Humos.repartir(entrada, h, 1.2f, ang, 32, false);
                assertEquals("la suma de repartos conserva la emisión (h=" + h + ")",
                        entrada, Humos.sumar(partes));
            }
        }
    }

    @Test
    public void repartoVaPrincipalmenteEnDireccionDelViento() {
        Emisiones.Tasa entrada = muestra();
        List<Humos.Reparto> este = Humos.repartir(entrada, 16, 1f, 0f, 32, false);
        int local = 0, east = 0, south = 0, otros = 0;
        for (Humos.Reparto r : este) {
            if (r.dx() == 0 && r.dz() == 0) local = r.tasa().totalDanino();
            else if (r.dx() > 0 && r.dz() == 0) east += r.tasa().totalDanino();
            else if (r.dz() != 0) south += r.tasa().totalDanino();
            else otros += r.tasa().totalDanino();
        }
        assertTrue("hay reparto al este", east > 0);
        assertEquals("no hay reparto al sur con viento al este", 0, south);
        assertEquals("no hay reparto contra el viento", 0, otros);
        assertTrue("la mayor parte de lo dispersado va en dirección del viento", east > local);

        List<Humos.Reparto> sur = Humos.repartir(entrada, 16, 1f, (float) Math.PI / 2f, 32, false);
        int southGain = 0;
        for (Humos.Reparto r : sur) if (r.dz() > 0) southGain += r.tasa().totalDanino();
        assertTrue(southGain > 0);
    }

    @Test
    public void salidaObstruida_emiteComoSinChimenea() {
        Emisiones.Tasa entrada = muestra();
        List<Humos.Reparto> partes = Humos.repartir(entrada, 16, 1f, 0f, 32, true);
        assertEquals(1, partes.size());
        assertEquals(0, partes.get(0).dx());
        assertEquals(0, partes.get(0).dz());
        assertEquals(entrada, partes.get(0).tasa());
    }

    @Test
    public void varianteIndustrial_dispersaMasQueLaDeLadrillo() {
        Emisiones.Tasa entrada = muestra();
        float ladrillo = Humos.dispersionParaAltura(10, 1.00f, 32);
        float arcilla = Humos.dispersionParaAltura(10, 1.15f, 32);
        float silice = Humos.dispersionParaAltura(10, 1.25f, 32);
        float magnesita = Humos.dispersionParaAltura(10, 1.35f, 32);
        assertTrue(ladrillo < arcilla && arcilla < silice && silice < magnesita);
    }

    @Test
    public void direccionRejilla_cubreOchoRumbos() {
        assertArrayEquals(new int[]{1, 0}, Humos.direccionRejilla(0f));
        assertArrayEquals(new int[]{0, 1}, Humos.direccionRejilla((float) Math.PI / 2f));
        assertArrayEquals(new int[]{-1, 0}, Humos.direccionRejilla((float) Math.PI));
        assertArrayEquals(new int[]{0, -1}, Humos.direccionRejilla((float) (3 * Math.PI / 2)));
    }
}
