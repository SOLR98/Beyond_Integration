package com.solr98.beyondintegration.client.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.solr98.beyondintegration.BeyondIntegration
import com.solr98.beyondintegration.ClientConfig
import com.solr98.beyondintegration.CommandConfig
import com.solr98.beyondintegration.client.EnchantMergeClientState
import com.solr98.beyondintegration.feature.enchant.EnchantMergeService
import com.solr98.beyondintegration.feature.enchant.EnchantMergeWidget
import com.solr98.beyondintegration.feature.enchant.EnchantmentBookSeparatorHandler
import com.solr98.beyondintegration.network.PacketHandler
import com.solr98.beyondintegration.network.RequestEnchantMergePacket
import com.solr98.beyondintegration.network.SubmitEnchantMergePacket
import com.solr98.beyondintegration.util.NumberFormatUtil
import com.wintercogs.beyonddimensions.api.ui.storage.StorageSidePanel
import com.wintercogs.beyonddimensions.api.ui.storage.StorageSidePanelContext
import com.wintercogs.beyonddimensions.api.ui.storage.StorageSidePanelScope
import com.wintercogs.beyonddimensions.api.ui.storage.StorageSidePanels
import com.wintercogs.beyonddimensions.api.ui.storage.StorageWorkbench
import com.wintercogs.beyonddimensions.api.ui.storage.StorageWorkbenchContext
import com.wintercogs.beyonddimensions.api.ui.storage.StorageWorkbenchScope
import com.wintercogs.beyonddimensions.api.ui.storage.StorageWorkbenchSize
import com.wintercogs.beyonddimensions.api.ui.storage.StorageWorkbenches
import com.wintercogs.beyonddimensions.client.ui.base.BdSlot
import com.wintercogs.beyonddimensions.client.ui.base.BdSlotGrid
import com.wintercogs.beyonddimensions.client.ui.base.tr
import com.wintercogs.beyonddimensions.client.ui.kit.BdChip
import com.wintercogs.beyonddimensions.client.ui.kit.BdGlyphButton
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcon
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcons
import com.wintercogs.beyonddimensions.client.ui.kit.BdSectionLabel
import com.wintercogs.beyonddimensions.client.ui.kit.BdTooltip
import com.wintercogs.beyonddimensions.client.ui.theme.Bd
import com.wintercogs.beyonddimensions.client.ui.theme.BdColors
import com.wintercogs.beyonddimensions.common.menu.DimensionsNetMenu
import com.wintercogs.beyonddimensions.common.menu.widget.CraftingWidget
import dev.compixel.forge.item.ItemIcon
import dev.compixel.forge.item.MinecraftItemIcon
import dev.compixel.host.gameState
import dev.compixel.ui.ore.display.OreText
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.LightTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.EnchantedBookItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.EnchantmentInstance
import org.joml.Quaternionf
import kotlin.math.roundToInt

/** 附魔合并的一行候选（对应服务端 [EnchantMergeService.Candidate]）。 */
data class EnchantMergeRow(
    val enchId: Int,
    val name: String,
    val current: Int,
    val max: Int,
    val books: Long,
    val cost: Long,
    val assume: Boolean,
    val level: Int,
    val targetCost: Long,
    val byLevel: Map<Int, Int>,
    val available: Boolean,
)

/** 附魔合并面板状态：装备槽 + 候选行 + 目标等级与费用。 */
data class EnchantMergeState(
    val slot: Int,
    val inputName: String,
    val rows: List<EnchantMergeRow>,
    val chosen: Map<Int, Int>,
    val totalCost: Long,
    val xp: Long,
)

sealed interface EnchantMergeAction {
    data class SetLevel(val enchId: Int, val level: Int) : EnchantMergeAction
    data class Toggle(val enchId: Int, val on: Boolean) : EnchantMergeAction
    data object Submit : EnchantMergeAction
    data object FillMax : EnchantMergeAction
    data object ClearAll : EnchantMergeAction
    data object Reset : EnchantMergeAction
}

/**
 * 「附魔合并」右侧扩展面板（BD 0.8.11 的 `StorageSidePanel`）。
 * <p>面板顶部是装备槽（由 [EnchantMergeWidget] 提供的菜单真实槽），玩家把装备放进来；
 * 下方列出该装备的附魔（已有 + 可升级），滑条直接选目标等级：拖到 0 表示清除该附魔。
 * <p>数据流：装备变化时发 `RequestEnchantMergePacket` → 服务端 `scan` → `EnchantMergeStatePacket` → [EnchantMergeClientState]；
 * 提交走 `SubmitEnchantMergePacket`（按菜单槽取物、合并后写回），服务端 [EnchantMergeService] 不用改。
 */
object EnchantMergeSidePanel : StorageSidePanel {

    /** 面板 ID，入口页与注册共用。 */
    @JvmField
    val ID: ResourceLocation = ResourceLocation(BeyondIntegration.MODID, "enchant_merge")

    private const val WIDTH = 200
    /** 单个候选行（第一行 + 滑条 + 间距）的固定高度，用于“底部不跟随”时精确补齐，避免翻页移位 */
    private const val MERGE_ROW_HEIGHT = 30

    private var lastRequested: ItemStack = ItemStack.EMPTY

    /** 附魔注册 id -> 目标等级（0 = 清除该附魔）。未列出的项表示不处理。 */
    private val chosen = LinkedHashMap<Int, Int>()

    /** 滑块记忆等级：取消勾选后保留，重新勾选沿用（0.7 行为）。 */
    private val sliderLevels = LinkedHashMap<Int, Int>()

    override fun width(context: StorageSidePanelContext): Int = WIDTH

    override fun onClose(context: StorageSidePanelContext) {
        chosen.clear()
        sliderLevels.clear()
        lastRequested = ItemStack.EMPTY
    }

    private fun readState(context: StorageSidePanelContext): EnchantMergeState {
        val menu = context.menu
        val widget = menu.widget(EnchantMergeWidget::class.java)
        val slot = widget?.inputSlot() ?: -1
        var inputName = ""
        if (slot >= 0) {
            val stack = menu.slots.getOrNull(slot)?.item ?: ItemStack.EMPTY
            if (stack.isEmpty) {
                lastRequested = ItemStack.EMPTY
                chosen.clear()
            } else {
                inputName = stack.hoverName.string
                // 装备变了才重新请求候选（避免每 tick 发包）
                if (!ItemStack.matches(lastRequested, stack)) {
                    lastRequested = stack.copyWithCount(1)
                    chosen.clear()
                    PacketHandler.sendToServer(RequestEnchantMergePacket(stack.copyWithCount(1)))
                }
            }
        }

        val candidates = EnchantMergeClientState.candidates()
        // 当前生效的附魔集合（装备已有且未清除 + 勾选且等级>0），用于实时冲突判定
        val active = ArrayList<net.minecraft.world.item.enchantment.Enchantment>()
        for (c in candidates) {
            val lv = chosen[c.enchId()] ?: c.current()
            if (lv > 0) BuiltInRegistries.ENCHANTMENT.byId(c.enchId())?.let { active.add(it) }
        }
        val rows = candidates.map { c ->
            val ench = BuiltInRegistries.ENCHANTMENT.byId(c.enchId())
            val name = ench?.let { Component.translatable(it.descriptionId).string }.orEmpty()
            val level = chosen[c.enchId()] ?: sliderLevels[c.enchId()] ?: c.current()
            val conflict = c.current() == 0 && ench != null &&
                    active.any { it !== ench && !ench.isCompatibleWith(it) }
            val available = c.current() > 0 || (c.max() > c.current() && !conflict)
            val targetCost = if (level > c.current()) costOf(ench, level, c.assume(), c.byLevel()) else 0L
            EnchantMergeRow(
                enchId = c.enchId(),
                name = name,
                current = c.current(),
                max = c.max(),
                books = c.books(),
                cost = c.cost(),
                assume = c.assume(),
                level = level,
                targetCost = targetCost,
                byLevel = c.byLevel(),
                available = available,
            )
        }
        chosen.keys.retainAll { id -> rows.any { it.enchId == id } }

        return EnchantMergeState(
            slot = slot,
            inputName = inputName,
            rows = rows,
            chosen = HashMap(chosen),
            totalCost = rows.sumOf { it.targetCost },
            xp = EnchantMergeClientState.xp(),
        )
    }

    private fun handle(context: StorageSidePanelContext, action: EnchantMergeAction) {
        when (action) {
            is EnchantMergeAction.SetLevel -> {
                // 滑条最低 0（0 = 清除该附魔），最高不超过该附魔的候选上限；同时记入滑块记忆
                val c = EnchantMergeClientState.candidates().firstOrNull { it.enchId() == action.enchId }
                val max = c?.max()?.coerceAtLeast(0) ?: 0
                val lv = action.level.coerceIn(0, max)
                chosen[action.enchId] = lv
                sliderLevels[action.enchId] = lv
            }

            is EnchantMergeAction.Toggle -> {
                if (action.on) {
                    val c = EnchantMergeClientState.candidates().firstOrNull { it.enchId() == action.enchId }
                    // 勾选优先沿用滑块记忆；否则已有附魔停当前等级、新附魔最高
                    if (c != null) {
                        chosen[action.enchId] = sliderLevels[action.enchId]
                            ?: if (c.current() > 0) c.current() else c.max()
                    }
                } else {
                    // 关 = 该附魔不存在 → 提交 level 0 清除（保留滑块记忆）
                    chosen[action.enchId] = 0
                }
            }

            EnchantMergeAction.Submit -> {
                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val slot = widget.inputSlot()
                val stack = context.menu.slots.getOrNull(slot)?.item ?: return
                if (stack.isEmpty) return
                // 勾选=保留/设置该附魔；未勾选(0)=没有该附魔（清除）；未操作项保持当前等级
                val selections = EnchantMergeClientState.candidates().map { c ->
                    EnchantMergeService.Selection(c.enchId(), chosen[c.enchId()] ?: c.current())
                }
                if (selections.isEmpty()) return
                PacketHandler.sendToServer(
                    SubmitEnchantMergePacket(
                        SubmitEnchantMergePacket.SOURCE_SLOT,
                        slot,
                        stack.copyWithCount(1),
                        selections,
                    )
                )
                chosen.clear()
            }

            EnchantMergeAction.FillMax -> {
                // 与 0.7 一致：只给“可用且不与当前生效集合冲突”的可升级项设满级
                val candidates = EnchantMergeClientState.candidates()
                val active = ArrayList<net.minecraft.world.item.enchantment.Enchantment>()
                for (c in candidates) {
                    val lv = chosen[c.enchId()] ?: c.current()
                    if (lv > 0) BuiltInRegistries.ENCHANTMENT.byId(c.enchId())?.let { active.add(it) }
                }
                for (c in candidates) {
                    if (!c.available() || c.max() <= c.current()) continue
                    val ench = BuiltInRegistries.ENCHANTMENT.byId(c.enchId()) ?: continue
                    if (active.any { it !== ench && !ench.isCompatibleWith(it) }) continue
                    chosen[c.enchId()] = c.max()
                    sliderLevels[c.enchId()] = c.max()
                    active.add(ench)
                }
            }

            EnchantMergeAction.ClearAll -> {
                // 清除：所有已有附魔标记为 level 0（提交后移除，保留滑块记忆）
                EnchantMergeClientState.candidates().forEach { c ->
                    if (c.current() > 0) chosen[c.enchId()] = 0
                }
            }

            EnchantMergeAction.Reset -> {
                chosen.clear()
                sliderLevels.clear()
            }
        }
    }

    @Composable
    override fun ColumnScope.Content(context: StorageSidePanelContext, scope: StorageSidePanelScope) {
        val state by gameState { readState(context) }
        val colors = Bd.colors
        val enabled = scope.shown
        var page by remember { mutableStateOf(0) }
        // 每页行数由客户端配置决定，翻页与合并按钮同屏
        val pageSize = ClientConfig.enchantMergeRows().coerceIn(1, 10)
        val pages = ((state.rows.size + pageSize - 1) / pageSize).coerceAtLeast(1)
        val current = page.coerceIn(0, pages - 1)
        val pageRows = state.rows.drop(current * pageSize).take(pageSize)
        // 底部是否跟随实际可附魔项：false 时补齐到整页高度，按钮位置稳定
        val footerFollows = ClientConfig.enchantMergeFooterFollowsRows()
        // 是否有变更：勾选/取消/调级后与当前等级不同
        val hasChange = state.rows.any { (state.chosen[it.enchId] ?: it.current) != it.current }

        // ── 合并装备槽（工作台区用于合成，合并槽放在面板顶部） ──
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.slot >= 0) {
                BdSlot(scope.slots, state.slot)
                Spacer(Modifier.width(4.dp))
                OreText(
                    state.inputName.ifEmpty { tr("gui.beyond_integration.enchant_merge.empty") },
                    modifier = Modifier.weight(1f),
                    color = if (state.inputName.isEmpty()) colors[BdColors.faint] else colors[BdColors.text],
                    style = Bd.body,
                    maxLines = 1,
                )
            } else {
                OreText(
                    tr("gui.beyond_integration.enchant_merge.empty"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BdSectionLabel(
                tr("beyond_integration.page.enchant_merge.candidates"),
                Modifier.weight(1f),
            )
            BdChip(
                onClick = {
                    if (enabled && state.slot >= 0) {
                        scope.gameThread.post { handle(context, EnchantMergeAction.FillMax) }
                    }
                },
                enabled = enabled && state.slot >= 0,
            ) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.fill_max"),
                    color = colors[BdColors.text],
                    style = Bd.caption,
                )
            }
            Spacer(Modifier.width(2.dp))
            BdChip(
                onClick = {
                    if (enabled && state.slot >= 0) {
                        scope.gameThread.post { handle(context, EnchantMergeAction.ClearAll) }
                    }
                },
                enabled = enabled && state.slot >= 0,
            ) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.clear_all"),
                    color = colors[BdColors.text],
                    style = Bd.caption,
                )
            }
            Spacer(Modifier.width(2.dp))
            BdChip(
                onClick = {
                    if (enabled) scope.gameThread.post { handle(context, EnchantMergeAction.Reset) }
                },
                enabled = enabled,
            ) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.reset"),
                    color = colors[BdColors.text],
                    style = Bd.caption,
                )
            }
        }

        if (state.rows.isEmpty()) {
            OreText(
                tr("beyond_integration.page.enchant_merge.no_candidate"),
                color = colors[BdColors.faint],
                style = Bd.caption,
            )
        } else {
            for (row in pageRows) {
                val active = (state.chosen[row.enchId] ?: row.current) > 0
                // 经验只显示增加量：升级为 +X，降级/清除/不变都显示 0（不出现 -0）
                val signedCost = if (row.level > row.current && row.targetCost > 0) "+${row.targetCost}" else "0"
                // 颜色表示这一项相对当前等级的增减；无变化或消耗为 0 时用正文白色
                val levelColor = when {
                    row.level > row.current -> colors[BdColors.online]
                    row.level < row.current -> colors[BdColors.danger]
                    else -> colors[BdColors.text]
                }
                val xpColor = when {
                    row.targetCost <= 0 -> colors[BdColors.text]
                    row.level > row.current -> colors[BdColors.online]
                    else -> colors[BdColors.danger]
                }
                BdTooltip(
                    tooltip = {
                        OreText(
                            tr(
                                "beyond_integration.page.enchant_merge.row",
                                row.name.ifEmpty { "#${row.enchId}" },
                                levelText(row.current),
                                levelText(row.level),
                            ),
                            color = colors[BdColors.text],
                            style = Bd.caption,
                        )
                        // 等级：目标（最高：附魔自身等级上限）
                        val enchMax = BuiltInRegistries.ENCHANTMENT.byId(row.enchId)?.maxLevel ?: row.max
                        OreText(
                            tr(
                                "beyond_integration.page.enchant_merge.tooltip.level_max",
                                levelText(row.level),
                                levelText(enchMax),
                            ),
                            color = colors[BdColors.text],
                            style = Bd.caption,
                        )
                        OreText(
                            tr("beyond_integration.page.enchant_merge.tooltip.xp", signedCost),
                            color = colors[BdColors.text],
                            style = Bd.caption,
                        )
                        if (row.byLevel.isEmpty()) {
                            OreText(
                                tr("gui.beyond_integration.enchant_merge.tip.no_book"),
                                color = colors[BdColors.faint],
                                style = Bd.caption,
                            )
                        } else {
                            OreText(
                                tr("gui.beyond_integration.enchant_merge.tip.header"),
                                color = colors[BdColors.faint],
                                style = Bd.caption,
                            )
                            val stock = row.byLevel.entries.sortedByDescending { it.key }
                                .joinToString("  ") {
                                    tr("gui.beyond_integration.enchant_merge.tip.book", levelText(it.key), it.value)
                                }
                            OreText(stock, color = colors[BdColors.text], style = Bd.caption)
                        }
                    },
                ) {
                    Column(Modifier.height(MERGE_ROW_HEIGHT.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val checkIcon = remember(row.enchId, active, row.available) {
                                when {
                                    !row.available -> ItemIcon.snapshot(ItemStack(Items.BARRIER))
                                    active -> {
                                        val book = ItemStack(Items.ENCHANTED_BOOK)
                                        BuiltInRegistries.ENCHANTMENT.byId(row.enchId)?.let { ench ->
                                            EnchantedBookItem.addEnchantment(book, EnchantmentInstance(ench, 1))
                                        }
                                        ItemIcon.snapshot(book)
                                    }
                                    else -> ItemIcon.snapshot(ItemStack(Items.BOOK))
                                }
                            }
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clickable(enabled && state.slot >= 0 && row.available) {
                                        scope.gameThread.post {
                                            handle(context, EnchantMergeAction.Toggle(row.enchId, !active))
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                MinecraftItemIcon(
                                    checkIcon,
                                    Modifier.size(12.dp).alpha(if (row.available) 1f else 0.4f),
                                )
                            }
                            Spacer(Modifier.width(3.dp))
                            Box(
                                Modifier.weight(1f).clickable(enabled && row.available) {
                                    scope.gameThread.post {
                                        handle(context, EnchantMergeAction.Toggle(row.enchId, !active))
                                    }
                                },
                            ) {
                                OreText(
                                    row.name.ifEmpty { "#${row.enchId}" },
                                    color = if (row.available) colors[BdColors.text] else colors[BdColors.faint],
                                    style = Bd.caption,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(3.dp))
                            Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterEnd) {
                                OreText(
                                    levelText(row.level),
                                    color = if (row.available) levelColor else colors[BdColors.faint],
                                    style = Bd.caption,
                                )
                            }
                            Spacer(Modifier.width(3.dp))
                            Box(Modifier.width(52.dp), contentAlignment = Alignment.CenterEnd) {
                                OreText(
                                    signedCost,
                                    color = if (row.available) xpColor else colors[BdColors.faint],
                                    style = Bd.caption,
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        LevelSlider(
                            value = row.level,
                            max = row.max,
                            enabled = enabled && state.slot >= 0 && row.available,
                            onValueChange = { lv ->
                                if (enabled) {
                                    scope.gameThread.post { handle(context, EnchantMergeAction.SetLevel(row.enchId, lv)) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                }
            }
        }

        if (!footerFollows && state.rows.isNotEmpty()) {
            val missing = pageSize - pageRows.size
            if (missing > 0) Spacer(Modifier.height((missing * MERGE_ROW_HEIGHT).dp))
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BdGlyphButton(
                BdIcons.ChevronLeft,
                null,
                { if (current > 0) page = current - 1 },
                size = 9.dp,
                enabled = current > 0,
            )
            OreText(
                "${current + 1}/$pages",
                color = colors[BdColors.faint],
                style = Bd.caption,
            )
            BdGlyphButton(
                BdIcons.ChevronRight,
                null,
                { if (current + 1 < pages) page = current + 1 },
                size = 9.dp,
                enabled = current + 1 < pages,
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BdTooltip(
                tooltip = {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.cost", NumberFormatUtil.grouped(state.totalCost)),
                        color = colors[BdColors.text],
                        style = Bd.caption,
                    )
                    OreText(
                        tr("beyond_integration.page.enchant_merge.stored", NumberFormatUtil.grouped(state.xp)),
                        color = colors[BdColors.text],
                        style = Bd.caption,
                    )
                    // 逐项明细（0.7 经验 tooltip）
                    for (row in state.rows) {
                        if (row.level > row.current) {
                            OreText(
                                tr(
                                    "beyond_integration.page.enchant_merge.xp_item",
                                    row.name,
                                    levelText(row.level),
                                    row.targetCost,
                                ),
                                color = colors[BdColors.text],
                                style = Bd.caption,
                            )
                        }
                    }
                    if (CommandConfig.useFormula()) {
                        OreText(CommandConfig.costFormula(), color = colors[BdColors.faint], style = Bd.caption)
                    }
                    if (state.totalCost > 0) {
                        OreText(
                            tr(
                                "beyond_integration.page.enchant_merge.xp_level_equiv",
                                levelFromXp(state.totalCost),
                            ),
                            color = colors[BdColors.faint],
                            style = Bd.caption,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Column {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.cost", NumberFormatUtil.compactLarge(state.totalCost)),
                        color = if (state.totalCost > state.xp) colors[BdColors.danger] else colors[BdColors.text],
                        style = Bd.caption,
                    )
                    OreText(
                        tr("beyond_integration.page.enchant_merge.stored", NumberFormatUtil.compactLarge(state.xp)),
                        color = colors[BdColors.text],
                        style = Bd.caption,
                    )
                }
            }
            BdTooltip(
                tooltip = {
                    val lines = previewLines(context, state)
                    if (lines.isEmpty()) {
                        OreText(
                            tr("gui.beyond_integration.enchant_merge.preview.empty"),
                            color = colors[BdColors.faint],
                            style = Bd.caption,
                        )
                    } else {
                        OreText(
                            tr("gui.beyond_integration.enchant_merge.preview.title"),
                            color = colors[BdColors.text],
                            style = Bd.caption,
                        )
                        for (line in lines) {
                            OreText(line, color = colors[BdColors.text], style = Bd.caption)
                        }
                    }
                },
            ) {
                BdChip(
                    onClick = { if (enabled) scope.gameThread.post { handle(context, EnchantMergeAction.Submit) } },
                    enabled = enabled && state.slot >= 0 && hasChange && state.totalCost <= state.xp,
                ) {
                    OreText(tr("beyond_integration.page.enchant_merge.action"), color = colors[BdColors.text], style = Bd.caption)
                }
            }
        }
    }

    /** 行内等级滑条：占满一行、窄滑块（6dp）；拖动/点击/滚轮都按比例换算成目标等级。 */
    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun LevelSlider(
        value: Int,
        max: Int,
        enabled: Boolean,
        onValueChange: (Int) -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val colors = Bd.colors
        val range = max.coerceAtLeast(1)
        // 手势闭包在 pointerInput 的 key 不变时会保留旧值，这里用 state 保证拖动始终按最新上限换算
        val currentMax by rememberUpdatedState(range)
        val density = LocalDensity.current
        val thumbW = with(density) { 6.dp.toPx() }
        val thumbH = with(density) { 10.dp.toPx() }
        val update by rememberUpdatedState(onValueChange)
        val fraction = (value.coerceIn(0, range).toFloat() / range)

        Canvas(
            modifier
                .height(12.dp)
                .onPointerEvent(PointerEventType.Scroll) { event ->
                    if (!enabled) return@onPointerEvent
                    val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (dy == 0f) return@onPointerEvent
                    val next = (value + if (dy < 0f) 1 else -1).coerceIn(0, currentMax)
                    if (next != value) update(next)
                    event.changes.forEach { it.consume() }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    fun set(x: Float) {
                        val usable = (size.width.toFloat() - thumbW).coerceAtLeast(1f)
                        val f = ((x - thumbW / 2f) / usable).coerceIn(0f, 1f)
                        update((f * currentMax).roundToInt())
                    }
                    detectTapGestures { offset -> set(offset.x) }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    fun set(x: Float) {
                        val usable = (size.width.toFloat() - thumbW).coerceAtLeast(1f)
                        val f = ((x - thumbW / 2f) / usable).coerceIn(0f, 1f)
                        update((f * currentMax).roundToInt())
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> set(offset.x) },
                    ) { change, _ ->
                        set(change.position.x)
                        change.consume()
                    }
                },
        ) {
            val cy = size.height / 2f
            val usable = (size.width - thumbW).coerceAtLeast(1f)
            val cx = thumbW / 2f + usable * fraction
            val track = if (enabled) colors[BdColors.activeEdge] else colors[BdColors.faint]
            drawRect(track, topLeft = Offset(0f, cy - 1.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
            if (fraction > 0f) {
                drawRect(
                    colors[BdColors.online],
                    topLeft = Offset(0f, cy - 1.dp.toPx()),
                    size = Size(cx, 2.dp.toPx()),
                )
            }
            // 刻度：每个整数等级一条短竖线，0 与最高等级贴两侧边缘
            val tickW = 1.dp.toPx()
            val tickH = 6.dp.toPx()
            val tickSpan = (size.width - tickW).coerceAtLeast(0f)
            for (i in 0..range) {
                val tx = tickW / 2f + tickSpan * (i.toFloat() / range)
                drawRect(
                    colors[BdColors.faint],
                    topLeft = Offset(tx - tickW / 2f, cy - tickH / 2f),
                    size = Size(tickW, tickH),
                )
            }
            // 滑块：长方形
            drawRect(
                if (enabled) colors[BdColors.online] else colors[BdColors.faint],
                topLeft = Offset(cx - thumbW / 2f, cy - thumbH / 2f),
                size = Size(thumbW, thumbH),
            )
        }
    }

    /** 合并结果预览：装备现有附魔 + 勾选后的结果（用于合并按钮悬浮框）。 */
    private fun previewLines(context: StorageSidePanelContext, state: EnchantMergeState): List<String> {
        val stack = context.menu.slots.getOrNull(state.slot)?.item ?: return emptyList()
        val map = LinkedHashMap<Int, Int>()
        EnchantmentHelper.getEnchantments(stack).forEach { (ench, lv) ->
            map[BuiltInRegistries.ENCHANTMENT.getId(ench)] = lv
        }
        for (row in state.rows) {
            val lv = state.chosen[row.enchId] ?: row.current
            if (lv > 0) map[row.enchId] = lv else map.remove(row.enchId)
        }
        return map.entries.sortedByDescending { it.value }.map { (id, lv) ->
            val ench = BuiltInRegistries.ENCHANTMENT.byId(id)
            val name = ench?.let { Component.translatable(it.descriptionId).string } ?: "#$id"
            "$name ${levelText(lv)}"
        }
    }

    /** 由经验点估算“玩家从 0 级升到该级”（0.7 同款公式）。 */
    private fun levelFromXp(xp: Long): Int {
        var level = 0
        var remaining = xp
        while (level < 100000) {
            val need = if (level <= 15) 2L * level + 7 else if (level <= 30) 5L * level - 38 else 9L * level - 158
            if (remaining < need) break
            remaining -= need
            level++
        }
        return level
    }

    /** 升到 [level] 的费用（与 0.7 / 服务端一致）：书费 + 拆分步数 + 额外项，最后应用倍率/百分比。 */
    private fun costOf(
        ench: net.minecraft.world.item.enchantment.Enchantment?,
        level: Int,
        assume: Boolean,
        byLevel: Map<Int, Int>,
    ): Long {
        if (ench == null) return 0L
        val mergeCost = EnchantmentBookSeparatorHandler.calcCost(listOf(EnchantmentInstance(ench, level)), 1L)
        val extra = CommandConfig.enchantMergeExtraCostPerEnchant()
        val base = if (assume && byLevel.isEmpty()) {
            mergeCost + CommandConfig.enchantMergeAssumeAllExtraCost() + extra
        } else if (byLevel.containsKey(level)) {
            mergeCost + extra
        } else {
            val from = byLevel.keys.filter { it > level }.minOrNull() ?: return 0L
            mergeCost + CommandConfig.enchantMergeSplitXpCost().toLong() * (from - level) * 20L + extra
        }
        return scaleCost(base)
    }

    /** 统一的费用缩放（倍率 + 百分比加成）。 */
    private fun scaleCost(base: Long): Long {
        val mult = CommandConfig.enchantMergeCostMultiplier()
        val pct = CommandConfig.enchantMergeCostPercentBonus()
        return maxOf(0L, Math.round(base * mult * (1.0 + pct / 100.0)))
    }

    private fun levelText(level: Int): String {
        if (level <= 0) return "-"
        return if (ClientConfig.enchantLevelRoman() && level < ROMAN.size) ROMAN[level] else level.toString()
    }

    private val ROMAN = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
}

/**
 * 「附魔合并」在存储界面工作台下拉框里的占位界面：只提示用右侧面板。
 * 真正的操作区是 [EnchantMergeSidePanel]，装备槽来自 [EnchantMergeWidget]。
 */
object EnchantMergeWorkbenchUi : StorageWorkbench {
    override fun title(context: StorageWorkbenchContext): Component =
        Component.translatable("beyond_integration.page.enchant_merge.title")

    override fun size(context: StorageWorkbenchContext): StorageWorkbenchSize =
        StorageWorkbenchSize(StorageWorkbenches.MAX_WIDTH, 72)

    /** 工作台内的玩家预览：用 CompixelUI 的 native 图标回调在 16x16 GUI 区域内渲染玩家模型（面向鼠标）。 */
    private fun playerIcon(): ItemIcon? {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return null
        return ItemIcon.drawn(
            "beyond_integration:enchant_merge_player",
            java.util.function.Consumer<GuiGraphics> { g ->
                // 鼠标相对窗口中心 → 身体朝向 / 头部俯仰（0.7 同款思路，按屏幕中心近似）
                val window = mc.window
                val scale = window.guiScale.coerceAtLeast(1.0)
                val mx = mc.mouseHandler.xpos() / scale
                val my = mc.mouseHandler.ypos() / scale
                val dx = (mx - window.guiScaledWidth / 2.0).coerceIn(-120.0, 120.0)
                val dy = (my - window.guiScaledHeight / 2.0).coerceIn(-120.0, 120.0)
                val yaw = (dx * 0.35).coerceIn(-35.0, 35.0)
                val pitch = (dy * 0.3).coerceIn(-18.0, 18.0)
                val prevBody = player.yBodyRot
                val prevYaw = player.yRot
                player.yBodyRot = 180f + yaw.toFloat()
                player.yRot = 180f + yaw.toFloat()
                val quat = Quaternionf()
                    .rotateZ(Math.PI.toFloat())
                    .rotateX(pitch.toFloat() * (Math.PI / 180.0).toFloat())
                g.pose().pushPose()
                g.pose().translate(8.0, 15.0, 50.0)
                g.pose().scale(8.5f, 8.5f, -8.5f)
                g.pose().mulPose(quat)
                mc.entityRenderDispatcher.render(
                    player, 0.0, 0.0, 0.0, 0f, 1f,
                    g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT,
                )
                g.pose().popPose()
                player.yBodyRot = prevBody
                player.yRot = prevYaw
            },
        )
    }

    @Composable
    override fun Content(context: StorageWorkbenchContext, scope: StorageWorkbenchScope) {
        // 切换到本工作台时自动展开右侧合并面板
        LaunchedEffect(Unit) {
            scope.gameThread.post { StorageSidePanels.open(context.screen, EnchantMergeSidePanel.ID) }
        }
        val widget = context.menu.widget(EnchantMergeWidget::class.java)
        // 0.7 合成台坐标（工作台区 173×72，面板 176×72）：
        // 盔甲列 x=8（头盔 y=1、胸甲 19、护腿 37、靴 55）、模型中心 x=50 底 y=67、结果槽 x=153 y=20、副手 x=77 y=55
        Box(Modifier.size(StorageWorkbenches.MAX_WIDTH.dp, 72.dp)) {
            if (widget == null) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.use_side_panel"),
                    color = Bd.colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else {
                // 左：盔甲竖排（头盔→靴）
                val order = intArrayOf(3, 2, 1, 0)
                for (i in 0 until 4) {
                    Box(Modifier.offset(8.dp, (1 + i * 18).dp)) {
                        BdSlot(scope.slots, widget.armorSlot(order[i]))
                    }
                }
                // 中：玩家模型
                val icon = remember { playerIcon() }
                if (icon != null) {
                    Box(Modifier.offset(22.dp, 6.dp)) {
                        MinecraftItemIcon(icon, Modifier.size(56.dp))
                    }
                }
                // 右：3×3 合成格 + 结果（复用 BD 自带合成部件）
                val crafting = context.menu.widget(CraftingWidget::class.java)
                if (crafting != null) {
                    val grid = (crafting.gridStart() until crafting.gridEnd()).toList()
                    Box(Modifier.offset(77.dp, 1.dp)) {
                        BdSlotGrid(scope.slots, grid, 3)
                    }
                    Box(Modifier.offset(153.dp, 20.dp)) {
                        BdSlot(scope.slots, crafting.resultSlot())
                    }
                    // 合成格 → 结果的输出箭头
                    Box(Modifier.offset(135.dp, 26.dp)) {
                        BdIcon(BdIcons.ArrowRight, color = Bd.colors[BdColors.accent])
                    }
                }
                // 下：副手
                Box(Modifier.offset(77.dp, 55.dp)) {
                    BdSlot(scope.slots, widget.offhandSlot())
                }
            }
        }
    }
}
