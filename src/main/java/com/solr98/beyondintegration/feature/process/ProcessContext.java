package com.solr98.beyondintegration.feature.process;

import com.wintercogs.beyonddimensions.api.dimensionnet.DimensionsNet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 一次处理所需的上下文。
 *
 * @param level  服务端世界（配方/注册表查询用）
 * @param net    吸入物要进的 BD 网络
 * @param holder 载体持有者（磁铁：玩家/实体；其它载体可为 null）
 * @param pos    载体位置（磁铁=持有者所在方块；用于日志/调试）
 */
public record ProcessContext(Level level, DimensionsNet net, @Nullable Entity holder, BlockPos pos) {
}
