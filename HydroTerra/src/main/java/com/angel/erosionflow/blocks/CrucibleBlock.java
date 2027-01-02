package com.angel.erosionflow.blocks;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.multiblock.CrucibleBlockEntity;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Crisol (H3-F7): crisol de terracota (bajo punto de fusión) y refractario. */
public class CrucibleBlock extends BaseEntityBlock {
    private final boolean refractario;

    public CrucibleBlock(Properties props, boolean refractario) {
        super(props);
        this.refractario = refractario;
    }

    public boolean esRefractario() {
        return refractario;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrucibleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof CrucibleBlockEntity c && lvl instanceof ServerLevel sl) {
                c.tick(sl, pos, st, sl.getGameTime());
            }
        };
    }

    private static void decir(Player player, String msg) {
        player.displayClientMessage(Component.literal(msg), false);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity be)) return InteractionResult.PASS;
        ServerLevel sl = (ServerLevel) level;
        long ahora = sl.getGameTime();
        ItemStack stack = player.getItemInHand(hand);
        String id = Termica.idItem(stack);

        if (stack.getItem() instanceof com.angel.erosionflow.items.CucharonColada) {
            var uso = com.angel.erosionflow.items.CucharonColada.lleno(stack)
                    ? be.recibirDelCucharon(stack, ahora)
                    : be.llenarCucharon(stack, ahora);
            decir(player, uso.mensaje());
            return InteractionResult.CONSUME;
        }
        if (!stack.isEmpty()) {
            if (stack.getItem() instanceof ItemGotaFundida) {
                String mat = ItemGotaFundida.material(stack);
                double mB = ItemGotaFundida.masaMb(stack);
                var uso = be.agregarGota(mat, mB, ahora);
                decir(player, uso.mensaje());
                if (uso.ok()) stack.shrink(1);
                return InteractionResult.CONSUME;
            }
            if (FuentesCalor.tipoDeCombustible(id) != null) {
                var uso = be.cargarCombustible(id, stack);
                decir(player, uso.mensaje());
                return InteractionResult.CONSUME;
            }
            AsociacionMaterial asoc = Materiales.asociacionDe(id).orElse(null);
            if (asoc != null) {
                if (asoc.forma().esMena() || asoc.forma() == FormaMaterial.POLVO) {
                    decir(player, "La mena o el polvo no produce metal en el crisol"
                            + (asoc.forma().esMena() ? " (se convierte en escoria en la lava)" : ""));
                    return InteractionResult.CONSUME;
                }
                if (asoc.forma().fundible()) {
                    var mat = Materiales.tablaActiva().porId(asoc.materialId()).orElse(null);
                    if (mat == null || !mat.esMetalElaborado()) {
                        decir(player, "Ese objeto no es metal elaborado");
                        return InteractionResult.CONSUME;
                    }
                    double masa = ModeloTemperatura.masaMb(asoc.forma());
                    var uso = be.agregarMetal(asoc.materialId(), masa, stack.getCount(), ahora);
                    decir(player, uso.mensaje());
                    if (uso.ok() && uso.consumidos() > 0) stack.shrink(uso.consumidos());
                    return InteractionResult.CONSUME;
                }
                decir(player, "El crisol solo funde metal ya elaborado (lingote, lámina o bloque)");
                return InteractionResult.CONSUME;
            }
        } else if (player.isShiftKeyDown()) {
            if (!be.tieneFundido() || be.fundido().getAmount() < ModeloTemperatura.MASA_BLOQUE_MB) {
                decir(player, "Se necesitan 1,296 mB de metal fundido para verter un bloque");
                return InteractionResult.CONSUME;
            }
            BlockPos destino = pos.relative(hit.getDirection());
            BlockState dst = sl.getBlockState(destino);
            if (!(dst.isAir() || dst.canBeReplaced())) {
                decir(player, "No hay sitio para verter el metal fundido");
                return InteractionResult.CONSUME;
            }
            String mat = be.materialFundido();
            var uso = be.verterBloque(sl, pos);
            if (uso.ok()) {
                var bloque = EFFluids.bloqueFundido(mat);
                if (bloque != null) {
                    sl.setBlockAndUpdate(destino, bloque.defaultBlockState());
                }
            }
            decir(player, uso.mensaje());
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl
                && level.getBlockEntity(pos) instanceof CrucibleBlockEntity be) {
            be.soltarContenido(sl, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
