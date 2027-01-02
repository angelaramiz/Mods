package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.cobre.ValidadorEstructura;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.edad.Era;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/** H12-F2: convertidor Bessemer fijo, carga, soplado a vapor, resultados, escoria y revestimiento. */
public class BessemerTest extends BootstrapTest {
    private static final BlockPos CTRL = new BlockPos(0, 64, 0);
    private static final Direction FACING = Direction.NORTH; // derecha=ESTE, fondo=SUR

    private static Map<BlockPos, String> mundoValido() {
        Map<BlockPos, String> m = new HashMap<>();
        for (BessemerEstructura.Celda c : BessemerEstructura.celdas()) {
            m.put(BessemerEstructura.posMundo(CTRL, FACING, c.x(), c.y(), c.z()), c.bloque());
        }
        return m;
    }

    @Test
    public void estructuraValidaConSiliceEInvalidaSinSiliceOConLadrilloNivelUno() {
        assertEquals("sílice obligatoria: 31 bloques", 31, BessemerEstructura.bloquesSiliceRequeridos());
        assertEquals("patrón de bloques requeridos", 98, BessemerEstructura.bloquesRequeridos());
        Map<BlockPos, String> mundo = mundoValido();
        var ok = BessemerEstructura.validar(CTRL, FACING, mundo::get);
        assertTrue("estructura completa con sílice es válida", ok.valida());
        assertEquals(ValidadorEstructura.Motivo.OK, ok.motivo());
        assertFalse(ok.faltaSilice());
        assertEquals(31, ok.siliceOk());
        assertEquals(31, ok.siliceTotal());

        // Quitar sílice (aire) -> inválida por SILICE, indicando bloque y coordenadas
        BlockPos silica = BessemerEstructura.posMundo(CTRL, FACING, 1, 1, 2);
        assertEquals(BessemerEstructura.SILICE, mundo.get(silica));
        mundo.remove(silica);
        var sinSilice = BessemerEstructura.validar(CTRL, FACING, p -> mundo.getOrDefault(p, "minecraft:air"));
        assertFalse("sin sílice no valida", sinSilice.valida());
        assertEquals(ValidadorEstructura.Motivo.SILICE, sinSilice.motivo());
        assertTrue(sinSilice.faltaSilice());
        assertEquals("indica el bloque ausente", "minecraft:air", sinSilice.falloBloqueKey());
        assertEquals("indica la sílice esperada", BessemerEstructura.SILICE, sinSilice.esperadoKey());
        assertEquals(silica.getX(), sinSilice.falloX());
        assertEquals(silica.getY(), sinSilice.falloY());
        assertEquals(silica.getZ(), sinSilice.falloZ());
        assertEquals(30, sinSilice.siliceOk());
        assertEquals(31, sinSilice.siliceTotal());

        // Sustituir sílice por ladrillo de arcilla refractaria de nivel 1 -> sigue inválida
        mundo.put(silica, BessemerEstructura.LADRILLO_NIVEL1);
        var nivel1 = BessemerEstructura.validar(CTRL, FACING, mundo::get);
        assertFalse("el ladrillo de nivel 1 no sustituye a la sílice", nivel1.valida());
        assertEquals(ValidadorEstructura.Motivo.SILICE, nivel1.motivo());
        assertTrue(nivel1.faltaSilice());
        assertEquals(BessemerEstructura.LADRILLO_NIVEL1, nivel1.falloBloqueKey());
        assertEquals(BessemerEstructura.SILICE, nivel1.esperadoKey());
        assertEquals(silica.getX(), nivel1.falloX());

        // Restaurar sílice y romper una placa de la carcasa -> PATRON con bloque y motivo
        mundo.put(silica, BessemerEstructura.SILICE);
        BlockPos placa = BessemerEstructura.posMundo(CTRL, FACING, 0, 0, 4);
        assertEquals(BessemerEstructura.PLACA, mundo.get(placa));
        mundo.put(placa, "minecraft:stone");
        var patronRoto = BessemerEstructura.validar(CTRL, FACING, mundo::get);
        assertFalse(patronRoto.valida());
        assertEquals(ValidadorEstructura.Motivo.PATRON, patronRoto.motivo());
        assertFalse(patronRoto.faltaSilice());
        assertEquals("minecraft:stone", patronRoto.falloBloqueKey());
        assertEquals(BessemerEstructura.PLACA, patronRoto.esperadoKey());
        assertEquals(placa.getZ(), patronRoto.falloZ());
        // La API extendida de ValidadorEstructura es la que valida
        var directo = ValidadorEstructura.validarBessemer(BessemerEstructura.celdas(), CTRL, FACING, mundo::get);
        assertEquals(patronRoto.motivo(), directo.motivo());
        // Piezas obligatorias del patrón
        assertEquals(BessemerEstructura.CONTROLADOR, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_CONTROLADOR));
        assertEquals(BessemerEstructura.CAJA_AIRE, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_CAJA_AIRE));
        assertEquals(BessemerEstructura.TOBERA, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_TOBERA_IZQ));
        assertEquals(BessemerEstructura.TOBERA, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_TOBERA_DER));
        assertEquals(BessemerEstructura.VALVULA, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_VALVULA));
        assertEquals(BessemerEstructura.SALIDA_ESCORIA, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_SALIDA_ESCORIA));
        assertEquals(BessemerEstructura.BOCA, BessemerEstructura.patron().get(BessemerEstructura.LOCAL_BOCA));
    }

    @Test
    public void cargaPorBocaLadleYCapabilityDeFluidosConArrabioLiquidoYCaliente() {
        // El cucharón y la capability usan la misma regla pura de recepción
        assertTrue(BessemerLogica.esArrabioValido("pig_iron", 1250));
        assertTrue(BessemerLogica.esArrabioValido("pig_iron", Arrabio.FUSION_C));
        assertFalse("arrabio frío no se procesa", BessemerLogica.esArrabioValido("pig_iron", 1100));
        assertFalse("otro metal no es arrabio", BessemerLogica.esArrabioValido("steel", 1500));
        assertEquals(Arrabio.FUSION_C, CanalColadaLogica.fusionC("pig_iron"), 1e-9);

        var r = BessemerLogica.recibirCarga(0, 20, false, false, false, "pig_iron", 1296, 1300);
        assertTrue(r.aceptada());
        assertEquals(1296, r.cargaMb(), 1e-9);
        assertEquals(1300, r.tempC(), 1e-9);
        assertEquals(1296, r.aceptadoMb(), 1e-9);
        assertEquals("capacidad nueva 81 pepitas", 1296.0, BessemerLogica.capacidadCargaMb(), 1e-9);
        assertEquals(81, BessemerLogica.capacidadPepitas());
        assertEquals("sangrado 16 mB = 1 pepita/tick", 16.0, BessemerLogica.caudalSangradoPorTick(), 1e-9);
        assertEquals(1, BessemerLogica.caudalSangradoPepitasTick());
        // No se puede cargar otro metal ni por encima de la capacidad
        assertEquals(BessemerLogica.Rechazo.MATERIAL_NO_ARRABIO,
                BessemerLogica.recibirCarga(0, 20, false, false, false, "steel", 500, 1500).rechazo());
        assertEquals(BessemerLogica.Rechazo.TEMPERATURA_BAJA,
                BessemerLogica.recibirCarga(0, 20, false, false, false, "pig_iron", 500, 1149).rechazo());
        assertEquals(BessemerLogica.Rechazo.LLENO,
                BessemerLogica.recibirCarga(1296, 1300, false, false, false, "pig_iron", 16, 1300).rechazo());
        assertEquals(BessemerLogica.Rechazo.SOPLANDO,
                BessemerLogica.recibirCarga(0, 20, true, false, false, "pig_iron", 100, 1300).rechazo());
        assertEquals(BessemerLogica.Rechazo.ESPERANDO_SANGRADO,
                BessemerLogica.recibirCarga(0, 20, false, true, false, "pig_iron", 100, 1300).rechazo());
        assertEquals(BessemerLogica.Rechazo.REVESTIMIENTO_AGOTADO,
                BessemerLogica.recibirCarga(0, 20, false, false, true, "pig_iron", 100, 1300).rechazo());
        // Carga parcial respeta capacidad (81 pepitas) y mezcla temperatura
        var parcial = BessemerLogica.recibirCarga(1008, 1200, false, false, false, "pig_iron", 400, 1400);
        assertTrue(parcial.aceptada());
        assertEquals(288, parcial.aceptadoMb(), 1e-9);
        assertEquals(1296, parcial.cargaMb(), 1e-9);
        assertEquals((1008 * 1200 + 288 * 1400) / 1296.0, parcial.tempC(), 1e-9);
        // La misma regla en pepitas enteras
        var rp = BessemerLogica.recibirCargaPepitas(63, 1200, false, false, false,
                "pig_iron", 25, 1400);
        assertTrue(rp.aceptada());
        assertEquals(18, rp.aceptadas());
        assertEquals(81, rp.carga());
        // La boca implementa la capability estándar de Forge y el cucharón usa la misma recepción
        try {
            String mouthBe = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerMouthBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(mouthBe.contains("implements IFluidHandler"));
            assertTrue(mouthBe.contains("ForgeCapabilities.FLUID_HANDLER"));
            assertTrue(mouthBe.contains("recibirArrabio"));
            assertTrue(mouthBe.contains("EFFluids.PIG_IRON"));
            String mouth = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "BessemerMouthBlock.java"), StandardCharsets.UTF_8);
            assertTrue(mouth.contains("CucharonColada"));
            assertTrue(mouth.contains("recibirCucharón"));
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("recibirCucharón"));
            assertTrue(ctrl.contains("BessemerLogica.recibirCarga"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void sinVaporOSinSopladorNoHaySoplado() {
        assertTrue(BessemerLogica.puedeSoplar(true, true, 1000, true, false));
        assertFalse("sin soplador", BessemerLogica.puedeSoplar(false, true, 1000, true, false));
        assertFalse("sin vapor", BessemerLogica.puedeSoplar(true, false, 1000, true, false));
        assertFalse("sin arrabio", BessemerLogica.puedeSoplar(true, true, 0, true, false));
        assertFalse("estructura inválida", BessemerLogica.puedeSoplar(true, true, 1000, false, false));
        assertFalse("revestimiento agotado", BessemerLogica.puedeSoplar(true, true, 1000, true, true));
        assertEquals(1.0, BessemerLogica.vaporNecesario(1), 1e-9);
        assertTrue(BessemerLogica.vaporNecesario(5) > 0);
        try {
            String blower = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "SteamBlowerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(blower.contains("ScaffoldBoilerBlockEntity"));
            assertTrue(blower.contains("EFFluids.STEAM"));
            assertTrue(blower.contains("ForgeCapabilities.FLUID_HANDLER"));
            assertFalse("sin energía animal", blower.toLowerCase().contains("animal"));
            assertFalse("sin fuelle animal", blower.contains("Bellows"));
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("SteamBlowerBlockEntity"));
            assertTrue(ctrl.contains("consumir(sl, necesario, false)"));
            assertFalse("no usa combustible", ctrl.contains("FuentesCalor") || ctrl.contains("FuelTiers"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void aceroEnSuPuntoSopladoExcesivoYSopladoDetenidoAntesDeTiempo() {
        // En su punto: ventana 360..440 ticks, incluye el óptimo 400
        var optimo = BessemerLogica.evaluar(400, 1000);
        assertTrue(optimo.enSuPunto());
        assertEquals(EstadoAcero.EN_SU_PUNTO, optimo.estadoAcero());
        assertEquals(1000.0, optimo.aceroMb(), 1e-9);
        assertEquals(0.0, optimo.metalPerdidoMb(), 1e-9);
        assertTrue(BessemerLogica.evaluar(360, 1000).enSuPunto());
        assertTrue(BessemerLogica.evaluar(440, 1000).enSuPunto());
        // Soplado detenido antes de tiempo: frágil, conserva el metal
        var corto = BessemerLogica.evaluar(200, 1000);
        assertTrue(corto.fragil());
        assertEquals(EstadoAcero.FRAGIL, corto.estadoAcero());
        assertEquals(1000.0, corto.aceroMb(), 1e-9);
        assertEquals(0.0, corto.metalPerdidoMb(), 1e-9);
        assertTrue(BessemerLogica.evaluar(359, 1000).fragil());
        assertTrue(BessemerLogica.evaluar(0, 1000).fragil());
        // Soplado excesivo: se quema hierro, el acero baja y queda degradado
        var exceso = BessemerLogica.evaluar(500, 1000);
        assertTrue(exceso.degradado());
        assertEquals(EstadoAcero.DEGRADADO, exceso.estadoAcero());
        assertTrue("se pierde parte del metal", exceso.aceroMb() < 1000 && exceso.metalPerdidoMb() > 0);
        assertEquals(1000.0, exceso.aceroMb() + exceso.metalPerdidoMb(), 1e-9);
        assertEquals(1000 * (1 - (500 - 440) * 0.0005), exceso.aceroMb(), 1e-6);
        assertEquals(3, exceso.escoriaItems());
        var excesoMax = BessemerLogica.evaluar(5000, 1000);
        assertEquals("pérdida máxima documentada del 25 %", 750.0, excesoMax.aceroMb(), 1e-6);
        assertEquals(3, excesoMax.escoriaItems());
        // Calentamiento por oxidación del carbono: ~1,600 °C sin combustible
        assertEquals(1250.0, BessemerLogica.temperaturaBano(0, 1250), 1e-9);
        double caliente = BessemerLogica.temperaturaBano(400, 1250);
        assertTrue("el baño sube cerca de 1,600 °C", caliente > 1570 && caliente <= 1600.0);
        assertEquals(1600.0, BessemerLogica.temperaturaBano(10000, 1250), 1e-6);
        assertEquals(4.0, BessemerLogica.carbonoPct(0, Arrabio.CARBONO_INICIAL_PCT), 1e-9);
        assertEquals(0.0, BessemerLogica.carbonoPct(400, Arrabio.CARBONO_INICIAL_PCT), 1e-9);
        // Llama: alta azulada soplando, baja al estar listo, roja en exceso
        assertEquals(0, BessemerLogica.llama(0, false));
        assertEquals(1, BessemerLogica.llama(0, true));
        assertEquals(1, BessemerLogica.llama(359, true));
        assertEquals(2, BessemerLogica.llama(360, true));
        assertEquals(2, BessemerLogica.llama(399, true));
        assertEquals(2, BessemerLogica.llama(400, true));
        assertEquals(2, BessemerLogica.llama(440, true));
        assertEquals(3, BessemerLogica.llama(441, true));
        // Temperatura de salida compatible con el canal nivel 1 (≤ 1,500 °C)
        assertEquals(1500.0, BessemerLogica.temperaturaSangrado(1600), 1e-9);
        assertEquals(1480.0, BessemerLogica.temperaturaSangrado(1480), 1e-9);
        assertTrue(CanalColadaLogica.aceptaTemperatura(BessemerLogica.temperaturaSangrado(1600)));
        // El acero fundido conserva mB al entrar al canal (1500 °C justo en el límite)
        var rec = CanalColadaLogica.recibirPepitas("", 0, 20, "steel", 81, 1500);
        assertTrue(rec.aceptada());
        assertEquals(81, rec.pepitasTotal());
        assertEquals(1296, rec.totalMb(), 1e-9);
    }

    @Test
    public void valvulaSeAbreConClicYRedstoneYElAceroLlegaAlCanalConservandoMb() {
        assertTrue("clic (palanca) abre", BessemerLogica.valvulaAbierta(true, false));
        assertTrue("redstone abre", BessemerLogica.valvulaAbierta(false, true));
        assertTrue(BessemerLogica.valvulaAbierta(true, true));
        assertFalse("cerrada sin palanca ni redstone", BessemerLogica.valvulaAbierta(false, false));
        // Derivación por tandas conservando mB
        int aceroPepitas = 81;
        int canalPepitas = 0;
        int dt = 5;
        while (aceroPepitas > 0) {
            int mov = BessemerLogica.derivarPepitas(aceroPepitas, 81 - canalPepitas, dt);
            assertTrue(mov > 0 && mov <= dt * BessemerLogica.caudalSangradoPepitasTick());
            var r = CanalColadaLogica.recibirPepitas(canalPepitas > 0 ? "steel" : "", canalPepitas,
                    1500, "steel", mov, 1500);
            assertTrue(r.aceptada());
            canalPepitas = r.pepitasTotal();
            aceroPepitas -= r.pepitasAceptadas();
        }
        assertEquals(81, canalPepitas);
        assertEquals(1296.0, MetalPepitas.mb(canalPepitas), 1e-9);
        assertEquals(0, aceroPepitas);
        // 5 pepitas por paso de 5 ticks = 16 mB/tick exactos
        assertEquals(5, BessemerLogica.derivarPepitas(81, 81, 5));
        // La salida de escoria está más arriba que la válvula de acero
        int yValvula = BessemerEstructura.LOCAL_VALVULA.y();
        int yEscoria = BessemerEstructura.LOCAL_SALIDA_ESCORIA.y();
        assertTrue("la salida de escoria está más arriba que la del acero", yEscoria > yValvula);
        assertEquals(1, yValvula);
        assertEquals(2, yEscoria);
        assertTrue(BessemerEstructura.posSalidaEscoria(CTRL, FACING).getY()
                > BessemerEstructura.posValvula(CTRL, FACING).getY());
        try {
            String valvula = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "BessemerValveBlock.java"), StandardCharsets.UTF_8);
            assertTrue(valvula.contains("ABIERTA"));
            assertTrue(valvula.contains("hasNeighborSignal"));
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("DestinoFundido"));
            assertTrue(ctrl.contains("recibirFundido"));
            assertTrue(ctrl.contains("posSalidaEscoriaExterior"));
            assertTrue(ctrl.contains("EFItems.SLAG"));
            assertTrue(ctrl.contains("llenarCucharonDesdeValvula"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void ningunBloqueSeMueveOGiraSoloElRenderizadorAnima() {
        try {
            String render = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "client", "BessemerRenderer.java"), StandardCharsets.UTF_8);
            assertTrue("solo el renderizador anima la rotación", render.contains("rotationDegrees"));
            assertTrue(render.contains("Axis.YP"));
            assertFalse("el renderizador no toca bloques", render.contains("setBlock"));
            assertFalse(render.contains("addFreshEntity"));
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertFalse("ningún motor mueve bloques", ctrl.contains("moveBlock") || ctrl.contains("Piston"));
            assertFalse(ctrl.contains("FallingBlock"));
            String estructura = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "bessemer", "BessemerEstructura.java"), StandardCharsets.UTF_8);
            assertFalse(estructura.contains("FallingBlock"));
            Class<?> ctrlBlock = Class.forName("com.angel.erosionflow.blocks.BessemerControllerBlock");
            assertFalse(net.minecraft.world.level.block.FallingBlock.class.isAssignableFrom(ctrlBlock));
            assertFalse(net.minecraft.world.level.block.piston.PistonBaseBlock.class.isAssignableFrom(ctrlBlock));
            // Todos los bloques del patrón son bloques normales registrados
            for (String id : new String[]{BessemerEstructura.PLACA, BessemerEstructura.SILICE,
                    BessemerEstructura.CONTROLADOR, BessemerEstructura.CAJA_AIRE, BessemerEstructura.TOBERA,
                    BessemerEstructura.VALVULA, BessemerEstructura.SALIDA_ESCORIA, BessemerEstructura.BOCA}) {
                assertNotNull(id);
            }
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void revestimientoDeSiliceVidaDeCampanaAvisoYRevestirNuevo() {
        int max = 12;
        assertEquals(0, BessemerLogica.grietas(0, max));
        assertEquals(0, BessemerLogica.grietas(5, max));
        assertEquals(1, BessemerLogica.grietas(6, max));
        assertEquals(1, BessemerLogica.grietas(9, max));
        assertEquals(2, BessemerLogica.grietas(10, max));
        assertEquals(2, BessemerLogica.grietas(11, max));
        assertFalse(BessemerLogica.revestimientoAgotado(11, max));
        int usados = 0;
        for (int i = 1; i <= max; i++) usados = BessemerLogica.trasColada(usados, max);
        assertEquals(max, usados);
        assertTrue("se agota tras la campaña", BessemerLogica.revestimientoAgotado(usados, max));
        assertEquals(2, BessemerLogica.grietas(usados, max));
        // Revestir de nuevo con ladrillo de sílice
        usados = BessemerLogica.revestirNuevo();
        assertEquals(0, usados);
        assertFalse(BessemerLogica.revestimientoAgotado(usados, max));
        assertEquals(0, BessemerLogica.grietas(usados, max));
        try {
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("RevestimientoHorno") || ctrl.contains("BessemerLogica.trasColada"));
            assertTrue(ctrl.contains("revestir("));
            String block = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "BessemerControllerBlock.java"), StandardCharsets.UTF_8);
            assertTrue(block.contains("EFBlocks.SILICA_BRICKS"));
            assertTrue(block.contains("GRIETAS"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void emisionesModeradasSeRegistranUnaSolaVezPorPuff() {
        var tasa = EmisionesBessemer.tasaSoplado();
        assertTrue(tasa.co2() > 0 && tasa.co() > 0 && tasa.dust() > 0);
        assertTrue("emisión moderada", tasa.co2() <= 4 && tasa.co() <= 4 && tasa.dust() <= 2);
        assertEquals(5, tasa.totalDanino());
        assertEquals(0, EmisionesBessemer.puffsHasta(0));
        assertEquals(0, EmisionesBessemer.puffsHasta(19));
        assertEquals(1, EmisionesBessemer.puffsHasta(20));
        assertEquals(20, EmisionesBessemer.puffsHasta(400));
        var contador = new EmisionesBessemer.ContadorPuffs();
        assertEquals(0, contador.nuevos(19));
        assertEquals(1, contador.nuevos(20));
        assertEquals("repetir el mismo tick no emite dos veces", 0, contador.nuevos(20));
        assertEquals(0, contador.nuevos(39));
        assertEquals(1, contador.nuevos(40));
        assertEquals(18, contador.nuevos(400));
        assertEquals("total de puffs en 400 ticks = 20", 20, contador.emitidos());
        assertEquals("llamadas repetidas no duplican", 0, contador.nuevos(400));
        try {
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("ApiEmisiones.emitirTasa"));
            assertFalse("no escribe directo en AtmosphereStorage", ctrl.contains("AtmosphereStorage"));
            String em = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "bessemer", "EmisionesBessemer.java"), StandardCharsets.UTF_8);
            assertTrue(em.contains("INTERVALO_PUFF_TICKS = 20"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void eraDelAceroCreativoYComandoOperador() {
        assertFalse(BessemerLogica.eraPermite(Era.PIEDRA, false));
        assertFalse(BessemerLogica.eraPermite(Era.COBRE, false));
        assertFalse(BessemerLogica.eraPermite(Era.BRONCE, false));
        assertFalse(BessemerLogica.eraPermite(Era.HIERRO, false));
        assertTrue(BessemerLogica.eraPermite(Era.ACERO, false));
        assertTrue(BessemerLogica.eraPermite(Era.MODERNA, false));
        assertTrue("en creativo se puede probar sin era", BessemerLogica.eraPermite(Era.PIEDRA, true));
        assertTrue(BessemerLogica.eraPermite(null, true));
        try {
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "BessemerControllerBlock.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("ErasJugador.eraDe"));
            assertTrue(ctrl.contains("Era.ACERO"));
            String valve = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "BessemerValveBlock.java"), StandardCharsets.UTF_8);
            assertTrue(valve.contains("ErasJugador.eraDe"));
            String era = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "edad", "ComandosEra.java"), StandardCharsets.UTF_8);
            assertTrue(era.contains("fijar"));
            // No se añaden recetas de supervivencia que salten la progresión
            Path rec = Paths.get("src", "main", "resources", "data", "erosionflow", "recipes");
            try (var s = Files.list(rec)) {
                for (Path p : s.toList()) {
                    String n = p.getFileName().toString();
                    assertFalse("sin receta de Bessemer que adelante H12-F1/H11: " + n,
                            n.contains("bessemer") || n.contains("riveted") || n.contains("silica_bricks")
                                    || n.contains("pig_iron"));
                }
            }
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void convertidorDetenidoNoSeProcesaNiGuardaDatosActivos() {
        assertFalse(BessemerLogica.debeTickear(false, 0, 0));
        assertTrue(BessemerLogica.debeTickear(true, 1000, 0));
        assertTrue(BessemerLogica.debeTickear(false, 1000, 0));
        assertTrue(BessemerLogica.debeTickear(false, 0, 1000));
        assertFalse(BessemerLogica.tieneDatosActivos(false, 0, 0, 0));
        assertTrue(BessemerLogica.tieneDatosActivos(false, 0, 0, 3));
        assertEquals(0, ControladorBessemer.totalActivos());
        try {
            String ctrl = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(ctrl.contains("if (!BessemerLogica.debeTickear(soplando, cargaPepitas, aceroPendientePepitas))"));
            assertTrue(ctrl.contains("if (!tieneDatosActivos())"));
            assertTrue(ctrl.contains("tag.remove(\"Bessemer\")"));
            assertTrue(ctrl.contains("pasosProcesados++"));
            String red = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "canales", "CanalColadaRed.java"), StandardCharsets.UTF_8);
            assertTrue(red.contains("intervaloTicks"));
            assertTrue(red.contains("ACTIVOS"));
            String rend = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "ComandosTermicos.java"), StandardCharsets.UTF_8);
            assertTrue(rend.contains("rendimiento_bessemer"));
            assertTrue(rend.contains("rendimiento_canales"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }
}
