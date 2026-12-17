package com.solr98.beyondintegration.client.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.graphics.Color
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
import com.wintercogs.beyonddimensions.api.storage.key.impl.ItemStackKey
import com.solr98.beyondintegration.feature.enchant.merge.AffixUpgradePreview
import com.solr98.beyondintegration.feature.enchant.preset.EntryKind
import com.solr98.beyondintegration.feature.enchant.preset.MergePreset
import com.solr98.beyondintegration.feature.enchant.preset.MergePresetStore
import com.solr98.beyondintegration.feature.enchant.preset.PresetEntry
import com.solr98.beyondintegration.network.SubmitAffixSetPacket
import com.solr98.beyondintegration.network.SubmitAffixLevelPacket
import com.solr98.beyondintegration.network.SubmitGemSocketPacket
import com.solr98.beyondintegration.network.SubmitApothBatchPacket
import com.solr98.beyondintegration.network.SubmitRarityUpgradePacket
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper
import dev.shadowsoffire.apotheosis.adventure.socket.AddSocketsRecipe
import dev.shadowsoffire.apotheosis.adventure.affix.Affix
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper
import dev.shadowsoffire.apotheosis.adventure.affix.AffixRegistry
import dev.shadowsoffire.apotheosis.adventure.affix.AffixType
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry
import dev.shadowsoffire.placebo.reload.DynamicHolder
import net.minecraft.util.RandomSource
import org.apache.commons.lang3.mutable.MutableInt
import com.solr98.beyondintegration.network.PacketHandler
import com.solr98.beyondintegration.network.RequestEnchantMergePacket
import com.solr98.beyondintegration.network.RequestRarityRollPacket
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
import com.wintercogs.beyonddimensions.client.ui.kit.BdDropdown
import com.wintercogs.beyonddimensions.client.ui.kit.BdGlyphButton
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcon
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcons
import com.wintercogs.beyonddimensions.client.ui.kit.BdPopover
import com.wintercogs.beyonddimensions.client.ui.kit.BdSectionLabel
import com.wintercogs.beyonddimensions.client.ui.kit.BdSegmented
import com.wintercogs.beyonddimensions.client.ui.kit.BdTextField
import com.wintercogs.beyonddimensions.client.ui.kit.BdTooltip
import com.wintercogs.beyonddimensions.client.ui.theme.Bd
import com.wintercogs.beyonddimensions.client.ui.theme.BdColors
import com.wintercogs.beyonddimensions.common.menu.DimensionsNetMenu
import com.wintercogs.beyonddimensions.common.menu.widget.CraftingWidget
import dev.compixel.forge.item.ItemIcon
import dev.compixel.forge.item.MinecraftItemIcon
import dev.compixel.host.gameState
import dev.compixel.ui.ore.display.OreText
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.EnchantedBookItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.EnchantmentInstance
import net.minecraft.world.item.crafting.RecipeType
import net.minecraftforge.fml.loading.FMLPaths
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

/** 神化词缀一行（id + 当前强度百分比）。 */
data class AffixRow(
    val id: ResourceLocation,
    val name: String,
    val percent: Int,
)

/** 稀有度升级里会失效的词缀；[typeOrdinal] 用于筛出同类型的替换候选。 */
data class RarityBrokenRow(
    val id: ResourceLocation,
    val name: String,
    val typeOrdinal: Int,
    val percent: Int,
)

/** 稀有度升级可用的替换候选。 */
data class RarityCandidateRow(
    val id: ResourceLocation,
    val name: String,
    val typeOrdinal: Int,
)

/** 可升级到的稀有度档位（[ordinal] 是 `RarityRegistry` 里的序号）。 */
data class RarityOption(
    val ordinal: Int,
    val name: String,
)

/** 网络里的一种宝石（物品快照 + 当前库存数量）。 */
data class NetworkGem(
    val stack: ItemStack,
    val count: Long,
)

/** 普通物品赋稀有度时「计划」里的一条词缀（尚未写到物品上）。 */
data class PlannedAffix(
    val id: ResourceLocation,
    val typeOrdinal: Int,
)

/** 附魔合并面板状态：装备槽 + 候选行 + 目标等级与费用。 */
data class EnchantMergeState(
    val slot: Int,
    val inputName: String,
    val rows: List<EnchantMergeRow>,
    val chosen: Map<Int, Int>,
    val totalCost: Long,
    val xp: Long,
    /** 稀有度区块的提示文本（目标/失效词缀/费用），为空表示不可用。 */
    val rarityText: String = "",
    /** 神化词缀（id + 强度%）。 */
    val affixRows: List<AffixRow> = emptyList(),
    /** 玩家背包里的宝石（最多 5 个，用于镶嵌）。 */
    val gems: List<ItemStack> = emptyList(),
    /** 与 [gems] 一一对应：这颗宝石能否镶嵌到当前装备（类别匹配）。 */
    val gemCompatible: List<Boolean> = emptyList(),
    /** 网络里每种宝石（按完整 ItemStackKey）的当前库存数量。 */
    val gemCounts: Map<ItemStackKey, Long> = emptyMap(),
    /** 还能扩展宝石位时，按 Apotheosis 配方需要消耗的材料（镶孔符石）；否则 null。 */
    val socketMaterial: ItemStack? = null,
    /** 装备的镶孔总数（Apotheosis 的 affix_data.sockets）。 */
    val socketCount: Int = 0,
    /** 已镶嵌的宝石数量。 */
    val socketUsed: Int = 0,
    /** 已镶嵌的宝石（按插槽顺序）。 */
    val socketedGems: List<ItemStack> = emptyList(),
    /** 降级后预计的镶孔数（-1 = 不是降级或未预览）。 */
    val downgradeSockets: Int = -1,
    /** 稀有度升级的目标稀有度名（本地化）；空表示装备没有词缀或目标不可用。 */
    val rarityTargetName: String = "",
    /** 新稀有度下会失效的词缀。 */
    val rarityBroken: List<RarityBrokenRow> = emptyList(),
    /** 目标稀有度下可用的替换候选（全部类型，UI 按 typeOrdinal 过滤）。 */
    val rarityCandidates: List<RarityCandidateRow> = emptyList(),
    /** 升级一次消耗的目标稀有度材料数。 */
    val rarityMaterialCost: Int = 0,
    /** 升级是否额外需要 1 个强化符。 */
    val rarityRequireSigil: Boolean = false,
    /** 目标稀有度是否高于当前（否则不可升级）。 */
    val rarityCanUpgrade: Boolean = false,
    /** 目标稀有度低于当前 = 降级（会移除新稀有度下失效的词缀，可能减少镶孔）。 */
    val rarityDowngrade: Boolean = false,
    /** 当前选择是「无」= 清除稀有度（删除稀有度与词缀）。 */
    val rarityClear: Boolean = false,
    /** 当前选择是「保持」= 不改动稀有度（默认）。 */
    val rarityKeep: Boolean = true,
    /** 装备当前的稀有度序号（-1 = 无稀有度），用于判断是否发生变化。 */
    val rarityCurrentOrdinal: Int = -1,
    /** 目标稀有度的词缀上限（规则条数，不含镶孔/耐久）；-1 = 没有目标。 */
    val affixLimit: Int = -1,
    /** 可升级到的更高稀有度档位（升序）。 */
    val rarityOptions: List<RarityOption> = emptyList(),
    /** 当前目标在 [rarityOptions] 里的下标。 */
    val raritySelectedIndex: Int = 0,
    /** 普通物品赋稀有度时要写入的计划词缀 id（已有稀有度时为空）。 */
    val plannedAdds: List<ResourceLocation> = emptyList(),
    /** 赋稀有度时按规则生成的镶孔数。 */
    val plannedSockets: Int = 0,
    /** 已保存的方案名（按保存顺序）。 */
    val presets: List<String> = emptyList(),    /** 当前选中的方案名（空 = 未选中）。 */
    val presetSelected: String = "",
    /** 稀有度升级的替换选择快照（失效词缀 → 替换词缀）。 */
    val rarityPicks: Map<ResourceLocation, ResourceLocation> = emptyMap(),
)

sealed interface EnchantMergeAction {
    data class SetLevel(val enchId: Int, val level: Int) : EnchantMergeAction
    data class Toggle(val enchId: Int, val on: Boolean) : EnchantMergeAction
    data object Submit : EnchantMergeAction
    data object FillMax : EnchantMergeAction
    data object ClearAll : EnchantMergeAction
    data object Reset : EnchantMergeAction
    data object RarityUpgrade : EnchantMergeAction
    data class RaritySelect(val ordinal: Int) : EnchantMergeAction
    data class PlannedRandomize(val id: ResourceLocation, val typeOrdinal: Int) : EnchantMergeAction
    data class PlannedAddAffix(val id: ResourceLocation, val typeOrdinal: Int) : EnchantMergeAction
    data class SubmitApoth(
        val rarityOrdinal: Int,
        val affixes: Map<ResourceLocation, Int>,
        val gems: List<ItemStack>,
        val addSockets: Int,
    ) : EnchantMergeAction
    data class RarityPick(val broken: ResourceLocation, val replacement: ResourceLocation) : EnchantMergeAction
    data class AffixUp(val id: ResourceLocation) : EnchantMergeAction
    data class AffixSet(val id: ResourceLocation, val percent: Int) : EnchantMergeAction
    data class SocketGem(val gem: ItemStack) : EnchantMergeAction
    data class PresetSave(val name: String) : EnchantMergeAction
    data class PresetApply(val name: String) : EnchantMergeAction
    data class PresetDelete(val name: String) : EnchantMergeAction
    data object PresetExport : EnchantMergeAction
    data object PresetImport : EnchantMergeAction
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

    /** 词缀强度档位（BdSegmented 的选项，与「每 25% 一档强化符」的收费一致）。 */
    private val AFFIX_LEVEL_OPTIONS = listOf("0%", "25%", "50%", "75%", "100%")

    private var lastRequested: ItemStack = ItemStack.EMPTY

    /** 附魔注册 id -> 目标等级（0 = 清除该附魔）。未列出的项表示不处理。 */
    private val chosen = LinkedHashMap<Int, Int>()

    /** 滑块记忆等级：取消勾选后保留，重新勾选沿用（0.7 行为）。 */
    private val sliderLevels = LinkedHashMap<Int, Int>()

    /** 稀有度升级的目标下标（-2 = 未初始化，自动取当前+1；-1 = 玩家选了「无」）。 */
    /** 稀有度目标：-3 = 未初始化（自动选当前档位）；-1 = 无；>=0 = 档位。 */
    private var rarityTarget = -3
    /** 稀有度升级选定的替换项：失效词缀 id → 替换词缀 id。 */
    private val rarityPicks = LinkedHashMap<ResourceLocation, ResourceLocation>()

    /** 最近一次 [readState] 算出的失效词缀与候选，供提交时补齐默认选择。 */
    private var lastBroken: List<RarityBrokenRow> = emptyList()
    private var lastCandidates: List<RarityCandidateRow> = emptyList()

    /** 普通物品赋稀有度时「计划」里的词缀（改稀有度时复用，不重新随机）。 */
    private var plannedAffixes: List<PlannedAffix> = emptyList()
    private var plannedSockets = 0
    private var plannedFor: ItemStack = ItemStack.EMPTY
    /** 预览孔数对应的装备快照（降级时用来判断预览是否仍然有效）。 */
    private var plannedSocketsFor: ItemStack = ItemStack.EMPTY

    /** 方案面板当前选中的方案名（空 = 未选中）。 */
    private var presetSelected = ""

    override fun width(context: StorageSidePanelContext): Int = WIDTH

    override fun onClose(context: StorageSidePanelContext) {
        chosen.clear()
        sliderLevels.clear()
        lastRequested = ItemStack.EMPTY
        rarityPicks.clear()
        rarityTarget = -3
        plannedAffixes = emptyList()
        plannedSockets = 0
        plannedFor = ItemStack.EMPTY
        lastBroken = emptyList()
        lastCandidates = emptyList()
    }

    /**
     * 实时检测网络里的宝石：
     * <ul>
     *   <li>面板展开时全量扫描一次客户端完整库存</li>
     *   <li>之后订阅库存增量（[subscribeDelta]）：只有变化的 key 是宝石时才重新收集
     *       （镶嵌消耗、摘除返还、玩家手动存取都会触发）</li>
     * </ul>
     */
    @Composable
    private fun rememberNetworkGems(
        context: StorageSidePanelContext,
        shown: Boolean,
    ): State<List<NetworkGem>> {
        val snapshot = remember { mutableStateOf<List<NetworkGem>>(emptyList()) }
        // owner 必须由 remember 持有强引用：BD 的订阅对 owner 用弱引用，局部 Any() 会被 GC 导致监听丢失
        val owner = remember { Any() }
        LaunchedEffect(shown) {
            if (shown) {
                snapshot.value = collectNetworkGems(context)
            }
        }
        DisposableEffect(context.menu.storage, shown) {
            if (!shown) {
                return@DisposableEffect onDispose { }
            }
            val sub = context.menu.storage.subscribeDelta(owner) { key, _, _ ->
                if (key is ItemStackKey) {
                    val stack = key.readOnlyStack
                    if (!stack.isEmpty && stack.item is GemItem) {
                        snapshot.value = collectNetworkGems(context)
                    }
                }
            }
            onDispose { sub.close() }
        }
        return snapshot
    }

    /** 从客户端已同步的完整网络库存里收集全部宝石（带库存数量）。 */
    private fun collectNetworkGems(context: StorageSidePanelContext): List<NetworkGem> {
        val out = ArrayList<NetworkGem>()
        for (ka in context.menu.storage.storage) {
            val key = ka.key
            if (key !is ItemStackKey) continue
            val stack = key.readOnlyStack
            if (stack.isEmpty || stack.item !is GemItem) continue
            out.add(NetworkGem(stack.copyWithCount(1), ka.amount))
        }
        return out
    }

    private fun readState(context: StorageSidePanelContext, networkGems: List<NetworkGem>): EnchantMergeState {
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
                    rarityPicks.clear()
                    rarityTarget = -3
                    plannedAffixes = emptyList()
                    plannedSockets = 0
                    plannedFor = ItemStack.EMPTY
                    PacketHandler.sendToServer(RequestEnchantMergePacket(stack.copyWithCount(1)))
                }
            }
        }

        // ── 稀有度预览（已有词缀：升级；普通可附魔物品：赋稀有度） ──
        val inputStack = if (slot >= 0) menu.slots.getOrNull(slot)?.item ?: ItemStack.EMPTY else ItemStack.EMPTY
        var rarityText = ""
        var rarityTargetName = ""
        var rarityMaterialCost = 0
        var rarityRequireSigil = false
        var rarityCanUpgrade = false
        var rarityDowngrade = false
        var rarityClear = false
        var rarityOptions: List<RarityOption> = emptyList()
        var raritySelectedIndex = 0
        var rarityCurrentOrdinal = -1
        var affixLimit = -1
        val rarityBroken = ArrayList<RarityBrokenRow>()
        val rarityCandidates = ArrayList<RarityCandidateRow>()
        val hasAffix = !inputStack.isEmpty && AffixHelper.hasAffixes(inputStack)
        val itemCategory = if (inputStack.isEmpty) LootCategory.NONE else LootCategory.forItem(inputStack)
        val canAttach = !inputStack.isEmpty && !itemCategory.isNone
        if (hasAffix || canAttach) {
            val ordered = RarityRegistry.INSTANCE.orderedRarities
            if (ordered.isNotEmpty()) {
                val cur = AffixHelper.getRarity(inputStack)
                val curOrd = if (cur.isBound) cur.get().ordinal() else -1
                // 未初始化（-3）：默认选中装备当前稀有度；普通物品没有稀有度时选「无」
                if (rarityTarget == -3) {
                    rarityTarget = if (curOrd >= 0) curOrd else -1
                }
                // 越界的目标回落到当前档位
                if (rarityTarget >= ordered.size) {
                    rarityTarget = if (curOrd >= 0) curOrd else -1
                }
                // 选项：无 + 全部档位（选中当前档位 = 保持）
                val options = ArrayList<RarityOption>()
                options.add(RarityOption(-1, tr("beyond_integration.page.enchant_merge.rarity_none")))
                for (i in 0 until ordered.size) {
                    val holder = ordered[i]
                    if (!holder.isBound) continue
                    val key = RarityRegistry.INSTANCE.getKey(holder.get())
                    options.add(RarityOption(i, tr("rarity.$key")))
                }
                rarityOptions = options
                raritySelectedIndex = options.indexOfFirst { it.ordinal == rarityTarget }
                    .coerceAtLeast(0)
                rarityCurrentOrdinal = curOrd
                // 「无」与「当前档位」不构成变化，也就不算失效词缀与费用
                val target = if (rarityTarget >= 0) {
                    ordered.getOrNull(rarityTarget)?.takeIf { it.isBound }?.get()
                } else {
                    null
                }
                if (target != null) {
                    rarityCanUpgrade = target.ordinal() > curOrd
                    rarityDowngrade = curOrd >= 0 && target.ordinal() < curOrd
                    affixLimit = affixRuleCount(target)
                    rarityTargetName = tr("rarity.${RarityRegistry.INSTANCE.getKey(target)}")
                    val preview = AffixUpgradePreview.of(inputStack, target)
                    rarityMaterialCost = preview.materialCost()
                    rarityRequireSigil = preview.requireSigil()
                    for (b in preview.broken()) {
                        rarityBroken.add(
                            RarityBrokenRow(
                                id = b.id,
                                name = b.name.string,
                                typeOrdinal = b.type.ordinal,
                                percent = (b.level * 100).roundToInt(),
                            )
                        )
                    }
                    // 普通物品：计划词缀里不合法的（换了稀有度后失效的）也要标红
                    if (!hasAffix) {
                        for (planned in plannedAffixes) {
                            val holder = AffixRegistry.INSTANCE.holder<Affix>(planned.id)
                            val ok = holder.isBound && runCatching {
                                holder.get().canApplyTo(inputStack, itemCategory, target)
                            }.getOrDefault(false)
                            if (!ok && rarityBroken.none { it.id == planned.id }) {
                                rarityBroken.add(
                                    RarityBrokenRow(
                                        id = planned.id,
                                        name = affixName(planned.id),
                                        typeOrdinal = planned.typeOrdinal,
                                        percent = 50,
                                    )
                                )
                            }
                        }
                    }
                    for (c in preview.candidates()) {
                        rarityCandidates.add(
                            RarityCandidateRow(
                                id = c.id,
                                name = affixName(c.id),
                                typeOrdinal = c.type.ordinal,
                            )
                        )
                    }
                    rarityText = if (rarityDowngrade) {
                        tr(
                            "beyond_integration.page.enchant_merge.rarity_downgrade_hint",
                            rarityBroken.size,
                        )
                    } else {
                        buildString {
                            if (rarityMaterialCost > 0) {
                                append(
                                    tr(
                                        "beyond_integration.page.enchant_merge.rarity_cost_materials",
                                        rarityMaterialCost,
                                    )
                                )
                            }
                            if (rarityRequireSigil) {
                                if (isNotEmpty()) append("  ")
                                append(tr("beyond_integration.page.enchant_merge.rarity_cost_sigil"))
                            }
                        }
                    }
                }
                // 选「无」= 清除稀有度与词缀（普通物品本来就没有稀有度，不显示）
                if (rarityTarget == -1 && curOrd >= 0) {
                    rarityClear = true
                    rarityText = tr("beyond_integration.page.enchant_merge.rarity_clear_hint")
                }
            }
        } else {
            rarityTarget = -3
        }
        lastBroken = rarityBroken
        lastCandidates = rarityCandidates

        val affixRows = ArrayList<AffixRow>()
        if (hasAffix) {
            for (inst in AffixHelper.getAffixes(inputStack).values) {
                if (!inst.isValid) continue
                val id = inst.affix().getId()
                affixRows.add(AffixRow(id, affixName(id), (inst.level() * 100).roundToInt()))
            }
        } else if (plannedAffixes.isNotEmpty()) {
            // 普通物品：显示「计划」里随机生成的词缀
            for (planned in plannedAffixes) {
                affixRows.add(AffixRow(planned.id, affixName(planned.id), 50))
            }
        }
        // 宝石由 Composable 在展开/装备变化/库存变化时从客户端完整库存收集一次后传入
        val gemStacks = ArrayList<ItemStack>(networkGems.map { it.stack })
        val gemCounts = networkGems.associate { ItemStackKey(it.stack.copyWithCount(1)) to it.count }
        // 每颗宝石是否能镶到当前装备（类别不匹配的宝石不能镶）
        val gemCompatible = gemStacks.map { gem ->
            runCatching { GemInstance.socketed(itemCategory, gem).isValid }.getOrDefault(false)
        }
        // 镶孔：总数来自 affix_data.sockets，已用数 = 有效宝石实例
        var socketCount = 0
        var socketUsed = 0
        val socketedGems = ArrayList<ItemStack>()
        if (!inputStack.isEmpty) {
            socketCount = SocketHelper.getSockets(inputStack)
            val socketed = SocketHelper.getGems(inputStack)
            for (inst in socketed) {
                if (inst != null && inst.isValid) {
                    socketUsed++
                    socketedGems.add(inst.gemStack())
                }
            }
        }
        // 可扩展的宝石位：按 Apotheosis 的 add_sockets 配方找当前孔数还能用的那一条，
        // 材料用于面板上的「添加宝石位」行（只显示一行）
        var socketMaterial: ItemStack? = null
        if (!inputStack.isEmpty) {
            val recipes = Minecraft.getInstance().level?.recipeManager
                ?.getAllRecipesFor(RecipeType.SMITHING)
                ?.filterIsInstance<AddSocketsRecipe>()
                .orEmpty()
            val add = recipes.firstOrNull { socketCount < it.maxSockets }
            socketMaterial = add?.input?.items?.firstOrNull { !it.isEmpty }?.copyWithCount(1)
        }
        // 降级时的镶孔预览：优先用服务端下发的种子（与服务端结果一致），没有种子时退回本地预估
        val rollSeed = EnchantMergeClientState.rollSeed(rarityTarget)
        val downgradeSockets = if (rarityDowngrade) {
            val rarity = RarityRegistry.INSTANCE.orderedRarities
                .getOrNull(rarityTarget)?.takeIf { it.isBound }?.get()
            when {
                rarity == null -> -1
                rollSeed != null -> rollSockets(rarity, RandomSource.create(rollSeed))
                !plannedSocketsFor.isEmpty && ItemStack.matches(plannedSocketsFor, inputStack) -> plannedSockets
                else -> -1
            }
        } else {
            -1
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
            rarityText = rarityText,
            affixRows = affixRows,
            gems = gemStacks,
            gemCompatible = gemCompatible,
            gemCounts = gemCounts,
            socketCount = socketCount,
            socketUsed = socketUsed,
            socketMaterial = socketMaterial,
            socketedGems = socketedGems,
            downgradeSockets = downgradeSockets,
            rarityTargetName = rarityTargetName,
            rarityBroken = rarityBroken,
            rarityCandidates = rarityCandidates,
            rarityMaterialCost = rarityMaterialCost,
            rarityRequireSigil = rarityRequireSigil,
            rarityCanUpgrade = rarityCanUpgrade,
            rarityDowngrade = rarityDowngrade,
            rarityClear = rarityClear,
            rarityKeep = rarityTarget == rarityCurrentOrdinal,
            rarityCurrentOrdinal = rarityCurrentOrdinal,
            affixLimit = affixLimit,
            rarityOptions = rarityOptions,
            raritySelectedIndex = raritySelectedIndex,
            plannedAdds = if (hasAffix) emptyList() else plannedAffixes.map { it.id },
            plannedSockets = if (hasAffix) 0 else this.plannedSockets,
            presets = MergePresetStore.all().map { it.name },
            presetSelected = presetSelected,
            rarityPicks = HashMap(rarityPicks),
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

            is EnchantMergeAction.AffixSet -> {
                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val slot = widget.inputSlot()
                val stack = context.menu.slots.getOrNull(slot)?.item ?: return
                if (stack.isEmpty) return
                PacketHandler.sendToServer(SubmitAffixSetPacket(stack.copyWithCount(1), action.id, action.percent))
            }

            is EnchantMergeAction.AffixUp -> {
                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val slot = widget.inputSlot()
                val stack = context.menu.slots.getOrNull(slot)?.item ?: return
                if (stack.isEmpty) return
                PacketHandler.sendToServer(SubmitAffixLevelPacket(stack.copyWithCount(1), action.id))
            }

            is EnchantMergeAction.SocketGem -> {
                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val slot = widget.inputSlot()
                val stack = context.menu.slots.getOrNull(slot)?.item ?: return
                if (stack.isEmpty) return
                PacketHandler.sendToServer(SubmitGemSocketPacket(stack.copyWithCount(1), action.gem.copyWithCount(1)))
            }

            is EnchantMergeAction.RaritySelect -> {
                val ordered = RarityRegistry.INSTANCE.orderedRarities
                if (action.ordinal == -1 || action.ordinal in 0 until ordered.size) {
                    rarityTarget = action.ordinal
                    if (action.ordinal >= 0) {
                        // 先向服务端要一个掷骰种子：预览与服务端结果保持一致
                        EnchantMergeClientState.clearRollSeed()
                        PacketHandler.sendToServer(RequestRarityRollPacket(action.ordinal))
                        ensurePlanned(context)
                    } else {
                        EnchantMergeClientState.clearRollSeed()
                    }
                }
            }

            is EnchantMergeAction.PlannedRandomize -> {
                val pool = lastCandidates.filter { it.typeOrdinal == action.typeOrdinal }
                if (pool.isNotEmpty()) {
                    rarityPicks[action.id] = pool.random().id
                }
            }

            is EnchantMergeAction.PlannedAddAffix -> {
                if (plannedAffixes.none { it.id == action.id }) {
                    plannedAffixes = plannedAffixes + PlannedAffix(action.id, action.typeOrdinal)
                }
            }

            is EnchantMergeAction.RarityPick -> {
                rarityPicks[action.broken] = action.replacement
            }

            EnchantMergeAction.RarityUpgrade -> {                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val slot = widget.inputSlot()
                val stack = context.menu.slots.getOrNull(slot)?.item ?: return
                if (stack.isEmpty) return
                // 选「无」：发 -1，服务端清除稀有度与词缀
                if (rarityTarget < 0) {
                    PacketHandler.sendToServer(
                        SubmitRarityUpgradePacket(
                            stack.copyWithCount(1),
                            -1,
                            emptyMap(),
                            emptyList(),
                        )
                    )
                    return
                }
                val ordered = RarityRegistry.INSTANCE.orderedRarities
                val target = ordered.getOrNull(rarityTarget)?.takeIf { it.isBound }?.get() ?: return
                // 补齐默认替换：没选过的失效词缀取同类型第一个候选；一条都补不上就拒绝
                val picks = LinkedHashMap<ResourceLocation, ResourceLocation>()
                var missing = false
                for (row in lastBroken) {
                    val replacement = rarityPicks[row.id]
                        ?: lastCandidates.firstOrNull { it.typeOrdinal == row.typeOrdinal }?.id
                    if (replacement != null) picks[row.id] = replacement else missing = true
                }
                if (missing) {
                    chat(tr("beyond_integration.page.enchant_merge.rarity_no_replacement"))
                    return
                }
                PacketHandler.sendToServer(
                    SubmitRarityUpgradePacket(
                        stack.copyWithCount(1),
                        target.ordinal(),
                        picks,
                        emptyList(),
                    )
                )
            }

            is EnchantMergeAction.SubmitApoth -> {
                val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
                val stack = context.menu.slots.getOrNull(widget.inputSlot())?.item ?: return
                if (stack.isEmpty) return
                // 只有「升级」才需要补齐失效词缀的替换；降级由服务端直接移除，不传 picks
                val cur = AffixHelper.getRarity(stack)
                val curOrd = if (cur.isBound) cur.get().ordinal() else -1
                val downgrade = action.rarityOrdinal >= 0 && action.rarityOrdinal < curOrd
                val picks = LinkedHashMap<ResourceLocation, ResourceLocation>()
                if (action.rarityOrdinal >= 0 && !downgrade) {
                    var missing = false
                    for (row in lastBroken) {
                        val replacement = rarityPicks[row.id]
                            ?: lastCandidates.firstOrNull { it.typeOrdinal == row.typeOrdinal }?.id
                        if (replacement != null) picks[row.id] = replacement else missing = true
                    }
                    if (missing) {
                        chat(tr("beyond_integration.page.enchant_merge.rarity_no_replacement"))
                        return
                    }
                }
                PacketHandler.sendToServer(
                    SubmitApothBatchPacket(
                        stack.copyWithCount(1),
                        widget.inputSlot(),
                        action.rarityOrdinal,
                        picks,
                        action.affixes,
                        action.gems,
                        if (AffixHelper.hasAffixes(stack)) emptyList() else plannedAffixes.map { it.id },
                        if (AffixHelper.hasAffixes(stack)) 0 else plannedSockets,
                        EnchantMergeClientState.rollSeed(action.rarityOrdinal) ?: 0L,
                        action.addSockets,
                    )
                )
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

            is EnchantMergeAction.PresetSave -> savePreset(action.name)
            is EnchantMergeAction.PresetApply -> applyPreset(action.name)
            is EnchantMergeAction.PresetDelete -> deletePreset(action.name)
            EnchantMergeAction.PresetExport -> exportPresets()
            EnchantMergeAction.PresetImport -> importPresets()
        }
    }

    /** 当前装备的稀有度序号；没有词缀时 -1。 */
    private fun currentOrdinal(context: StorageSidePanelContext): Int {
        val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return -1
        val stack = context.menu.slots.getOrNull(widget.inputSlot())?.item ?: return -1
        if (stack.isEmpty || !AffixHelper.hasAffixes(stack)) return -1
        val cur = AffixHelper.getRarity(stack)
        return if (cur.isBound) cur.get().ordinal() else -1
    }

    /** 目标稀有度的词缀规则条数（不含镶孔/耐久），与服务端 `AffixUpgradeService.affixRuleCount` 一致。 */
    private fun affixRuleCount(target: LootRarity): Int =
        target.rules.count { it.type != AffixType.SOCKET && it.type != AffixType.DURABILITY }

    /** 按稀有度 socket 规则掷骰（与服务端 `AffixUpgradeService.rollSockets` 同一套规则）。 */
    private fun rollSockets(target: LootRarity, random: RandomSource): Int {
        var rolled = 0
        for (rule in target.rules) {
            if (rule.type == AffixType.SOCKET && random.nextFloat() <= rule.chance) {
                rolled++
            }
        }
        return rolled
    }

    /**
     * 选档时按稀有度规则预估：
     * <ul>
     *   <li>镶孔数：每次都重新掷骰（降级时用来标出会被摘除的宝石）</li>
     *   <li>计划词缀：只对普通物品生成一次，之后换档复用</li>
     * </ul>
     */
    private fun ensurePlanned(context: StorageSidePanelContext) {
        val widget = context.menu.widget(EnchantMergeWidget::class.java) ?: return
        val stack = context.menu.slots.getOrNull(widget.inputSlot())?.item ?: return
        if (stack.isEmpty) return
        val ordered = RarityRegistry.INSTANCE.orderedRarities
        val target = ordered.getOrNull(rarityTarget)?.takeIf { it.isBound }?.get() ?: return
        val rand = RandomSource.create()
        val sockets = MutableInt(0)
        val chosen = LinkedHashSet<DynamicHolder<out Affix>>()
        // 把「计划」里已有的词缀先放进集合：rule 只会补新词缀，保证换档时复用已生成的、并补足新档位
        for (planned in plannedAffixes) {
            val holder = AffixRegistry.INSTANCE.holder<Affix>(planned.id)
            if (holder.isBound) chosen.add(holder)
        }
        for (rule in target.rules) {
            rule.execute(stack, target, chosen, sockets, rand)
        }
        plannedSockets = sockets.value
        plannedSocketsFor = stack.copyWithCount(1)
        if (!AffixHelper.hasAffixes(stack)) {
            plannedAffixes = chosen.map { PlannedAffix(it.id, it.get().type.ordinal) }
            plannedFor = stack.copyWithCount(1)
        }
    }

    /** 宝石的类型（gem id）；无效宝石返回 null。 */
    private fun gemKey(stack: ItemStack): ResourceLocation? {
        val holder = GemItem.getGem(stack)
        return if (holder.isBound) holder.id else null
    }

    /** 宝石的品质（完整度）；无效宝石返回 null。 */
    private fun gemRarity(stack: ItemStack): LootRarity? {
        val holder = AffixHelper.getRarity(stack)
        return if (holder.isBound) holder.get() else null
    }

    /** 宝石基础名（不含品质前缀）：`item.apotheosis.gem.<id>`，缺翻译时用注册名。 */
    private fun gemBaseName(id: ResourceLocation): String {
        val key = "item.apotheosis.gem.$id"
        val name = tr(key)
        return if (name == key) id.path else name
    }

    /** 宝石完整度的显示名（`item.apotheosis.gem.<品质>` 去掉 %s，如「碎裂的 / 无瑕的」）。 */
    private fun gemQualityName(rarity: LootRarity): String {
        val rarityKey = RarityRegistry.INSTANCE.getKey(rarity)
        val key = "item.apotheosis.gem.$rarityKey"
        val name = tr(key, "")
        return if (name.isBlank() || name == key) tr("rarity.$rarityKey") else name
    }

    /** 宝石标签：物品名 + 品质（完整度），同名不同品质的宝石能区分开。 */
    private fun gemLabel(gem: ItemStack): String {
        val inst = GemInstance.unsocketed(gem)
        if (!inst.isValidUnsocketed) return gem.hoverName.string
        val key = RarityRegistry.INSTANCE.getKey(inst.rarity.get())
        return "${gem.hoverName.string}（${tr("rarity.$key")}）"
    }

    /** 词缀的本地化名字（Apotheosis 的 `affix.<id>` 翻译键；缺省回退英文，再不行用注册名）。 */
    private fun affixName(id: ResourceLocation): String {
        val key = "affix.$id"
        val translated = Component.translatable(key).string
        if (translated != key) return translated
        val holder = AffixRegistry.INSTANCE.holder<Affix>(id)
        if (holder.isBound) {
            runCatching { holder.get().getName(true).string }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() && it != key }
                ?.let { return it }
        }
        return id.path
    }

    /** 把「当前勾选的附魔 + 选中的目标稀有度」保存成方案。 */
    private fun savePreset(rawName: String) {
        val name = rawName.ifBlank {
            tr("beyond_integration.page.enchant_merge.preset_default", MergePresetStore.all().size + 1)
        }
        val entries = ArrayList<PresetEntry>()
        for ((enchId, level) in chosen) {
            if (level <= 0) continue
            val ench = BuiltInRegistries.ENCHANTMENT.byId(enchId) ?: continue
            val id = BuiltInRegistries.ENCHANTMENT.getKey(ench) ?: continue
            entries.add(PresetEntry(EntryKind.ENCHANT, id, level))
        }
        val ordered = RarityRegistry.INSTANCE.orderedRarities
        val rarity = ordered.getOrNull(rarityTarget)?.takeIf { it.isBound }
            ?.let { RarityRegistry.INSTANCE.getKey(it.get()).toString() }
            ?: MergePreset.RARITY_NONE
        MergePresetStore.put(MergePreset(name, entries, rarity))
        presetSelected = name
        chat(tr("beyond_integration.page.enchant_merge.preset_saved", name, entries.size))
    }

    /** 套用方案：附魔条目写进勾选表，稀有度条目设为目标下标。 */
    private fun applyPreset(name: String) {
        val preset = MergePresetStore.byName(name) ?: return
        chosen.clear()
        sliderLevels.clear()
        for (entry in preset.entries) {
            if (entry.kind != EntryKind.ENCHANT) continue
            val ench = BuiltInRegistries.ENCHANTMENT.get(entry.id) ?: continue
            val enchId = BuiltInRegistries.ENCHANTMENT.getId(ench)
            val level = entry.level.coerceAtLeast(0)
            chosen[enchId] = level
            sliderLevels[enchId] = level
        }
        if (preset.hasRarity()) {
            val key = ResourceLocation.tryParse(preset.rarity)
            val ordered = RarityRegistry.INSTANCE.orderedRarities
            val index = ordered.indexOfFirst {
                it.isBound && RarityRegistry.INSTANCE.getKey(it.get()) == key
            }
            if (index >= 0) rarityTarget = index
        }
        presetSelected = preset.name
        chat(tr("beyond_integration.page.enchant_merge.preset_applied", preset.name))
    }

    private fun deletePreset(name: String) {
        if (name.isNotEmpty() && MergePresetStore.remove(name)) {
            if (presetSelected == name) presetSelected = ""
            chat(tr("beyond_integration.page.enchant_merge.preset_deleted", name))
        }
    }

    private fun presetsDir() = FMLPaths.CONFIGDIR.get().resolve("beyond_integration")

    private fun exportPresets() {
        val out = presetsDir().resolve("merge_presets_export.json")
        val ok = MergePresetStore.exportTo(out)
        chat(
            tr(
                if (ok) "beyond_integration.page.enchant_merge.preset_exported"
                else "beyond_integration.page.enchant_merge.preset_failed",
                out.toString(),
            )
        )
    }

    private fun importPresets() {
        val input = presetsDir().resolve("merge_presets_export.json")
        if (!input.toFile().isFile) {
            chat(tr("beyond_integration.page.enchant_merge.preset_missing", input.toString()))
            return
        }
        val count = MergePresetStore.importFrom(input)
        if (count >= 0) {
            chat(tr("beyond_integration.page.enchant_merge.preset_imported", count))
        } else {
            chat(tr("beyond_integration.page.enchant_merge.preset_failed", input.toString()))
        }
    }

    private fun chat(text: String) {
        Minecraft.getInstance().player?.displayClientMessage(Component.literal(text), false)
    }

    @Composable
    override fun ColumnScope.Content(context: StorageSidePanelContext, scope: StorageSidePanelScope) {
        // 宝石候选：展开时全量检查一次，之后由 rememberNetworkGems 按库存增量实时刷新
        val networkGems by rememberNetworkGems(context, scope.shown)
        val state by gameState { readState(context, networkGems) }
        val colors = Bd.colors
        val enabled = scope.shown
        var page by remember { mutableStateOf(0) }
        // 0 = 原版（附魔合并），1 = 神化（稀有度/词缀/宝石）
        var mode by remember { mutableStateOf(0) }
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

        // ── 模式切换：原版 / 神化 ──
        Row(verticalAlignment = Alignment.CenterVertically) {
            BdChip(
                onClick = { mode = 0 },
                enabled = enabled,
            ) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.mode.vanilla"),
                    color = if (mode == 0) colors[BdColors.online] else colors[BdColors.text],
                    style = Bd.caption,
                )
            }
            Spacer(Modifier.width(2.dp))
            BdChip(
                onClick = { mode = 1 },
                enabled = enabled,
            ) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.mode.apoth"),
                    color = if (mode == 1) colors[BdColors.online] else colors[BdColors.text],
                    style = Bd.caption,
                )
            }
        }
        if (mode == 1) {
            Spacer(Modifier.height(2.dp))
            // 词缀强度与宝石在这里只是"计划"，点底部「合并」才提交
            var affixPercents by remember(state.affixRows) {
                mutableStateOf<Map<ResourceLocation, Int>>(emptyMap())
            }
            // 待镶宝石（一次合并可以镶多颗）
            var pendingGems by remember(state.gems) { mutableStateOf<List<ItemStack>>(emptyList()) }
            // 计划添加的宝石位数量（点「添加宝石位」递增，合并时按配方扣材料 +1 孔）
            var pendingSocketAdds by remember { mutableStateOf(0) }
            // 当前展开候选列表的词缀（点击词缀行才展开，避免一屏全是下拉框）
            var expandedAffix by remember { mutableStateOf<ResourceLocation?>(null) }
            // ── 稀有度：保持 / 无 / 各档位，选好等合并 ──
            BdSectionLabel(tr("beyond_integration.page.enchant_merge.rarity"))
            if (state.rarityOptions.isEmpty()) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.no_affix"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else {
                BdSegmented(
                    options = state.rarityOptions.map { it.name },
                    selected = state.raritySelectedIndex.coerceIn(0, state.rarityOptions.size - 1),
                    onSelect = { idx ->
                        state.rarityOptions.getOrNull(idx)?.let { option ->
                            scope.gameThread.post {
                                handle(context, EnchantMergeAction.RaritySelect(option.ordinal))
                            }
                        }
                    },
                    enabled = enabled,
                    fill = true,
                )
            }
            if (state.rarityText.isNotEmpty()) {
                OreText(state.rarityText, color = colors[BdColors.faint], style = Bd.caption, maxLines = 1)
            }
            if (state.rarityBroken.isNotEmpty() && state.rarityDowngrade) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.rarity_removed_on_downgrade"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            }
            Spacer(Modifier.height(2.dp))
            BdSectionLabel(
                if (state.affixLimit >= 0) {
                    tr(
                        "beyond_integration.page.enchant_merge.affixes_count",
                        state.affixRows.size,
                        state.affixLimit,
                    )
                } else {
                    tr("beyond_integration.page.enchant_merge.affixes")
                }
            )
            if (state.affixLimit >= 0 && state.affixRows.size > state.affixLimit) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.affixes_over_limit", state.affixLimit),
                    color = colors[BdColors.danger],
                    style = Bd.caption,
                )
            }
            if (state.affixRows.isEmpty()) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.no_affix"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else {
                // 失效词缀默认取同类型的第一个候选
                LaunchedEffect(state.rarityBroken, state.rarityCandidates) {
                    for (row in state.rarityBroken) {
                        if (rarityPicks[row.id] == null) {
                            state.rarityCandidates
                                .firstOrNull { it.typeOrdinal == row.typeOrdinal }
                                ?.let { rarityPicks[row.id] = it.id }
                        }
                    }
                }
                // 每条词缀一行：名称 + 强度 + 滑条；点击失效词缀才展开替换候选
                for (row in state.affixRows) {
                    val broken = state.rarityBroken.firstOrNull { it.id == row.id }
                    val level = affixPercents[row.id] ?: row.percent
                    val expanded = expandedAffix == row.id
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = enabled && broken != null && !state.rarityDowngrade) {
                                    expandedAffix = if (expanded) null else row.id
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OreText(
                                row.name,
                                modifier = Modifier.weight(1f),
                                color = if (broken != null) colors[BdColors.danger] else colors[BdColors.text],
                                style = Bd.caption,
                                maxLines = 1,
                            )
                            OreText(
                                "$level%",
                                color = if (broken != null) colors[BdColors.danger] else colors[BdColors.text],
                                style = Bd.caption,
                            )
                            if (broken != null && !state.rarityDowngrade) {
                                OreText(
                                    if (expanded) "▴" else "▾",
                                    color = colors[BdColors.danger],
                                    style = Bd.caption,
                                )
                            }
                        }
                        BdSegmented(
                            options = AFFIX_LEVEL_OPTIONS,
                            selected = (level / 25f).roundToInt().coerceIn(0, AFFIX_LEVEL_OPTIONS.size - 1),
                            onSelect = { idx ->
                                affixPercents = affixPercents + (row.id to idx * 25)
                            },
                            enabled = enabled && broken == null,
                            fill = true,
                        )
                        if (broken != null) {
                            if (state.rarityDowngrade) {
                                OreText(
                                    tr("beyond_integration.page.enchant_merge.rarity_removed_on_downgrade"),
                                    color = colors[BdColors.faint],
                                    style = Bd.caption,
                                )
                            } else if (expanded) {
                                val options = state.rarityCandidates.filter { it.typeOrdinal == broken.typeOrdinal }
                                if (options.isEmpty()) {
                                    OreText(
                                        tr("beyond_integration.page.enchant_merge.rarity_no_candidate"),
                                        color = colors[BdColors.faint],
                                        style = Bd.caption,
                                    )
                                } else {
                                    val selectedIndex = options.indexOfFirst { it.id == state.rarityPicks[row.id] }
                                        .coerceAtLeast(0)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) {
                                            BdDropdown(
                                                options = options.map { it.name },
                                                selected = selectedIndex,
                                                enabled = enabled,
                                                onSelect = { idx ->
                                                    options.getOrNull(idx)?.let { picked ->
                                                        scope.gameThread.post {
                                                            handle(context, EnchantMergeAction.RarityPick(row.id, picked.id))
                                                        }
                                                        expandedAffix = null
                                                    }
                                                },
                                            )
                                        }
                                        Spacer(Modifier.width(2.dp))
                                        BdGlyphButton(
                                            BdIcons.Refresh,
                                            tr("beyond_integration.page.enchant_merge.random"),
                                            {
                                                if (enabled) scope.gameThread.post {
                                                    handle(
                                                        context,
                                                        EnchantMergeAction.PlannedRandomize(row.id, broken.typeOrdinal),
                                                    )
                                                }
                                            },
                                            size = 10.dp,
                                            enabled = enabled,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                    }
                }
                // 普通物品赋稀有度：允许手动把候选词缀加进「计划」
                if (state.rarityCurrentOrdinal < 0 && state.plannedAdds.isNotEmpty()) {
                    var addingAffix by remember { mutableStateOf(false) }
                    var addIdx by remember(state.rarityCandidates) { mutableStateOf(0) }
                    val addOptions = state.rarityCandidates.filter { c ->
                        state.affixRows.none { it.id == c.id }
                    }
                    val canAddAffix = state.affixLimit < 0 || state.affixRows.size < state.affixLimit
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        BdChip(
                            onClick = { addingAffix = !addingAffix },
                            enabled = enabled && addOptions.isNotEmpty() && canAddAffix,
                        ) {
                            OreText(
                                tr("beyond_integration.page.enchant_merge.affix_add"),
                                color = colors[BdColors.text],
                                style = Bd.caption,
                            )
                        }
                    }
                    if (addingAffix && addOptions.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                BdDropdown(
                                    options = addOptions.map { it.name },
                                    selected = addIdx.coerceIn(0, addOptions.size - 1),
                                    enabled = enabled,
                                    onSelect = { addIdx = it },
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            BdGlyphButton(
                                BdIcons.Plus,
                                tr("beyond_integration.page.enchant_merge.affix_add"),
                                {
                                    if (enabled) {
                                        addOptions.getOrNull(addIdx.coerceIn(0, addOptions.size - 1))
                                            ?.let { picked ->
                                                scope.gameThread.post {
                                                    handle(
                                                        context,
                                                        EnchantMergeAction.PlannedAddAffix(picked.id, picked.typeOrdinal),
                                                    )
                                                }
                                                addingAffix = false
                                            }
                                    }
                                },
                                size = 10.dp,
                                enabled = enabled,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            BdSectionLabel(
                tr(
                    "beyond_integration.page.enchant_merge.gems_slots",
                    state.socketUsed,
                    state.socketCount,
                )
            )
            if (state.downgradeSockets >= 0) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.gems_downgrade_preview", state.downgradeSockets),
                    color = colors[BdColors.danger],
                    style = Bd.caption,
                )
            }
            // 逐个槽位展开：已镶显示名字，空槽显示「空镶孔」，降级超出预计孔数的标红
            for (i in 0 until state.socketCount) {
                val gem = state.socketedGems.getOrNull(i)
                val willRemove = state.downgradeSockets >= 0 && i >= state.downgradeSockets
                OreText(
                    when {
                        gem == null -> tr("beyond_integration.page.enchant_merge.empty_socket")
                        willRemove -> tr("beyond_integration.page.enchant_merge.gems_will_remove", gem.hoverName.string)
                        else -> "• ${gem.hoverName.string}"
                    },
                    color = when {
                        willRemove -> colors[BdColors.danger]
                        gem == null -> colors[BdColors.faint]
                        else -> colors[BdColors.text]
                    },
                    style = Bd.caption,
                    maxLines = 1,
                )
            }
            // 还有可扩展的宝石位时，显示一行材料（图标 + 名称），点击写入计划（合并时 +1 孔）
            val socketMaterial = state.socketMaterial
            if (socketMaterial != null && state.slot >= 0) {
                val matIcon = remember(socketMaterial) { ItemIcon.snapshot(socketMaterial) }
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = enabled) {
                        if (enabled) pendingSocketAdds++
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinecraftItemIcon(matIcon, Modifier.size(10.dp))
                    Spacer(Modifier.width(2.dp))
                    OreText(
                        tr(
                            "beyond_integration.page.enchant_merge.socket_add_row",
                            socketMaterial.hoverName.string,
                        ),
                        modifier = Modifier.weight(1f),
                        color = colors[BdColors.text],
                        style = Bd.caption,
                        maxLines = 1,
                    )
                    if (pendingSocketAdds > 0) {
                        OreText(
                            "+$pendingSocketAdds",
                            color = colors[BdColors.online],
                            style = Bd.caption,
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    BdIcon(BdIcons.Plus, color = colors[BdColors.accent])
                }
            }
            // 普通物品赋稀有度后会有新镶孔：即使当前 0 孔也允许预选宝石
            val canPickGems = state.socketCount > state.socketUsed || state.plannedAdds.isNotEmpty()
            if (state.socketCount <= 0 && state.plannedAdds.isEmpty()) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.no_sockets"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else if (!canPickGems) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.sockets_full"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else if (state.gems.isEmpty()) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.no_gems"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else {
                // 只列出网络里能镶到当前装备的宝石（类别不匹配的在服务端也会被拒）
                val compatible = state.gems.filterIndexed { i, _ ->
                    state.gemCompatible.getOrElse(i) { false }
                }
                if (compatible.isEmpty()) {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.no_compatible_gems"),
                        color = colors[BdColors.faint],
                        style = Bd.caption,
                    )
                } else {
                    // 宝石类型用下拉选择，同一宝石的完整度用分段选择
                    val groups = compatible.groupBy { gemKey(it) }
                    val keys = groups.keys.filterNotNull().filter { (groups[it]?.size ?: 0) > 0 }
                    if (keys.isEmpty()) {
                        OreText(
                            tr("beyond_integration.page.enchant_merge.no_compatible_gems"),
                            color = colors[BdColors.faint],
                            style = Bd.caption,
                        )
                    } else {
                        var gemIdx by remember(keys) { mutableStateOf(0) }
                        var gemMenuOpen by remember { mutableStateOf(false) }
                        val key = keys[gemIdx.coerceIn(0, keys.size - 1)]
                        val list = groups[key].orEmpty()
                        val rarities = list.mapNotNull { gemRarity(it) }.distinct()
                            .sortedBy { it.ordinal() }
                        var rarityIdx by remember(list) { mutableStateOf(0) }
                        // 待镶列表：一次合并按顺序镶到空槽
                        if (pendingGems.isEmpty()) {
                            OreText(
                                tr("beyond_integration.page.enchant_merge.pending"),
                                color = colors[BdColors.faint],
                                style = Bd.caption,
                            )
                        } else {
                            for ((index, gem) in pendingGems.withIndex()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val icon = remember(gem) { ItemIcon.snapshot(gem) }
                                    MinecraftItemIcon(icon, Modifier.size(10.dp))
                                    Spacer(Modifier.width(3.dp))
                                    OreText(
                                        "${index + 1}. ${gem.hoverName.string}",
                                        modifier = Modifier.weight(1f),
                                        color = colors[BdColors.text],
                                        style = Bd.caption,
                                        maxLines = 1,
                                    )
                                    val stock = state.gemCounts[
                                        ItemStackKey(gem.copyWithCount(1))
                                    ] ?: 0L
                                    OreText(
                                        tr("beyond_integration.page.enchant_merge.gem_stock", stock),
                                        color = if (stock > 0) colors[BdColors.muted] else colors[BdColors.danger],
                                        style = Bd.caption,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    BdGlyphButton(
                                        BdIcons.Close,
                                        tr("beyond_integration.page.enchant_merge.gem_remove"),
                                        { if (enabled) pendingGems = pendingGems - gem },
                                        size = 9.dp,
                                        enabled = enabled,
                                    )
                                }
                            }
                        }
                        // 选择行：[图标] [完整度 ▾] [宝石 ▾] 当前库存: N [+]
                        val selectedRarity = rarities.getOrNull(
                            rarityIdx.coerceIn(0, (rarities.size - 1).coerceAtLeast(0))
                        )
                        val selectedGem = list.firstOrNull { gemRarity(it) == selectedRarity }
                            ?: list.firstOrNull()
                        val selectedStock = selectedGem
                            ?.let { state.gemCounts[ItemStackKey(it.copyWithCount(1))] } ?: 0L
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedGem != null) {
                                val icon = remember(selectedGem) { ItemIcon.snapshot(selectedGem) }
                                MinecraftItemIcon(icon, Modifier.size(10.dp))
                                Spacer(Modifier.width(2.dp))
                            }
                            if (rarities.isNotEmpty()) {
                                Box(Modifier.weight(1f)) {
                                    BdDropdown(
                                        options = rarities.map { gemQualityName(it) },
                                        selected = rarityIdx.coerceIn(0, rarities.size - 1),
                                        enabled = enabled,
                                        onSelect = { rarityIdx = it },
                                    )
                                }
                                Spacer(Modifier.width(2.dp))
                            }
                            Box(Modifier.weight(1.2f)) {
                                BdDropdown(
                                    options = keys.map { gemBaseName(it) },
                                    selected = gemIdx.coerceIn(0, keys.size - 1),
                                    enabled = enabled,
                                    onSelect = { gemIdx = it },
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            OreText(
                                tr("beyond_integration.page.enchant_merge.gem_stock", selectedStock),
                                color = if (selectedStock > 0) colors[BdColors.muted] else colors[BdColors.danger],
                                style = Bd.caption,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(2.dp))
                            BdGlyphButton(
                                BdIcons.Plus,
                                tr("beyond_integration.page.enchant_merge.gem_add"),
                                {
                                    if (enabled && selectedGem != null) {
                                        pendingGems = pendingGems + selectedGem
                                    }
                                },
                                size = 10.dp,
                                enabled = enabled && selectedGem != null,
                            )
                        }
                    }
                }
            }
            // ── 方案（preset）：保存当前勾选 + 目标稀有度，跨存档复用 ──
            Spacer(Modifier.height(2.dp))
            BdSectionLabel(tr("beyond_integration.page.enchant_merge.preset"))
            var presetName by remember { mutableStateOf(state.presetSelected) }
            LaunchedEffect(state.presetSelected) {
                if (state.presetSelected.isNotEmpty()) presetName = state.presetSelected
            }
            BdTextField(
                value = presetName,
                onValueChange = { presetName = it },
                placeholder = tr("beyond_integration.page.enchant_merge.preset_name"),
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.presets.isEmpty()) {
                OreText(
                    tr("beyond_integration.page.enchant_merge.preset_none"),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                )
            } else {
                var presetIdx by remember(state.presets) {
                    mutableStateOf(state.presets.indexOf(state.presetSelected).coerceAtLeast(0))
                }
                BdDropdown(
                    options = state.presets,
                    selected = presetIdx.coerceIn(0, state.presets.size - 1),
                    enabled = enabled,
                    onSelect = { idx ->
                        presetIdx = idx
                        state.presets.getOrNull(idx)?.let { picked ->
                            presetName = picked
                            scope.gameThread.post {
                                handle(context, EnchantMergeAction.PresetApply(picked))
                            }
                        }
                    },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BdChip(
                    onClick = {
                        if (enabled) {
                            scope.gameThread.post {
                                handle(context, EnchantMergeAction.PresetSave(presetName))
                            }
                        }
                    },
                    enabled = enabled,
                ) {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.preset_save"),
                        color = colors[BdColors.text],
                        style = Bd.caption,
                    )
                }
                Spacer(Modifier.width(2.dp))
                BdChip(
                    onClick = {
                        if (enabled && state.presetSelected.isNotEmpty()) {
                            scope.gameThread.post {
                                handle(context, EnchantMergeAction.PresetDelete(state.presetSelected))
                            }
                        }
                    },
                    enabled = enabled && state.presetSelected.isNotEmpty(),
                ) {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.preset_delete"),
                        color = colors[BdColors.danger],
                        style = Bd.caption,
                    )
                }
                Spacer(Modifier.weight(1f))
                BdGlyphButton(
                    BdIcons.ToStorage,
                    tr("beyond_integration.page.enchant_merge.preset_export"),
                    { if (enabled) scope.gameThread.post { handle(context, EnchantMergeAction.PresetExport) } },
                    size = 10.dp,
                    enabled = enabled,
                )
                BdGlyphButton(
                    BdIcons.ToInventory,
                    tr("beyond_integration.page.enchant_merge.preset_import"),
                    { if (enabled) scope.gameThread.post { handle(context, EnchantMergeAction.PresetImport) } },
                    size = 10.dp,
                    enabled = enabled,
                )
            }
            // ── 底部提交：词缀强度 / 宝石 / 稀有度都只是计划，点「合并」才执行 ──
            val pickedOrdinal = state.rarityOptions
                .getOrNull(state.raritySelectedIndex.coerceIn(0, (state.rarityOptions.size - 1).coerceAtLeast(0)))
                ?.ordinal ?: -1
            val rarityChanged = pickedOrdinal != state.rarityCurrentOrdinal
            val hasApothChange = rarityChanged ||
                affixPercents.isNotEmpty() || pendingGems.isNotEmpty() || pendingSocketAdds > 0
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OreText(
                    when {
                        state.rarityClear -> tr("beyond_integration.page.enchant_merge.rarity_clear_hint")
                        !rarityChanged -> tr("beyond_integration.page.enchant_merge.rarity_keep_hint")
                        state.rarityTargetName.isNotEmpty() -> state.rarityTargetName
                        else -> "-"
                    },
                    modifier = Modifier.weight(1f),
                    color = colors[BdColors.faint],
                    style = Bd.caption,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                BdChip(
                    onClick = {
                        if (enabled && hasApothChange) {
                            // 选中的就是当前档位（或普通物品的「无」）→ 让服务端保持稀有度
                            val effective = when {
                                pickedOrdinal == state.rarityCurrentOrdinal -> -2
                                pickedOrdinal == -1 && state.rarityCurrentOrdinal < 0 -> -2
                                else -> pickedOrdinal
                            }
                            scope.gameThread.post {
                                handle(
                                    context,
                                    EnchantMergeAction.SubmitApoth(
                                        effective,
                                        affixPercents,
                                        pendingGems,
                                        pendingSocketAdds,
                                    ),
                                )
                            }
                        }
                    },
                    enabled = enabled && hasApothChange && state.slot >= 0,
                ) {
                    OreText(
                        tr("beyond_integration.page.enchant_merge.action"),
                        color = if (state.rarityClear) colors[BdColors.danger] else colors[BdColors.text],
                        style = Bd.caption,
                    )
                }
            }
            return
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

    /** 工作台内的玩家预览已移除（不再渲染玩家模型）。 */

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
                // 中：玩家模型已移除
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
/** 宝石类型选择浮层里的一行：物品图标 + 名字，悬停/选中高亮。 */
@Composable
private fun GemMenuRow(icon: ItemIcon?, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Bd.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .height(15.dp)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .background(if (hovered) colors[BdColors.accentSoft] else Color.Transparent)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            MinecraftItemIcon(icon, Modifier.size(10.dp))
            Spacer(Modifier.width(3.dp))
        }
        OreText(
            label,
            color = if (hovered || selected) colors[BdColors.accentDeep] else colors[BdColors.text],
            style = Bd.caption,
            maxLines = 1,
        )
    }
}
