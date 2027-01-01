package com.angel.erosionflow;

import com.angel.erosionflow.blocks.CarbonizationPileBlock;
import com.angel.erosionflow.cobre.CarbonizacionLogica;
import com.angel.erosionflow.cobre.EmisionesH18;
import com.angel.erosionflow.cobre.EstadoPila;
import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.HornoArcillaLogica;
import com.angel.erosionflow.cobre.MineralesCobre;
import com.angel.erosionflow.cobre.RevestimientoHorno;
import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.edad.RegistroEras;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.EstadoTermico;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.ReglasLava;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import static org.junit.Assert.*;

/** H18-F1: eras, carbonización, horno de arcilla, grados, emisiones y revestimiento. */
public class EdadCobreF1Test extends BootstrapTest {

    // ---- API de eras ----
    @Test
    public void ordenDeEras_piedraCobreBronce() {
        assertEquals(Era.PIEDRA.siguiente(), Era.COBRE);
        assertEquals(Era.COBRE.siguiente(), Era.BRONCE);
        assertEquals(Era.BRONCE.siguiente(), Era.HIERRO);
        assertTrue(Era.COBRE.esAlMenos(Era.PIEDRA));
        assertFalse(Era.PIEDRA.esAlMenos(Era.COBRE));
        assertTrue(Era.BRONCE.esAlMenos(Era.COBRE));
        assertEquals(10, Era.values().length);
    }

    @Test
    public void registroDeEras_desbloqueaSinRetrocederYPersiste() {
        RegistroEras r = new RegistroEras();
        UUID a = UUID.randomUUID();
        assertEquals(Era.PIEDRA, r.era(a));
        assertTrue(r.cobreDeHorno(a));
        assertEquals(Era.COBRE, r.era(a));
        assertFalse("no debe volver a desbloquear ni retroceder", r.desbloquear(a, Era.PIEDRA));
        assertFalse(r.cobreDeHorno(a));
        assertTrue(r.desbloquear(a, Era.BRONCE));
        assertEquals(Era.BRONCE, r.era(a));
        assertFalse(r.desbloquear(a, Era.COBRE));
        // persistencia NBT
        CompoundTag tag = r.guardar();
        RegistroEras cargado = RegistroEras.cargar(tag);
        assertEquals(Era.BRONCE, cargado.era(a));
        assertEquals(Era.PIEDRA, cargado.era(UUID.randomUUID()));
        assertTrue(cargado.puedeFabricar(a, Era.COBRE));
    }

    // ---- Pila de carbonización ----
    @Test
    public void carbonizacion_antesYDespuesDelDiaYMultiplicador() {
        assertEquals(24000, CarbonizacionLogica.duracionTicks(1.0));
        assertEquals(12000, CarbonizacionLogica.duracionTicks(2.0));
        assertEquals(48000, CarbonizacionLogica.duracionTicks(0.5));
        assertEquals(24000, CarbonizacionLogica.duracionTicks(Double.NaN));
        EstadoPila e = new EstadoPila();
        e.agregarTronco(1000L);
        assertEquals(1, e.troncos());
        long fin = 1000L + 24000L;
        assertFalse(CarbonizacionLogica.completa(1000L, fin - 1, 1.0));
        assertTrue(CarbonizacionLogica.completa(1000L, fin, 1.0));
        assertTrue(CarbonizacionLogica.completa(1000L, 1000L + 12000L, 2.0));
        assertFalse(CarbonizacionLogica.completa(1000L, 1000L + 11999L, 2.0));
        assertEquals(0.5, CarbonizacionLogica.progreso(1000L, 13000L, 1.0), 1e-9);
        // la pila completa sola por tiempo transcurrido
        assertFalse(e.listo());
        assertFalse(e.actualizar(fin - 1, 1.0));
        assertTrue(e.actualizar(fin, 1.0));
        assertTrue(e.listo());
        assertEquals(24000, CarbonizacionLogica.TICKS_BASE);
    }

    @Test
    public void carbonizacion_persistenciaYEmisionUnica() {
        EstadoPila e = new EstadoPila();
        e.agregarTronco(500L);
        e.agregarTronco(900L);
        assertEquals(2, e.troncos());
        CompoundTag tag = e.guardar();
        EstadoPila cargada = EstadoPila.cargar(tag);
        assertEquals(2, cargada.troncos());
        assertEquals(500L, cargada.inicioTick());
        assertTrue(cargada.actualizar(500L + 24000L, 1.0));
        // estado listo también persiste y el humo se reclama una sola vez
        EstadoPila lista = EstadoPila.cargar(cargada.guardar());
        assertTrue(lista.listo());
        assertTrue(lista.reclamarEmision());
        assertFalse("no debe emitir dos veces", lista.reclamarEmision());
        assertFalse(EstadoPila.cargar(lista.guardar()).reclamarEmision());
        lista.cobrar();
        assertTrue(lista.inactivo());
        assertTrue("un bloque vacío no guarda datos", lista.guardar().isEmpty());
    }

    @Test
    public void pila_noRecreaBlockEntityEnSetLevel() throws Exception {
        // H18 fix ronda 2: setLevel()+execute() síncrono llamaba a getBlockEntity()
        // antes de registrar el BE y causaba StackOverflowError en servidor dedicado.
        Path raiz = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        String be = Files.readString(raiz.resolve("blocks/CarbonizationPileBlockEntity.java"),
                StandardCharsets.UTF_8);
        assertFalse("no debe sobrescribir setLevel", be.contains("void setLevel("));
        assertFalse("no debe usar getServer().execute en la carga", be.contains("getServer().execute"));
        assertTrue("debe inicializar en onLoad() de Forge", be.contains("public void onLoad()"));
        assertTrue("debe diferir al siguiente tick", be.contains("TickTask") && be.contains("servidor.tell("));
        assertTrue("debe comprobar que el BE sigue vivo/cargado antes de consultar",
                be.contains("!isRemoved()") && be.contains("isLoaded(worldPosition)")
                        && be.contains("getBlockEntity(worldPosition) == this"));
    }

    // ---- Horno de arcilla ----
    @Test
    public void hornoSinFuelleNoFunde_yConFuelleAlcanzaFusion() {
        double fusion = HornoArcillaLogica.fusionCobre();
        assertEquals(1085.0, fusion, 1e-6);
        double t = 20.0;
        double sinFuelle = FuentesCalor.maxCarbonVegetal(false);
        double conFuelle = FuentesCalor.maxCarbonVegetal(true);
        assertEquals(900.0, sinFuelle, 1e-6);
        assertEquals(1150.0, conFuelle, 1e-6);
        double tSin = 20.0, tCon = 20.0;
        for (int i = 0; i < 600; i++) {
            tSin = HornoArcillaLogica.avanzarTemperatura(tSin, sinFuelle, Era.COBRE, 1, 60, 1.0);
            tCon = HornoArcillaLogica.avanzarTemperatura(tCon, conFuelle, Era.COBRE, 1, 60, 1.0);
        }
        assertTrue("sin fuelle no llega a 1,085 °C: " + tSin, tSin < 900.0);
        assertFalse(HornoArcillaLogica.alcanzaFusion(tSin, fusion));
        assertFalse(HornoArcillaLogica.evaluar("erosionflow:native_copper_normal", tSin,
                Era.COBRE, true).aceptado());
        assertTrue("con fuelle debe alcanzar ~1,085 °C: " + tCon,
                HornoArcillaLogica.alcanzaFusion(tCon, fusion));
        assertTrue(tCon <= HornoArcillaLogica.maxTemperatura(Era.COBRE) + 1e-6);
        assertTrue(HornoArcillaLogica.evaluar("erosionflow:native_copper_normal", tCon,
                Era.COBRE, false).aceptado());
        // en Bronce el mismo horno puede subir hasta 1,150 °C
        assertEquals(1150.0, HornoArcillaLogica.maxTemperatura(Era.BRONCE), 1e-9);
        double tBronce = tCon;
        for (int i = 0; i < 600; i++) {
            tBronce = HornoArcillaLogica.avanzarTemperatura(tBronce, conFuelle, Era.BRONCE, 1, 60, 1.0);
        }
        assertTrue(tBronce > 1100.0 && tBronce <= 1150.0 + 1e-6);
    }

    @Test
    public void hornoConservaMejorElCalorQueUnaFuenteAbierta() {
        double abierto = CrisolLogica.avanzarTemperatura(1085.0, 20.0, 2000.0, 200, 60, 1.0);
        double horno = HornoArcillaLogica.enfriar(1085.0, 200, 60, 2.2, 1.0);
        assertTrue("el horno cerrado debe enfriar más despacio: " + horno + " vs " + abierto,
                horno > abierto + 100.0);
        double hornoCorto = HornoArcillaLogica.enfriar(1085.0, 200, 60, 2.2, 2.0);
        assertTrue("el multiplicador acelera el enfriamiento", hornoCorto < horno);
    }

    @Test
    public void cobreNativoYMalachita_conCarbon_YRechazoDeOtrasMenas() {
        double t = 1085.0;
        for (Grado g : Grado.values()) {
            assertEquals(g.mB(), MineralesCobre.parsear("erosionflow:native_copper_" + g.id()).mB(), 1e-9);
            var rn = HornoArcillaLogica.evaluar("erosionflow:native_copper_" + g.id(), t, Era.COBRE, false);
            assertTrue(rn.aceptado());
            assertEquals(g.mB(), rn.mB(), 1e-9);
            assertEquals(FormaMaterial.METAL_NATIVO,
                    Materiales.asociacionDe("erosionflow:native_copper_" + g.id()).orElseThrow().forma());
            // malaquita sin carbono se rechaza; con carbono se reduce
            String mal = "erosionflow:malachite_" + g.id();
            assertFalse(HornoArcillaLogica.evaluar(mal, t, Era.COBRE, false).aceptado());
            var rm = HornoArcillaLogica.evaluar(mal, t, Era.COBRE, true);
            assertTrue(rm.aceptado());
            assertEquals(g.mB(), rm.mB(), 1e-9);
            assertTrue(rm.requiereCarbono());
            assertEquals(FormaMaterial.MENA, Materiales.asociacionDe(mal).orElseThrow().forma());
        }
        assertEquals(72.0, Grado.POBRE.mB(), 1e-9);
        assertEquals(144.0, Grado.NORMAL.mB(), 1e-9);
        assertEquals(216.0, Grado.RICO.mB(), 1e-9);
        // otras menas rechazadas
        assertFalse(HornoArcillaLogica.evaluar("minecraft:raw_iron", t, Era.COBRE, true).aceptado());
        assertFalse(HornoArcillaLogica.evaluar("minecraft:copper_ore", t, Era.COBRE, true).aceptado());
        assertFalse(HornoArcillaLogica.evaluar("erosionflow:copper_powder", t, Era.COBRE, true).aceptado());
        // capacidad y conservación de mB fraccionados
        assertTrue(HornoArcillaLogica.cabeEnCapacidad(0, 72, 2592));
        assertTrue(HornoArcillaLogica.cabeEnCapacidad(2520, 72, 2592));
        assertFalse(HornoArcillaLogica.cabeEnCapacidad(2521, 72, 2592));
        assertFalse(HornoArcillaLogica.cabeEnCapacidad(0, 216, 144));
    }

    @Test
    public void cobreNativoNoEsAtajoPorLava_yMalaquitaEsEscoria() {
        var cobre = Materiales.tablaActiva().porId("copper").orElseThrow();
        assertEquals(3.0, cobre.dureza(), 1e-9);
        assertEquals(401.0, cobre.conduccionTermica(), 1e-9);
        assertEquals(ReglasLava.Resultado.ESCORIA, ReglasLava.evaluarItem(
                "erosionflow:native_copper_normal", FormaMaterial.METAL_NATIVO, cobre, 2000));
        assertEquals(ReglasLava.Resultado.ESCORIA, ReglasLava.evaluarItem(
                "erosionflow:malachite_rico", FormaMaterial.MENA, cobre, 2000));
        assertFalse(ReglasLava.produceMetal(ReglasLava.evaluarItem(
                "erosionflow:native_copper_normal", FormaMaterial.METAL_NATIVO, cobre, 2000)));
        // el crisol sigue sin aceptar mena ni metal nativo
        assertFalse(CrisolLogica.aceptaMetal(FormaMaterial.MENA, cobre));
        assertFalse(CrisolLogica.aceptaMetal(FormaMaterial.METAL_NATIVO, cobre));
        assertTrue(CrisolLogica.aceptaMetal(FormaMaterial.LINGOTE, cobre));
    }

    // ---- Revestimiento ----
    @Test
    public void revestimientoSoloSeDesgastaPorCiclosDeCalorReales() {
        int usados = 0;
        boolean enCiclo = false;
        // subida lenta: muchos ticks, un solo ciclo
        for (int i = 0; i < 500; i++) {
            double temp = 20 + i * 2.2; // 20 -> 1118
            if (RevestimientoHorno.iniciaCiclo(enCiclo, temp)) {
                enCiclo = true;
                usados = RevestimientoHorno.trasCiclo(usados, 16);
            }
            if (RevestimientoHorno.cicloTerminado(temp)) enCiclo = false;
        }
        assertEquals("una subida = un solo ciclo aunque pasen 500 ticks", 1, usados);
        // más ticks a temperatura alta no gastan más
        for (int i = 0; i < 1000; i++) {
            if (RevestimientoHorno.iniciaCiclo(enCiclo, 1000)) usados++;
        }
        assertEquals(1, usados);
        // enfriar y volver a calentar = nuevo ciclo
        for (int i = 0; i < 50; i++) {
            double temp = 1000 - i * 18; // baja hasta 118
            if (RevestimientoHorno.cicloTerminado(temp)) enCiclo = false;
        }
        assertTrue(RevestimientoHorno.iniciaCiclo(enCiclo, 800));
        usados = RevestimientoHorno.trasCiclo(usados, 16);
        assertEquals(2, usados);
        // grietas por umbrales y reparación con arcilla
        assertEquals(0, RevestimientoHorno.grietas(0, 16));
        assertEquals(0, RevestimientoHorno.grietas(7, 16));
        assertEquals(1, RevestimientoHorno.grietas(8, 16));
        assertEquals(1, RevestimientoHorno.grietas(12, 16));
        assertEquals(2, RevestimientoHorno.grietas(13, 16));
        assertEquals(2, RevestimientoHorno.grietas(16, 16));
        assertEquals(12, RevestimientoHorno.reparar(16, 1, 16));
        assertEquals(0, RevestimientoHorno.reparar(3, 4, 16));
        assertEquals("reparar con cantidad negativa no cambia el desgaste", 15, RevestimientoHorno.reparar(15, -5, 16));
    }

    // ---- Emisiones ----
    @Test
    public void emisionesH18_sonModeradasYUnicas() {
        var tasa = EmisionesH18.tasaHorno(1085, true);
        assertFalse(tasa.vacia());
        assertTrue("emisión moderada del horno", tasa.totalDanino() <= 30);
        assertTrue(tasa.co2() > 0 && tasa.co() > 0);
        var pila = EmisionesH18.tasaCarbonizacion();
        assertFalse(pila.vacia());
        assertTrue("emisión única moderada", pila.totalDanino() <= 40);
        EmisionesH18.EmisionUnica latch = new EmisionesH18.EmisionUnica();
        assertTrue(latch.primeraVez());
        assertFalse(latch.primeraVez());
        assertFalse(latch.primeraVez());
        assertTrue(latch.usada());
        latch.reiniciar();
        assertTrue(latch.primeraVez());
        // estados térmicos coherentes con la tabla de H3
        assertEquals(EstadoTermico.AL_ROJO, com.angel.erosionflow.temperatura.ModeloTemperatura.estado(1085.0));
    }
}
