package com.solr98.beyondintegration.client.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wintercogs.beyonddimensions.api.ui.page.BdPage
import com.wintercogs.beyonddimensions.api.ui.page.BdPageContext
import com.wintercogs.beyonddimensions.api.ui.page.BdPageScope
import com.wintercogs.beyonddimensions.api.ui.page.BdPageSize
import com.wintercogs.beyonddimensions.client.ui.base.BdSlotGrid
import com.wintercogs.beyonddimensions.client.ui.base.SLOT_WINDOW_WIDTH
import com.wintercogs.beyonddimensions.client.ui.base.playerSlotIds
import com.wintercogs.beyonddimensions.client.ui.base.tr
import com.wintercogs.beyonddimensions.client.ui.kit.BdAmountPill
import com.wintercogs.beyonddimensions.client.ui.kit.BdChip
import com.wintercogs.beyonddimensions.client.ui.kit.BdChoiceSetting
import com.wintercogs.beyonddimensions.client.ui.kit.BdCycler
import com.wintercogs.beyonddimensions.client.ui.kit.BdDropdown
import com.wintercogs.beyonddimensions.client.ui.kit.BdGlyphButton
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcon
import com.wintercogs.beyonddimensions.client.ui.kit.BdIcons
import com.wintercogs.beyonddimensions.client.ui.kit.BdMenuRow
import com.wintercogs.beyonddimensions.client.ui.kit.BdNumberEditor
import com.wintercogs.beyonddimensions.client.ui.kit.BdPixelIcon
import com.wintercogs.beyonddimensions.client.ui.kit.BdPopover
import com.wintercogs.beyonddimensions.client.ui.kit.BdSearchField
import com.wintercogs.beyonddimensions.client.ui.kit.BdSectionDivider
import com.wintercogs.beyonddimensions.client.ui.kit.BdSectionLabel
import com.wintercogs.beyonddimensions.client.ui.kit.BdSegmented
import com.wintercogs.beyonddimensions.client.ui.kit.BdSettingRow
import com.wintercogs.beyonddimensions.client.ui.kit.BdTextField
import com.wintercogs.beyonddimensions.client.ui.kit.BdTextArea
import com.wintercogs.beyonddimensions.client.ui.kit.BdToggle
import com.wintercogs.beyonddimensions.client.ui.kit.BdTooltip
import com.wintercogs.beyonddimensions.client.ui.kit.SIDE_RAIL_WIDTH
import com.wintercogs.beyonddimensions.client.ui.kit.bdInset
import com.wintercogs.beyonddimensions.client.ui.kit.bdRaised
import com.wintercogs.beyonddimensions.client.ui.kit.bdSlotFrame
import com.wintercogs.beyonddimensions.client.ui.theme.Bd
import com.wintercogs.beyonddimensions.client.ui.theme.BdColors
import com.wintercogs.beyonddimensions.common.menu.BDBaseMenu
import com.wintercogs.beyonddimensions.common.menu.DimensionsNetMenu
import dev.compixel.ui.ore.display.OreText
import net.minecraft.network.chat.Component

/**
 * 「组件预览（调试）」页：把 BD 0.8.11 提供、BI 能直接用的界面元素各摆一份，
 * 用来确认外观、交互与可用性。挂到 BD 存储/终端界面（`DimensionsNetMenu`）。
 *
 * <p>只在客户端配置 `debug_ui_pages`（默认开）时注册；发布给玩家前把它关掉。
 * <p>不覆盖窗口级 / 需要宿主上下文的元素：`BdWindow`、`BdTabbedWindow`、`BdScreenFrame`、
 * `BdMachineSettings`、`BdScrollColumn`（BD 的页内已经自带滚动）——这些在对应界面里直接看即可。
 */
object ComponentGalleryPage : BdPage<DimensionsNetMenu> {

    /** 双倍槽宽，方便一行放下多个控件 */
    private const val PAGE_WIDTH = SLOT_WINDOW_WIDTH * 2 - SIDE_RAIL_WIDTH

    private const val ICON_COLUMNS = 6
    private const val COLOR_COLUMNS = 3

    override val icon: BdPixelIcon = BdPixelIcon(
        "..........",
        ".########.",
        ".#......#.",
        ".#.#..#.#.",
        ".#......#.",
        ".#.#..#.#.",
        ".#......#.",
        ".#..#...#.",
        ".########.",
        "..........",
    )

    override fun title(context: BdPageContext<DimensionsNetMenu>): Component =
        Component.translatable("beyond_integration.page.component_gallery.title")

    override fun size(context: BdPageContext<DimensionsNetMenu>): BdPageSize =
        BdPageSize.Content(maxWidth = PAGE_WIDTH)

    @Composable
    override fun ColumnScope.Content(context: BdPageContext<DimensionsNetMenu>, scope: BdPageScope) {
        val colors = Bd.colors
        val enabled = scope.shown
        var toggle by remember { mutableStateOf(true) }
        var chipActive by remember { mutableStateOf(false) }
        var segmented by remember { mutableIntStateOf(0) }
        var cycler by remember { mutableIntStateOf(0) }
        var dropdown by remember { mutableIntStateOf(0) }
        var number by remember { mutableIntStateOf(10) }
        var longNumber by remember { mutableLongStateOf(64L) }
        var text by remember { mutableStateOf("") }
        var search by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("") }
        var popoverOpen by remember { mutableStateOf(false) }

        Column(Modifier.width(PAGE_WIDTH.dp)) {
            OreText(
                tr("beyond_integration.page.component_gallery.hint"),
                color = colors[BdColors.faint],
                style = Bd.caption,
            )
            Spacer(Modifier.height(6.dp))

            // ── 文本 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.text"))
            Column {
                OreText("Bd.body：正文", color = colors[BdColors.text], style = Bd.body)
                OreText("Bd.title：标题", color = colors[BdColors.text], style = Bd.title)
                OreText("Bd.caption：说明", color = colors[BdColors.muted], style = Bd.caption)
                OreText("Bd.overline：分组小字", color = colors[BdColors.faint], style = Bd.overline)
                Row(verticalAlignment = Alignment.Bottom) {
                    OreText("Bd.amount：", color = colors[BdColors.muted], style = Bd.caption)
                    Box(Modifier.size(18.dp)) {
                        BdAmountPill("64", Modifier.align(Alignment.BottomEnd))
                    }
                    Spacer(Modifier.width(6.dp))
                    OreText(
                        tr("beyond_integration.page.component_gallery.text_colors"),
                        color = colors[BdColors.accentDeep],
                        style = Bd.caption,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // ── 按钮 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.buttons"))
            BdChoiceSetting("BdChip", tr("beyond_integration.page.component_gallery.chip_hint")) {
                Row {
                    BdChip(onClick = { chipActive = !chipActive }, active = chipActive, enabled = enabled) {
                        OreText("Chip", color = colors[BdColors.text], style = Bd.caption)
                    }
                    Spacer(Modifier.width(6.dp))
                    BdChip(onClick = {}, enabled = enabled) {
                        OreText(tr("beyond_integration.page.component_gallery.normal"), color = colors[BdColors.text], style = Bd.caption)
                    }
                    Spacer(Modifier.width(6.dp))
                    BdChip(onClick = {}, enabled = false) {
                        OreText(tr("beyond_integration.page.component_gallery.disabled"), color = colors[BdColors.text], style = Bd.caption)
                    }
                }
            }
            BdChoiceSetting("BdGlyphButton", tr("beyond_integration.page.component_gallery.glyph_hint")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BdGlyphButton(BdIcons.Settings, tr("beyond_integration.page.component_gallery.settings"), {}, enabled = enabled)
                    Spacer(Modifier.width(4.dp))
                    BdGlyphButton(BdIcons.Check, tr("beyond_integration.page.component_gallery.selected"), {}, selected = true, enabled = enabled)
                    Spacer(Modifier.width(4.dp))
                    BdGlyphButton(BdIcons.Close, tr("beyond_integration.page.component_gallery.off"), {}, enabled = false)
                    Spacer(Modifier.width(4.dp))
                    BdGlyphButton(BdIcons.Search, null, {}, size = 10.dp, enabled = enabled)
                    Spacer(Modifier.width(4.dp))
                    OreText("size = 10dp", color = colors[BdColors.faint], style = Bd.caption)
                }
            }
            BdChoiceSetting("BdSegmented", tr("beyond_integration.page.component_gallery.segmented_hint")) {
                BdSegmented(
                    listOf(
                        tr("beyond_integration.page.component_gallery.segment_a"),
                        tr("beyond_integration.page.component_gallery.segment_b"),
                        tr("beyond_integration.page.component_gallery.segment_c"),
                    ),
                    segmented,
                    { segmented = it },
                    enabled = enabled,
                )
            }
            Spacer(Modifier.height(8.dp))

            // ── 开关与选择 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.selects"))
            BdChoiceSetting("BdToggle", tr("beyond_integration.page.component_gallery.toggle_hint")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BdToggle(toggle, { toggle = it }, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    BdToggle(false, {}, enabled = false)
                }
            }
            BdChoiceSetting("BdCycler", tr("beyond_integration.page.component_gallery.cycler_hint")) {
                BdCycler(
                    listOf(
                        tr("beyond_integration.page.component_gallery.segment_a"),
                        tr("beyond_integration.page.component_gallery.segment_b"),
                        tr("beyond_integration.page.component_gallery.segment_c"),
                    ),
                    cycler,
                    enabled,
                    { cycler = it },
                )
            }
            BdChoiceSetting("BdDropdown", tr("beyond_integration.page.component_gallery.dropdown_hint")) {
                BdDropdown(listOf("A", "B", "C"), dropdown, enabled, { dropdown = it })
            }
            BdChoiceSetting("BdNumberEditor", tr("beyond_integration.page.component_gallery.number_hint")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BdNumberEditor(number, { number = it }, 0..100, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    OreText("Int = $number", color = colors[BdColors.text], style = Bd.caption)
                }
            }
            BdChoiceSetting("BdNumberEditor（Long）", tr("beyond_integration.page.component_gallery.number_long_hint")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BdNumberEditor(longNumber, { longNumber = it }, 0L..4096L, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    OreText("Long = $longNumber", color = colors[BdColors.text], style = Bd.caption)
                }
            }
            Spacer(Modifier.height(8.dp))

            // ── 输入 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.inputs"))
            BdChoiceSetting("BdTextField", tr("beyond_integration.page.component_gallery.text_field_hint")) {
                BdTextField(
                    text,
                    { text = it },
                    tr("beyond_integration.page.component_gallery.placeholder"),
                    Modifier.fillMaxWidth(),
                    icon = BdIcons.Pencil,
                )
            }
            BdChoiceSetting("BdSearchField", tr("beyond_integration.page.component_gallery.search_hint")) {
                BdSearchField(
                    search,
                    { search = it },
                    tr("beyond_integration.page.component_gallery.placeholder"),
                    Modifier.fillMaxWidth(),
                )
            }
            BdChoiceSetting("BdTextArea", tr("beyond_integration.page.component_gallery.text_area_hint")) {
                BdTextArea(
                    area,
                    { area = it },
                    tr("beyond_integration.page.component_gallery.placeholder"),
                    Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                )
            }
            Spacer(Modifier.height(8.dp))

            // ── 设置行与分组 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.rows"))
            BdSettingRow(
                title = "BdSettingRow",
                description = tr("beyond_integration.page.component_gallery.setting_hint"),
                titleHelp = tr("beyond_integration.page.component_gallery.setting_help"),
            ) {
                BdToggle(toggle, { toggle = it }, enabled = enabled)
            }
            BdSectionDivider()
            BdSectionLabel(
                tr("beyond_integration.page.component_gallery.section_label"),
                trailing = {
                    OreText(
                        tr("beyond_integration.page.component_gallery.trailing"),
                        color = colors[BdColors.faint],
                        style = Bd.caption,
                    )
                },
            )
            Spacer(Modifier.height(8.dp))

            // ── 浮层 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.overlays"))
            BdChoiceSetting("BdTooltip", tr("beyond_integration.page.component_gallery.tooltip_hint")) {
                Row {
                    BdTooltip(tr("beyond_integration.page.component_gallery.tooltip_text")) {
                        BdChip(onClick = {}, enabled = enabled) {
                            OreText(tr("beyond_integration.page.component_gallery.hover_me"), color = colors[BdColors.text], style = Bd.caption)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    BdTooltip(
                        tooltip = {
                            OreText(tr("beyond_integration.page.component_gallery.tooltip_custom_1"), color = colors[BdColors.text], style = Bd.caption)
                            OreText(tr("beyond_integration.page.component_gallery.tooltip_custom_2"), color = colors[BdColors.faint], style = Bd.caption)
                        },
                        beside = true,
                    ) {
                        BdChip(onClick = {}, enabled = enabled) {
                            OreText(tr("beyond_integration.page.component_gallery.tooltip_multi"), color = colors[BdColors.text], style = Bd.caption)
                        }
                    }
                }
            }
            BdChoiceSetting("BdPopover + BdMenuRow", tr("beyond_integration.page.component_gallery.popover_hint")) {
                Box {
                    BdChip(onClick = { popoverOpen = !popoverOpen }, enabled = enabled) {
                        OreText(tr("beyond_integration.page.component_gallery.popover_open"), color = colors[BdColors.text], style = Bd.caption)
                    }
                    if (popoverOpen) {
                        BdPopover({ popoverOpen = false }, alignStart = true) {
                            BdMenuRow(tr("beyond_integration.page.component_gallery.menu_a")) { popoverOpen = false }
                            BdMenuRow(tr("beyond_integration.page.component_gallery.menu_b"), selected = true) { popoverOpen = false }
                            BdMenuRow(tr("beyond_integration.page.component_gallery.menu_c")) { popoverOpen = false }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            // ── 骨架 Modifier ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.frames"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp, 20.dp).bdRaised(colors))
                Spacer(Modifier.width(6.dp))
                OreText("bdRaised", color = colors[BdColors.muted], style = Bd.caption)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.size(64.dp, 20.dp).bdInset(colors))
                Spacer(Modifier.width(6.dp))
                OreText("bdInset", color = colors[BdColors.muted], style = Bd.caption)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.bdSlotFrame(colors).padding(2.dp)) {
                    Box(Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                OreText("bdSlotFrame", color = colors[BdColors.muted], style = Bd.caption)
            }
            Spacer(Modifier.height(8.dp))

            // ── 槽位 ──
            val slots = scope.slots
            val baseMenu = context.menu as? BDBaseMenu
            if (slots != null && baseMenu != null) {
                BdSectionLabel("BdSlot / BdSlotGrid")
                Box(Modifier.bdSlotFrame(colors)) {
                    BdSlotGrid(slots, baseMenu.playerSlotIds().take(9), 9)
                }
                Spacer(Modifier.height(8.dp))
            }

            // ── 图标 ──
            BdSectionLabel(tr("beyond_integration.page.component_gallery.icons", ICONS.size))
            IconGrid(ICONS)
            Spacer(Modifier.height(8.dp))

            // ── 颜色 ──
            ColorSection()
            Spacer(Modifier.height(8.dp))
        }
    }

    /** 图标网格：每个图标下面写它的名字 */
    @Composable
    private fun IconGrid(icons: List<Pair<String, BdPixelIcon>>) {
        val colors = Bd.colors
        Column {
            icons.chunked(ICON_COLUMNS).forEach { row ->
                Row {
                    for ((name, icon) in row) {
                        Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                                BdIcon(icon, color = colors[BdColors.muted])
                            }
                            OreText(name, color = colors[BdColors.faint], style = Bd.caption, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
            }
        }
    }

    /** 颜色网格：色块 + 键名（跟随玩家当前配色） */
    @Composable
    private fun ColorSection() {
        val colors = Bd.colors
        val entries = listOf(
            "window" to colors[BdColors.window],
            "surface" to colors[BdColors.surface],
            "sunken" to colors[BdColors.sunken],
            "popover" to colors[BdColors.popover],
            "line" to colors[BdColors.line],
            "lineStrong" to colors[BdColors.lineStrong],
            "backdrop" to colors[BdColors.backdrop],
            "outline" to colors[BdColors.outline],
            "bevelLight" to colors[BdColors.bevelLight],
            "bevelDark" to colors[BdColors.bevelDark],
            "activeEdge" to colors[BdColors.activeEdge],
            "hoverEdge" to colors[BdColors.hoverEdge],
            "screen" to colors[BdColors.screen],
            "glow" to colors[BdColors.glow],
            "glowBright" to colors[BdColors.glowBright],
            "text" to colors[BdColors.text],
            "muted" to colors[BdColors.muted],
            "faint" to colors[BdColors.faint],
            "onAccent" to colors[BdColors.onAccent],
            "selection" to colors[BdColors.selection],
            "accent" to colors[BdColors.accent],
            "accentDeep" to colors[BdColors.accentDeep],
            "accentSoft" to colors[BdColors.accentSoft],
            "cyan" to colors[BdColors.cyan],
            "violet" to colors[BdColors.violet],
            "online" to colors[BdColors.online],
            "danger" to colors[BdColors.danger],
            "slot" to colors[BdColors.slot],
            "slotShadow" to colors[BdColors.slotShadow],
            "slotHighlight" to colors[BdColors.slotHighlight],
            "amount" to colors[BdColors.amount],
            "amountShadow" to colors[BdColors.amountShadow],
            "marker" to colors[BdColors.marker],
            "flameOuter" to colors[BdColors.flameOuter],
            "flameMiddle" to colors[BdColors.flameMiddle],
            "flameCore" to colors[BdColors.flameCore],
            "sideInput" to colors[BdColors.sideInput],
            "sideOutput" to colors[BdColors.sideOutput],
            "sideBoth" to colors[BdColors.sideBoth],
        )
        BdSectionLabel(tr("beyond_integration.page.component_gallery.colors", entries.size))
        Column {
            entries.chunked(COLOR_COLUMNS).forEach { row ->
                Row {
                    for ((name, color) in row) {
                        Row(Modifier.width(124.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(14.dp, 10.dp)
                                    .bdInset(colors, fill = color)
                            )
                            Spacer(Modifier.width(4.dp))
                            OreText(name, color = colors[BdColors.muted], style = Bd.caption, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }

    private val ICONS: List<Pair<String, BdPixelIcon>> = listOf(
        "Main" to BdIcons.Main,
        "Crafting" to BdIcons.Crafting,
        "Settings" to BdIcons.Settings,
        "Switch" to BdIcons.Switch,
        "Palette" to BdIcons.Palette,
        "Close" to BdIcons.Close,
        "Search" to BdIcons.Search,
        "Plus" to BdIcons.Plus,
        "Minus" to BdIcons.Minus,
        "Check" to BdIcons.Check,
        "Pencil" to BdIcons.Pencil,
        "Funnel" to BdIcons.Funnel,
        "Info" to BdIcons.Info,
        "Bars" to BdIcons.Bars,
        "ArrowUp" to BdIcons.ArrowUp,
        "ArrowDown" to BdIcons.ArrowDown,
        "ArrowRight" to BdIcons.ArrowRight,
        "ChevronLeft" to BdIcons.ChevronLeft,
        "ChevronRight" to BdIcons.ChevronRight,
        "ChevronDown" to BdIcons.ChevronDown,
        "Refresh" to BdIcons.Refresh,
        "ToStorage" to BdIcons.ToStorage,
        "ToInventory" to BdIcons.ToInventory,
    )
}
