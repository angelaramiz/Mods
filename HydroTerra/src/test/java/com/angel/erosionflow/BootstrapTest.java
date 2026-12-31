package com.angel.erosionflow;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.BeforeClass;

/**
 * Base para tests que tocan clases de Minecraft cuya inicialización estática
 * exige bootstrap de registros ({@code Registries}, {@code TagKey},
 * {@code BuiltInRegistries}, ...).
 *
 * <p>Sin esto, cualquier acceso a {@code Registries.*} falla con
 * {@code IllegalArgumentException: Not bootstrapped}. El bootstrap es
 * idempotente por JVM.</p>
 */
public abstract class BootstrapTest {

    @BeforeClass
    public static void ensureBootstrapped() {
        // Sin version de juego detectada, EntityType.<clinit> revienta en
        // Util.doFetchChoiceType (DataFixers). Desactivar el esquema evita
        // esa ruta; no afecta a lo que verificamos (keys de registro/tags).
        SharedConstants.CHECK_DATA_FIXER_SCHEMA = false;
        // bootStrap() es idempotente (guardia interna isBootstrapped),
        // seguro llamarlo desde cada clase de test en la misma JVM.
        Bootstrap.bootStrap();
    }
}
