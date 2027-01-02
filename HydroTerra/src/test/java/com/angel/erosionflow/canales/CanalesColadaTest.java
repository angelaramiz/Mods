package com.angel.erosionflow.canales;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.CanalColadaBlock;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.CrisolLogica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FallingBlock;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/** H3-F11: gravedad solo para líquidos, canales de colada, solidificación y tapón. */
public class CanalesColadaTest extends BootstrapTest {

    /** Red pura en memoria para probar el mismo motor de flujo del juego. */
    private static final class RedMapa implements FlujoCanales.Red {
        final Map<BlockPos, FlujoCanales.Celda> celdas = new HashMap<>();

        void canal(int x, int y, int z, String material, int pepitas, double tempC) {
            FlujoCanales.Celda c = new FlujoCanales.Celda(FlujoCanales.CANAL, CanalColadaLogica.CAPACIDAD_PEPITAS);
            c.material = material;
            c.pepitas = pepitas;
            c.tempC = tempC;
            celdas.put(new BlockPos(x, y, z), c);
        }

        void canalVacio(int x, int y, int z) {
            celdas.put(new BlockPos(x, y, z),
                    new FlujoCanales.Celda(FlujoCanales.CANAL, CanalColadaLogica.CAPACIDAD_PEPITAS));
        }

        void destino(int x, int y, int z, String tipo, int capacidadPepitas) {
            FlujoCanales.Celda c = new FlujoCanales.Celda(tipo, capacidadPepitas);
            celdas.put(new BlockPos(x, y, z), c);
        }

        void solido(int x, int y, int z) {
            celdas.put(new BlockPos(x, y, z), new FlujoCanales.Celda(FlujoCanales.SOLIDO, 0));
        }

        @Override
        public FlujoCanales.Celda celda(BlockPos pos) {
            return celdas.get(pos);
        }

        @Override
        public void fijarCanal(BlockPos pos, FlujoCanales.Celda c) {
            celdas.put(pos, c.copia());
        }

        @Override
        public int depositar(BlockPos pos, String material, int pepitas, double tempC,
                             String estadoAcero, long ahora) {
            FlujoCanales.Celda c = celdas.get(pos);
            if (c == null) return 0;
            if (!c.material.isEmpty() && !c.material.equals(material)) return 0;
            int espacio = Math.max(0, c.capacidadPepitas - c.pepitas);
            int mov = Math.min(pepitas, espacio);
            if (mov <= 0) return 0;
            int antes = c.pepitas;
            c.material = material;
            c.pepitas += mov;
            c.tempC = c.pepitas > 0 ? (antes * c.tempC + mov * tempC) / c.pepitas : tempC;
            c.estadoAcero = estadoAcero == null ? "" : estadoAcero;
            return mov;
        }

        int totalPepitas() {
            int s = 0;
            for (FlujoCanales.Celda c : celdas.values()) s += c.pepitas;
            return s;
        }
    }

    @Test
    public void metalFluyeHaciaAbajoPorPendienteYNoSube() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 64, 0);
        BlockPos b = new BlockPos(1, 63, 0); // un bloque más abajo en la dirección del canal
        BlockPos c = new BlockPos(2, 62, 0);
        BlockPos arriba = new BlockPos(0, 65, 0);
        red.canal(0, 64, 0, "copper", 81, 1300);
        red.canalVacio(1, 63, 0);
        red.canalVacio(2, 62, 0);
        red.canalVacio(0, 65, 0);
        red.destino(2, 61, 0, FlujoCanales.MOLDE, 9); // molde de lingote debajo del último canal
        Direction facing = Direction.EAST;
        for (int i = 0; i < 40; i++) {
            for (BlockPos p : List.of(a, b, c, arriba)) {
                FlujoCanales.paso(red, p, facing, 15, i * 8L);
            }
        }
        assertEquals("el canal de arriba no recibe metal que suba", 0, red.celda(arriba).pepitas);
        assertEquals("el metal llega al molde (9 pepitas = 1 lingote)", 9, red.celda(new BlockPos(2, 61, 0)).pepitas);
        assertEquals("el resto espera en el último canal", 72, red.celda(c).pepitas);
        assertEquals("no se pierde metal en el recorrido", 81, red.totalPepitas());
        assertEquals("el primer canal quedó vacío", 0, red.celda(a).pepitas);
        assertEquals("el molde no se llenó más allá de su capacidad",
                9, red.celda(new BlockPos(2, 61, 0)).capacidadPepitas);
    }

    @Test
    public void metalLlegaAMoldeYCucharonConservandoMb() {
        // Canal -> molde
        RedMapa red = new RedMapa();
        red.canal(0, 64, 0, "steel", 45, 1500);
        red.destino(1, 64, 0, FlujoCanales.MOLDE, 9);
        for (int i = 0; i < 10; i++) FlujoCanales.paso(red, new BlockPos(0, 64, 0), Direction.EAST, 15, i * 8L);
        assertEquals("el molde queda lleno", 9, red.celda(new BlockPos(1, 64, 0)).pepitas);
        assertEquals("el canal conserva el resto", 36, red.celda(new BlockPos(0, 64, 0)).pepitas);
        assertEquals(45, red.totalPepitas());
        // Canal -> cucharón
        RedMapa red2 = new RedMapa();
        red2.canal(0, 64, 0, "copper", 81, 1300);
        red2.destino(0, 63, 0, FlujoCanales.CUCHARON, 81);
        for (int i = 0; i < 20; i++) FlujoCanales.paso(red2, new BlockPos(0, 64, 0), Direction.NORTH, 15, i * 8L);
        assertEquals("el cucharón recibe todo el metal", 81, red2.celda(new BlockPos(0, 63, 0)).pepitas);
        assertEquals("el canal queda vacío", 0, red2.celda(new BlockPos(0, 64, 0)).pepitas);
        assertEquals("masa conservada", 81, red2.totalPepitas());
        // El ítem cucharón conserva cantidad, material, temperatura y estado
        ItemStack ladle = new ItemStack(net.minecraft.world.item.Items.PAPER);
        CucharonColada.setContenidoPepitas(ladle, "steel", 81, 1500, EstadoAcero.EN_SU_PUNTO);
        assertTrue("el cucharón tiene NBT con metal", ladle.hasTag());
        assertEquals("steel", CucharonColada.material(ladle));
        assertEquals(81, CucharonColada.pepitas(ladle));
        assertEquals(1296.0, CucharonColada.masaMb(ladle), 1e-9);
        assertEquals(1500.0, CucharonColada.temperaturaC(ladle), 1e-9);
        assertEquals(EstadoAcero.EN_SU_PUNTO, CucharonColada.estadoAcero(ladle));
        // Migración de una pila vieja con Mb (1000 mB -> 63 pepitas, redondeo registrado)
        ItemStack viejo = new ItemStack(net.minecraft.world.item.Items.PAPER);
        CompoundTag tagViejo = viejo.getOrCreateTag();
        tagViejo.putString(CucharonColada.TAG_MATERIAL, "copper");
        tagViejo.putDouble(CucharonColada.TAG_MB, 1000.0);
        assertEquals(63, CucharonColada.pepitas(viejo));
        assertEquals(1008.0, CucharonColada.masaMb(viejo), 1e-9);
        // Nueva capacidad de 1,296 mB
        assertEquals(81, CucharonColada.PEPITAS_CAPACIDAD);
        assertEquals(1296.0, CucharonColada.CAPACIDAD_MB, 1e-9);
        CucharonColada.vaciar(ladle);
        assertFalse("vaciado elimina el material", ladle.hasTag());
    }

    @Test
    public void metalSeSolidificaTapaElCanalYElTaponSeRecuperaSinPerderlo() {
        CanalColadaDatos datos = new CanalColadaDatos();
        datos.fijarPepitas("copper", 36, 1300, "");
        assertEquals(36, datos.pepitas());
        assertEquals(576.0, datos.mb(), 1e-9);
        assertTrue(datos.tieneMetalLiquido());
        assertTrue(datos.tieneDatosActivos());
        double t = 1300;
        int pasos = 0;
        while (!CanalColadaLogica.solidifica("copper", t) && pasos < 1000) {
            t = CanalColadaLogica.enfriar(t, 20, 1.0);
            datos.fijarTemperatura(t);
            pasos++;
        }
        assertTrue("el cobre debe solidificar al enfriarse por debajo de 1,085 °C", pasos < 1000);
        assertEquals(Materiales.tablaActiva().porId("copper").orElseThrow().fusionC(),
                CanalColadaLogica.fusionC("copper"), 1e-9);
        datos.solidificar();
        assertTrue(datos.tapon());
        assertFalse("el metal sólido ya no fluye", datos.tieneMetalLiquido());
        assertTrue("el tapón conserva datos activos recuperables", datos.tieneDatosActivos());

        // Un canal taponado no deja pasar metal a un molde de al lado.
        RedMapa red = new RedMapa();
        FlujoCanales.Celda tapada = new FlujoCanales.Celda(FlujoCanales.CANAL, CanalColadaLogica.CAPACIDAD_PEPITAS);
        tapada.material = "copper";
        tapada.pepitas = 36;
        tapada.tempC = 1000;
        tapada.tapon = true;
        red.celdas.put(new BlockPos(0, 64, 0), tapada);
        red.destino(1, 64, 0, FlujoCanales.MOLDE, 9);
        FlujoCanales.Paso p = FlujoCanales.paso(red, new BlockPos(0, 64, 0), Direction.EAST, 15, 100L);
        assertFalse("el tapón detiene el flujo", p.movido());
        assertEquals("el molde no recibe nada del tapón", 0, red.celda(new BlockPos(1, 64, 0)).pepitas);

        // Retirar el tapón (equivalente puro): se recuperan piezas con la masa exacta.
        List<CrisolLogica.Pieza> piezas = CanalColadaLogica.piezas(datos.material(), datos.mb());
        assertEquals("se recuperan los 576 mB como piezas", 576.0, CanalColadaLogica.masaTotal(piezas), 1e-6);
        List<ItemStack> stacks = com.angel.erosionflow.multiblock.CanalColadaBlockEntity.crearPiezas("copper", 576, "");
        assertFalse("hay ítems recuperables", stacks.isEmpty());
        assertTrue(stacks.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.COPPER_INGOT)));
        assertEquals(4, stacks.stream().filter(s -> s.is(net.minecraft.world.item.Items.COPPER_INGOT))
                .mapToInt(ItemStack::getCount).sum());
        datos.limpiar();
        assertFalse(datos.tieneDatosActivos());
        assertFalse(datos.tapon());
        // Acero: el estado del acero se guarda en el ítem y viaja al metal recuperado
        ItemStack muestraAcero = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
        EstadoAcero.aplicar(muestraAcero, EstadoAcero.FRAGIL);
        assertEquals(EstadoAcero.FRAGIL, EstadoAcero.leer(muestraAcero));
        assertEquals("tooltip.erosionflow.acero_fragil", EstadoAcero.claveTraduccion(EstadoAcero.FRAGIL));
        assertFalse("el metal recuperado no es aéreo si existe el ítem", com.angel.erosionflow.multiblock
                .CanalColadaBlockEntity.crearPiezas("steel", 144, EstadoAcero.FRAGIL)
                .stream().anyMatch(ItemStack::isEmpty));
        assertEquals(1, com.angel.erosionflow.multiblock.CanalColadaBlockEntity
                .crearPiezas("copper", 144, EstadoAcero.FRAGIL).get(0).getCount());
        // Material fuera de las formas H1 (arrabio): gota con masa exacta, no se pierde
        List<CrisolLogica.Pieza> arrabio = CanalColadaLogica.piezas("pig_iron", 576);
        assertEquals(1, arrabio.size());
        assertTrue(arrabio.get(0).gota());
        assertEquals(576.0, CanalColadaLogica.masaTotal(arrabio), 1e-6);
    }

    @Test
    public void bloquesSolidosNoSeMuevenNiDejanPasarElMetal() {
        RedMapa red = new RedMapa();
        red.canal(0, 64, 0, "copper", 81, 1300);
        red.solido(1, 64, 0);   // bloque común al frente (mismo nivel)
        red.solido(0, 63, 0);   // bloque sólido debajo
        Direction facing = Direction.EAST;
        for (int i = 0; i < 30; i++) {
            FlujoCanales.paso(red, new BlockPos(0, 64, 0), facing, 15, i * 8L);
        }
        assertEquals("el metal no atraviesa un bloque común", 81, red.celda(new BlockPos(0, 64, 0)).pepitas);
        assertEquals("el bloque sólido de al lado no cambia", 0, red.celda(new BlockPos(1, 64, 0)).pepitas);
        assertEquals("el bloque sólido de abajo no cambia", 0, red.celda(new BlockPos(0, 63, 0)).pepitas);
        assertEquals(81, red.totalPepitas());
        assertFalse("el canal no es un bloque que cae", FallingBlock.class.isAssignableFrom(CanalColadaBlock.class));
        boolean hayFalling = false;
        for (var ctor : CanalColadaBlock.class.getConstructors()) {
            for (Class<?> p : ctor.getParameterTypes()) {
                if (FallingBlock.class.isAssignableFrom(p)) hayFalling = true;
            }
        }
        assertFalse(hayFalling);
        try {
            String src = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "CanalColadaBlock.java"), StandardCharsets.UTF_8);
            assertFalse("el canal no usa FallingBlock", src.contains("FallingBlock"));
            String redSrc = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "canales", "CanalColadaRed.java"), StandardCharsets.UTF_8);
            assertTrue("solo procesa canales registrados como activos", redSrc.contains("ACTIVOS"));
            assertTrue("procesa por intervalos", redSrc.contains("intervaloTicks"));
            assertTrue("no hay ticker vanilla de física general", redSrc.contains("LevelTickEvent"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void canalVacioNoGuardaDatosActivos() {
        CanalColadaDatos vacio = new CanalColadaDatos();
        assertFalse(vacio.tieneDatosActivos());
        assertFalse(vacio.tieneMetalLiquido());
        CompoundTag tag = new CompoundTag();
        vacio.escribirNBT(tag);
        assertEquals("un canal vacío no escribe claves en NBT", 0, tag.size());
        // Con metal: escribe y se recupera
        vacio.fijarPepitas("copper", 31, 1250, "");
        vacio.escribirNBT(tag);
        assertTrue(tag.contains(CanalColadaDatos.K_MATERIAL));
        assertEquals(31, tag.getInt(CanalColadaDatos.K_PEPITAS));
        assertEquals(496.0, tag.getDouble(CanalColadaDatos.K_PEPITAS) * 16.0, 1e-9);
        CanalColadaDatos leido = CanalColadaDatos.deNBT(tag);
        assertEquals("copper", leido.material());
        assertEquals(31, leido.pepitas());
        assertEquals(496.0, leido.mb(), 1e-9);
        assertEquals(1250.0, leido.tempC(), 1e-9);
        // Migración de una partida anterior en mB: 1,000 mB -> 63 pepitas (redondeo registrado)
        CompoundTag legado = new CompoundTag();
        legado.putString(CanalColadaDatos.K_MATERIAL, "iron");
        legado.putDouble(CanalColadaDatos.K_MB, 1000.0);
        legado.putDouble(CanalColadaDatos.K_TEMP, 1550.0);
        CanalColadaDatos migrado = CanalColadaDatos.deNBT(legado);
        assertEquals(63, migrado.pepitas());
        assertEquals(1008.0, migrado.mb(), 1e-9);
        // Al vaciarse se eliminan las claves
        leido.limpiar();
        leido.escribirNBT(tag);
        assertEquals("al vaciarse se borran todos los datos del canal", 0, tag.size());
        // El NBT corrupto o sin material no deja datos fantasma
        CompoundTag raro = new CompoundTag();
        raro.putString(CanalColadaDatos.K_MATERIAL, "");
        raro.putDouble(CanalColadaDatos.K_MB, 200);
        CanalColadaDatos d2 = CanalColadaDatos.deNBT(raro);
        assertFalse(d2.tieneDatosActivos());
        // El BE usa la guarda de datos activos y el registro está vacío sin mundo
        try {
            String be = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "multiblock", "CanalColadaBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(be.contains("datos.escribirNBT(tag)"));
            assertTrue(be.contains("tieneDatosActivos"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
        assertEquals("sin canales activos en este JVM", 0, CanalColadaRed.totalActivos());
    }

    @Test
    public void limiteDeTemperaturaNivelUnoYBloqueoDeMetalDemasiadoCaliente() {
        assertEquals(1500.0, CanalColadaLogica.limiteTemperatura(), 1e-6);
        assertTrue(CanalColadaLogica.aceptaTemperatura(1500.0));
        assertTrue(CanalColadaLogica.aceptaTemperatura(1450.0));
        assertFalse(CanalColadaLogica.aceptaTemperatura(1500.1));
        assertFalse(CanalColadaLogica.aceptaTemperatura(1600.0));
        var rechazo = CanalColadaLogica.recibirPepitas("", 0, 20, "copper", 31, 1600);
        assertFalse(rechazo.aceptada());
        assertTrue(rechazo.rechazadoPorTemperatura());
        assertEquals(0.0, rechazo.totalMb(), 1e-9);
        var ok = CanalColadaLogica.recibirPepitas("", 0, 20, "copper", 31, 1300);
        assertTrue(ok.aceptada());
        assertEquals(31, ok.pepitasAceptadas());
        assertEquals(496.0, ok.totalMb(), 1e-9);
        assertEquals(1300.0, ok.tempC(), 1e-9);
        var otro = CanalColadaLogica.recibirPepitas("copper", 31, 1300, "steel", 9, 1500);
        assertFalse(otro.aceptada());
        assertTrue(otro.rechazadoPorMaterial());
        assertEquals("no se duplica metal al llenar", 81,
                CanalColadaLogica.recibirPepitas("", 0, 20, "copper", 90, 1300).pepitasAceptadas());
        assertEquals("capacidad 1,296 mB = 81 pepitas", 1296.0, CanalColadaLogica.capacidad(), 1e-9);
        assertEquals("caudal 240 mB = 15 pepitas", 240.0, CanalColadaLogica.caudal(), 1e-9);
        assertEquals(15, CanalColadaLogica.caudalPepitas());
        assertEquals(81, CanalColadaLogica.capacidadPepitas());
        assertEquals("el arrabio solidifica a 1,150 °C",
                CanalColadaLogica.FUSION_ARABIO_C, CanalColadaLogica.fusionC("pig_iron"), 1e-9);
    }

    @Test
    public void recursosDeH3F11Completos() throws Exception {
        assertNotNull(EFBlocks.class.getField("CASTING_CHANNEL"));
        assertNotNull(EFItems.class.getField("CASTING_LADLE"));
        assertNotNull(EFBlockEntities.class.getField("CASTING_CHANNEL"));
        Path A = Paths.get("src", "main", "resources", "assets", "erosionflow");
        Path D = Paths.get("src", "main", "resources", "data", "erosionflow");
        for (String rel : new String[]{"blockstates/casting_channel.json",
                "models/block/casting_channel.json", "models/block/casting_channel_plug.json",
                "models/item/casting_channel.json", "models/item/casting_ladle.json",
                "textures/block/casting_channel.png", "textures/block/casting_channel_plug.png",
                "textures/item/casting_ladle.png"}) {
            assertTrue("falta recurso " + rel, Files.exists(A.resolve(rel)));
        }
        for (String png : new String[]{"block/casting_channel.png", "block/casting_channel_plug.png",
                "item/casting_ladle.png"}) {
            var img = ImageIO.read(A.resolve("textures/" + png).toFile());
            assertNotNull(img);
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
        }
        assertTrue(Files.exists(D.resolve("loot_tables/blocks/casting_channel.json")));
        String bs = Files.readString(A.resolve("blockstates/casting_channel.json"), StandardCharsets.UTF_8);
        assertTrue(bs.contains("facing") && bs.contains("tapon"));
        assertTrue(bs.contains("casting_channel_plug"));
        String pick = Files.readString(Paths.get("src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json"),
                StandardCharsets.UTF_8);
        assertTrue(pick.contains("erosionflow:casting_channel"));
        for (String lang : new String[]{"en_us", "es_es", "es_mx"}) {
            var obj = JsonParser.parseString(Files.readString(
                    A.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String k : new String[]{"block.erosionflow.casting_channel",
                    "item.erosionflow.casting_ladle", "tooltip.erosionflow.cucharon",
                    "tooltip.erosionflow.cucharon_vacio", "mensaje.erosionflow.canal_tapon_retirado",
                    "mensaje.erosionflow.canal_temperatura_limite",
                    "comando.erosionflow.canales_estado", "jade.erosionflow.canal_metal"}) {
                assertTrue("falta " + k + " en " + lang, obj.has(k));
                assertFalse(obj.get(k).getAsString().isBlank());
            }
        }
        String docs = Files.readString(Paths.get("docs/CANALES_COLADA.md"), StandardCharsets.UTF_8);
        for (String k : new String[]{"H3-F11", "1,500", "fire_clay_bricks", "mB", "gravedad",
                "solidifica", "tapón", "no se mueve"}) {
            assertTrue("docs H3-F11 debe mencionar " + k, docs.toLowerCase().contains(k.toLowerCase()));
        }
        String cadena = Files.readString(Paths.get("docs/chains/canales_colada.md"), StandardCharsets.UTF_8);
        assertTrue(cadena.contains("casting_channel"));
    }
}
