package com.solr98.beyondintegration;

import com.mojang.logging.LogUtils;
import com.solr98.beyondintegration.modules.sw.SwAmmoPollingService;
import com.wintercogs.beyonddimensions.common.item.NetedItem;
import org.slf4j.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.solr98.beyondintegration.feature.ammo.common.NetworkAmmoData;

import com.solr98.beyondintegration.modules.sentry.SentryNetIdAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;

import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

/**
 * Beyond Integration 妯＄粍涓荤被锛團orge 1.20.1锛夈€?
 * 璐熻矗妯＄粍鍒濆鍖栵細娉ㄥ唽鑿滃崟銆侀€氱敤閰嶇疆銆佷簨浠舵€荤嚎鐩戝惉锛?
 * 浠ュ強鎸変緷璧栨ā缁勶紙tacz / superbwarfare / beyonddimensions锛夋潯浠舵敞鍐?
 * 鍚勫姛鑳藉鐞嗗櫒锛堢墿鍝侀粦鍚嶅崟銆佸脊鑽鎻愬彇銆丼W 寮硅嵂杞銆佽浇鍏风粦瀹氥€佸摠鎴掔偖缁戝畾绛夛級銆?
 */
// The value here should match an entry in the META-INF/mods.toml file
@Mod(BeyondIntegration.MODID)
public class BeyondIntegration {

    // Define mod id in a common place for everything to reference
    public static final String MODID = "beyond_integration";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();

    /** 妯＄粍鏋勯€犲櫒锛氭敞鍐?mod 鎬荤嚎浜嬩欢銆佽彍鍗曘€丗orge 浜嬩欢鎬荤嚎涓庨€氱敤閰嶇疆 */
    @SuppressWarnings("removal")
    public BeyondIntegration() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register menu types

        // Register recipe serializers (furnace terminal smelt-all)
        com.solr98.beyondintegration.init.ModRecipes.register(modEventBus);

        // Register menu types锛堝綋鍓嶄粎缃戠粶閫氶亾杩囨护鐣岄潰锛?
        com.solr98.beyondintegration.init.ModMenus.register(modEventBus);

        // 缃戠粶纾侀搧锛氬悜 BD 璁剧疆椤佃拷鍔犫€滄祦浣撹寖鍥粹€濊缃」锛堢墿鍝佽寖鍥存部鐢?BD 鍘熺敓 RANGE锛?
        com.solr98.beyondintegration.feature.magnet.MagnetMachineSettings.register(modEventBus);
        com.solr98.beyondintegration.feature.process.ProcessMachineSettings.register(modEventBus);

        // Register purified water fluids (dirty/slightly_dirty/acceptable/purified)
        com.solr98.beyondintegration.init.ModFluids.register(modEventBus);

        // Goety 浠紡宸ュ巶锛堢綉缁滅伒榄傛簮婵€娲讳华寮忥級锛氫粎 Goety 鍔犺浇鏃跺悜 goety:ritual_factory 娉ㄥ唽
        if (ModList.get().isLoaded("goety")) {
            com.solr98.beyondintegration.modules.goety.ModRitualFactories.RITUALS.register(modEventBus);
        }

        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);

        // Register common config (synced to client)
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CommandConfig.SERVER_SPEC);
        // Register client-only config (GUI preferences, e.g. TACZ smith table network mode)
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.CLIENT_SPEC);

        // Register Cloth Config screen (client-only)

        // 閰嶇疆鏂囦欢娉ㄩ噴缁熶竴锛氱洃鍚厤缃姞杞?閲嶈浇缂撳瓨 COMMON 閰嶇疆锛屽姞杞藉畬鎴愬悗鎸夐渶閲嶅啓
        modEventBus.addListener(this::onModConfigLoading);
        modEventBus.addListener(this::onModConfigReloading);
        modEventBus.addListener(this::onLoadComplete);
    }

    /** Goety 绫绘槸鍚﹀瓨鍦紙閬垮厤鐩存帴寮曠敤瀵艰嚧鐗堟湰涓嶅尮閰嶆椂 NoClassDefFoundError锛夈€?*/
    private static boolean goetyClassAvailable(String name) {
        try {
            Class.forName(name, false, BeyondIntegration.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** common 闃舵鍒濆鍖栵細鎸変緷璧栨潯浠舵敞鍐屽叏閮ㄥ姛鑳藉鐞嗗櫒涓庣綉缁滃寘 */
    private void commonSetup(final FMLCommonSetupEvent event) {
        // 娉ㄥ唽鍏呯數骞冲彴瀹炵幇锛堣兘閲?capability / 妯＄粍鍒ゅ畾 / 灞炴€у垽瀹氾級
        com.solr98.beyondintegration.core.energy.ChargePlatform.set(
                new com.solr98.beyondintegration.core.energy.ForgeChargePlatform());
        // 娉ㄥ唽缃戠粶鐏甸瓊鑳介噺閿紙蹇呴』鍦ㄤ换浣曠綉缁滃瓨鍌ㄥ弽搴忓垪鍖栦箣鍓嶏紝涓斿箓绛夛級
        com.solr98.beyondintegration.modules.goety.SoulKeyRegistration.register();
        // 瀛樺偍鐣岄潰宸ヤ綔鍙帮細缃戠粶闄勯瓟鍙帮紙绁炲寲瑙勫垯锛?
        // 缃戠粶闄勯瓟鍙帮紙绁炲寲瑙勫垯锛夛細鍙?workbench.apoth_enchant_table 寮€鍏虫帶鍒讹紱涓斾粎 Apotheosis 鍔犺浇鏃舵敞鍐?
        //锛堣彍鍗曢€昏緫寮曠敤 apoth 绫伙紝鏈绁炲寲鏃朵笉鑳藉姞杞借绫伙級
        if (CommandConfig.workbenchApothEnchantTable() && ModList.get().isLoaded("apotheosis")) {
            com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchTypes.register(
                    com.solr98.beyondintegration.feature.enchant.ApothEnchantTableWidget.ID,
                    com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchType.of(
                            menu -> new com.solr98.beyondintegration.feature.enchant.ApothEnchantTableWidget(menu, menu.storage)));
        }
        // 瀛樺偍鐣岄潰宸ヤ綔鍙帮細缃戠粶闄勯瓟鍙帮紙鏅€氳鍒欙紱鑿滃崟渚х被鍨?+ 瀹㈡埛绔 ClientSetup锛?
        // 鍙?workbench.enchant_table 寮€鍏虫帶鍒?
        if (CommandConfig.workbenchEnchantTable()) {
            com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchTypes.register(
                    com.solr98.beyondintegration.feature.enchant.EnchantTableWidget.ID,
                    com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchType.of(
                            menu -> new com.solr98.beyondintegration.feature.enchant.EnchantTableWidget(menu, menu.storage)));
        }
        // 瀛樺偍鐣岄潰閮ㄤ欢锛氶檮榄斿悎骞剁殑瑁呭妲斤紙鍙充晶闈㈡澘 EnchantMergeSidePanel 浣跨敤锛?
        // 鍙?workbench.enchant_merge 寮€鍏虫帶鍒讹紙鍚堝苟琛屼负鏈韩浠嶇敱 enchant_merge.enable 鎺у埗锛?
        if (CommandConfig.workbenchEnchantMerge()) {
            com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchTypes.register(
                    com.solr98.beyondintegration.feature.enchant.EnchantMergeWidget.ID,
                    com.wintercogs.beyonddimensions.api.menu.workbench.StorageWorkbenchType.of(
                            menu -> new com.solr98.beyondintegration.feature.enchant.EnchantMergeWidget(menu, menu.storage)));
        }
        // 娉ㄥ唽缃戠粶榄斿姏閿紙Iron's Spells 鑱斿姩锛涘悓鏍峰繀椤诲湪浠讳綍缃戠粶瀛樺偍鍙嶅簭鍒楀寲涔嬪墠锛屼笖骞傜瓑锛?
        com.solr98.beyondintegration.modules.irons.ManaKeyRegistration.register();
        // 缃戠粶鐙珛鍥炶摑鏀逛负 BD 缃戠粶 tick 浠诲姟锛圢etTickTasks锛?
        com.solr98.beyondintegration.modules.irons.ManaNetRegenTask.register();
        // 娉ㄥ唽缃戠粶濂充粏 P 鐐归敭锛圱LM 鑱斿姩锛涘悓鏍峰繀椤诲湪浠讳綍缃戠粶瀛樺偍鍙嶅簭鍒楀寲涔嬪墠锛屼笖骞傜瓑锛?
        // 娉ㄦ剰锛歅 鐐瑰姛鑳芥湭瀹屾垚锛屾湰娆″彂甯冪鐢紙琛屼负鍏ュ彛瑙佷笅鏂?maidPower*Handler 涓?AltarPowerConsumeMixin锛?
        // 宸插湪 mixins.json 绉婚櫎锛夛紱閿粛娉ㄥ唽浠ヤ繚璇佹棫瀛樻。涓凡瀛樺湪鐨?maid_power 鏁版嵁鑳藉弽搴忓垪鍖栥€?
        com.solr98.beyondintegration.modules.tlm.MaidPowerKeyRegistration.register();
        // 缃戠粶榄斿姏婧愶細鏂芥硶娑堣€楋紙浼樺厛鐜╁銆佺己鍙ｇ綉缁滐級+ 鍥炲娌夋穩锛堜粎 irons_spellbooks 鍔犺浇鏃舵敞鍐岋級
        if (ModList.get().isLoaded("irons_spellbooks")) {
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.irons.IronsManaHandler());
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.irons.ManaHudSyncHandler());
                LOGGER.info("Registered IronsManaHandler (Iron's Spells network mana source)");
        }
        // 缃戠粶鐏甸瓊婧愶細鍑绘潃娌夋穩鐩戝惉锛堜粎 Goety 鍔犺浇涓旀彁渚涘搴?API 鏃讹級
        if (ModList.get().isLoaded("goety")) {
            // Goety 鐗堟湰宸紓淇濇姢锛氭敞鍐屽墠鎸夆€滅被鏄惁瀛樺湪鈥濋棬鎺э紝閬垮厤 EventBus 鍙嶅皠鏂规硶绛惧悕鏃?
            // 鍥犵己澶辩殑 Goety 绫绘姏 NoClassDefFoundError锛屼娇鏈ā缁勮繘鍏?Forge broken state銆?
            if (goetyClassAvailable("com.Polarice3.Goety.common.events.spell.ChangeSoulEnergyEvent$Gain")) {
                MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.goety.SoulGainHandler());
            } else {
                LOGGER.warn("[BI] Goety ChangeSoulEnergyEvent$Gain not found; soul-gain sync disabled (Goety version mismatch?)");
            }
            if (goetyClassAvailable("com.Polarice3.Goety.utils.SEHelper")) {
                // HUD锛氳闃呬富缃戠粶瀛樺偍澧為噺锛屼粎鐏甸瓊鍙樺寲鏃跺閲忔帹閫侊紙鐢?SEUpdatePacketMixin 鎶婄綉缁滈瓊骞跺叆鍘熺増鏉★級
                MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.goety.SoulHudSyncHandler());
            } else {
                LOGGER.warn("[BI] Goety SEHelper not found; soul HUD sync disabled (Goety version mismatch?)");
            }
            // 鐏甸瓊婧愭縺娲讳华寮忕殑鏀跺熬鍔ㄧ敾璋冨害锛堝姩鐢荤粨鏉熷悗鎵嶆寮忔縺娲伙級
            MinecraftForge.EVENT_BUS.addListener(com.solr98.beyondintegration.modules.goety.SoulRitualAnimation::onServerTick);
        }
        registerItemBlacklistHandler();
        registerEnchantmentBookSeparator();
        registerBucketSeparator();
        registerAmmoBoxExtractHandler();
        registerSuperbAmmoInsertHandler();
        registerSwAmmoPollingService();
        // 閫氱敤瑁呭浣嶅厖鐢典笌缃戠粶鑽按鎶ょ鏀逛负 BD 缃戠粶 tick 浠诲姟锛圢etTickTasks锛?
        com.solr98.beyondintegration.modules.sw.EnergyChargeTask.register();
        com.solr98.beyondintegration.modules.apoth.PotionCharmTask.register();
        // 缃戠粶鑽按鎶ょ缂撳瓨娓呯悊锛堢綉缁滈攢姣?/ 鏈嶅姟鍣ㄥ仠姝級
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStoppingEvent stopEvent) ->
                com.solr98.beyondintegration.modules.apoth.NetworkPotionCharmHandler.clearCaches());
        MinecraftForge.EVENT_BUS.addListener(
                (com.wintercogs.beyonddimensions.api.event.dimensionnet.DimensionsNetEvent.Destroyed destroyedEvent) ->
                        com.solr98.beyondintegration.modules.apoth.NetworkPotionCharmHandler
                                .onNetDestroyed(destroyedEvent.getDestroyedId()));
        // 缁堢缁戝畾缁熶竴鍒嗗彂锛氭柟鍧?宸﹂敭锛堝摠鎴掔偖绛夛級銆佸疄浣?鍙抽敭锛坰bw 杞藉叿绛夛級
        com.solr98.beyondintegration.feature.terminal.TerminalBindingHub.registerBlock(
                new com.solr98.beyondintegration.modules.sentry.SentryBindTarget());
        if (ModList.get().isLoaded("superbwarfare")) {
            com.solr98.beyondintegration.feature.terminal.TerminalBindingHub.registerEntity(
                    new com.solr98.beyondintegration.modules.sw.VehicleBindTarget());
        }
        MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.feature.totem.AutoTotemHandler());
        MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.feature.totem.TotemBurstTicker());
        // setHealth 澶嶆椿瀹炵幇锛堜簨浠剁増 + Mixin 鐗堬級锛氶厤缃叧闂椂涓嶆敞鍐屽鐞嗗櫒锛堢被涓嶅姞杞斤紝闆朵簨浠跺紑閿€锛?
        if (CommandConfig.reviveEventEnabled() || CommandConfig.reviveMixinEnabled()) {
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.feature.revive.ReviveFingerprintHandler());
            LOGGER.info("Registered ReviveFingerprintHandler");
        }
        if (CommandConfig.reviveEventEnabled()) {
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.feature.revive.SetHealthReviveHandler());
            LOGGER.info("Registered SetHealthReviveHandler (event)");
        }
        if (ModList.get().isLoaded("touhou_little_maid")) {
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tlm.MaidAutoTotemHandler());
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tlm.MaidEnergyChargeHandler());
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tlm.MaidPotionCharmHandler());
            // 濂充粏 P 鐐癸細鎷惧彇鍏ョ綉 + 鐜╁ P 鐐圭綉缁滃洖濉?
            // 鍔熻兘鏈畬鎴愶紝鏈鍙戝竷绂佺敤锛堢キ鍧涙秷鑰楁墸缃戠粶瑙?AltarPowerConsumeMixin锛屽凡浠?mixins.json 绉婚櫎锛?
            // MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tlm.MaidPowerPickupHandler());
            // MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tlm.MaidPowerRefillHandler());
            LOGGER.info("Registered MaidAutoTotemHandler");
        }
        com.solr98.beyondintegration.network.PacketHandler.register();

        // 鎵撳紑 BD 鑿滃崟鏃惰ˉ涓€娆?dataSlot 鍏ㄩ噺鎺ㄩ€併€?
        // vanilla 鐨?ServerPlayer.initMenu 鍙寕鐩戝惉鍣?鍚屾鍣紝涓嶈皟 sendAllDataToRemote()锛?
        // 鑰?synchronizeDataSlotToRemote 鍙帹銆岀浉瀵?remoteDataSlots锛堝垵濮嬪叏 0锛夊彂鐢熷彉鍖栥€嶇殑鍊硷紝
        // 鎵€浠ョ晫闈㈢殑鍒濆鑷畾涔夋暟鎹紙闄勯瓟鍙板睘鎬?涓婇檺绛夛級鍦ㄦ墦寮€鏃跺埌涓嶄簡瀹㈡埛绔€?
        MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerContainerEvent.Open e) -> {
                    if (e.getContainer() instanceof com.wintercogs.beyonddimensions.common.menu.BDBaseMenu) {
                        e.getContainer().sendAllDataToRemote();
                    }
                });
        registerTaczTrackerDrain();
        registerSubscriptionHubCleanup();
    }

    /** 缂撳瓨鐨?COMMON 閰嶇疆瀵硅薄锛堜緵鍔犺浇瀹屾垚鍚庣粺涓€娉ㄩ噴浣跨敤锛夈€?*/
    private net.minecraftforge.fml.config.ModConfig commonConfig;
    /** 缂撳瓨鐨?CLIENT 閰嶇疆瀵硅薄锛堜緵鍔犺浇瀹屾垚鍚庣粺涓€娉ㄩ噴浣跨敤锛夈€?*/
    private net.minecraftforge.fml.config.ModConfig clientConfig;

    /** 閰嶇疆鍔犺浇鏃惰褰?COMMON/CLIENT 閰嶇疆瀹炰緥銆?*/
    private void onModConfigLoading(net.minecraftforge.fml.event.config.ModConfigEvent.Loading event) {
        trackConfig(event.getConfig());
    }

    /** 閰嶇疆閲嶈浇鏃惰褰?COMMON/CLIENT 閰嶇疆瀹炰緥銆?*/
    private void onModConfigReloading(net.minecraftforge.fml.event.config.ModConfigEvent.Reloading event) {
        trackConfig(event.getConfig());
        // 涓荤綉缁滃悓姝ラ厤缃彉鏇达細鍚戝湪绾跨帺瀹堕噸鎺ㄩ厤缃紝骞堕噸缃細璇濆熀绾夸笅涓€ tick 鎸夋柊鑼冨洿鍏ㄩ噺閲嶆帹
        if (MODID.equals(event.getConfig().getModId())) {
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                com.solr98.beyondintegration.handler.NetworkSyncConfigPusher.pushAll(server);
                com.solr98.beyondintegration.network.PrimaryNetSyncManager.onConfigChanged();
            }
        }
        // 鐏甸瓊鏀圭敤 RI 閿細閰嶇疆閲嶈浇鏃惰縼绉绘棫鏁版嵁锛堟墍鏈?BD 缃戠粶锛屾湇鍔＄绾跨▼鎵ц锛屽箓绛夛級
        if (MODID.equals(event.getConfig().getModId())
                && event.getConfig().getType() == net.minecraftforge.fml.config.ModConfig.Type.COMMON
                && com.solr98.beyondintegration.CommandConfig.soulUseRiKey()) {
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> com.solr98.beyondintegration.modules.goety.SoulKeyMigration
                        .migrateIfEnabled(server));
            }
        }
    }

    /** 鏈嶅姟鍣ㄥ惎鍔ㄥ悗锛氳嫢鐏甸瓊宸查厤缃负 RI 閿紝鎵ц涓€娆″箓绛夎縼绉伙紱榄斿姏鏃ч敭涔熷湪姝よ縼绉汇€?*/
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        com.solr98.beyondintegration.modules.irons.ManaNetRegenTask.setServer(event.getServer());
        com.solr98.beyondintegration.modules.sw.EnergyChargeTask.setServer(event.getServer());
        com.solr98.beyondintegration.modules.apoth.PotionCharmTask.setServer(event.getServer());
        com.solr98.beyondintegration.modules.goety.SoulKeyMigration.migrateIfEnabled(event.getServer());
        com.solr98.beyondintegration.modules.irons.ManaKeyMigration.migrate(event.getServer());
        // SW 鏃х増铏氭嫙寮硅嵂 鈫?鏁ｈ寮硅嵂鐗╁搧锛堝瓨妗ｅ凡鍔犺浇銆丅D 缃戠粶鍙鍐欐椂鎵ц涓€娆★級
        com.solr98.beyondintegration.modules.sw.SwAmmoMigration.migrate(event.getServer());
        // 瀛橀噺姘磋〃绀哄綊涓€锛氬甫绾害鐨勫師鐗堟按 鈫?BI 4 妗ｆ祦浣擄紙骞傜瓑锛?
        com.solr98.beyondintegration.modules.thirst.WaterPurityMigration.migrate(event.getServer());
    }

    private void trackConfig(net.minecraftforge.fml.config.ModConfig config) {
        if (!MODID.equals(config.getModId())) {
            return;
        }
        if (config.getType() == net.minecraftforge.fml.config.ModConfig.Type.COMMON) {
            this.commonConfig = config;
        } else if (config.getType() == net.minecraftforge.fml.config.ModConfig.Type.CLIENT) {
            this.clientConfig = config;
        }
    }

    /** 妯＄粍鍔犺浇瀹屾垚鍚庯細COMMON/CLIENT 閰嶇疆娉ㄩ噴璇█涓?command_language 涓嶄竴鑷存椂閲嶅啓锛堝€间繚鎸佷笉鍙橈級銆?*/
    private void onLoadComplete(net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent event) {
        // RI 缂哄腑鏃惰ˉ娉ㄥ唽鐏甸瓊鍏滃簳閿紙鍚?RI ID锛夛紝淇濊瘉宸茶縼绉绘暟鎹彲鍙嶅簭鍒楀寲
        com.solr98.beyondintegration.modules.goety.SoulKeyRegistration.ensureRiKeyFallback();
        com.solr98.beyondintegration.core.config.ConfigCommentLang.saveIfLanguageChanged(this.commonConfig);
        com.solr98.beyondintegration.core.config.ConfigCommentLang.saveIfLanguageChanged(this.clientConfig);
        // BD 鑳藉姏鏆撮湶鍖呰锛氱綉缁滈€氶亾鐧藉悕鍗曡繃婊わ紙BD 0.8 缁熶竴璧?CapabilityHelper.USHandlerMap锛?
        com.solr98.beyondintegration.handler.NetPathwayCapabilityWrapper.install();
    }

    /** 娉ㄥ唽缁熶竴璁㈤槄涓績鐨勫叏灞€娓呯悊锛堢綉缁滈攢姣?/ 鏈嶅姟鍣ㄥ仠姝㈡椂鎵归噺閫€璁㈠叏閮?BD 璁㈤槄锛?*/
    private void registerSubscriptionHubCleanup() {
        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.event.server.ServerStoppingEvent event) -> {
                com.solr98.beyondintegration.core.subscribe.BdSubscriptionHub.clearAll();
                com.solr98.beyondintegration.modules.irons.ManaNetRegenTask.setServer(null);
                com.solr98.beyondintegration.modules.sw.EnergyChargeTask.setServer(null);
                com.solr98.beyondintegration.modules.apoth.PotionCharmTask.setServer(null);
            }
        );
        // 鏈嶅姟鍣ㄥ仠姝㈡椂鏄惧紡钀界洏 beyond_integration_attachments.dat锛圢etworkAmmoData 鎸佷箙鍖栵級
        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.event.server.ServerStoppingEvent event) -> {
                com.solr98.beyondintegration.handler.NetworkDataStore.saveNow();
            }
        );
        // 鏈嶅姟鍣ㄥ仠姝細娓呯┖涓荤綉缁滃悓姝ヤ細璇濅笌闄愭祦鐘舵€?
        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.event.server.ServerStoppingEvent event) ->
                com.solr98.beyondintegration.network.PrimaryNetSyncManager.clear()
        );
        MinecraftForge.EVENT_BUS.addListener(
            (com.wintercogs.beyonddimensions.api.event.dimensionnet.DimensionsNetEvent.Destroyed event) -> {
                com.solr98.beyondintegration.core.subscribe.BdSubscriptionHub.onNetDestroyed(event.getDestroyedId());
                // 浠紡缁撴瀯鏂瑰潡缃戠粶娓呭崟缂撳瓨锛氱綉缁滈攢姣佸悗澶辨晥
                com.solr98.beyondintegration.handler.RitualNetworkStructure.clear(event.getDestroyedId());
            }
        );
        // 鏈嶅姟鍣ㄥ仠姝細娓呯┖浠紡缁撴瀯鏂瑰潡鐨勭綉缁滄竻鍗曠紦瀛?
        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.event.server.ServerStoppingEvent event) ->
                com.solr98.beyondintegration.handler.RitualNetworkStructure.clear()
        );
        LOGGER.info("Registered BdSubscriptionHub cleanup");
    }

    /** 娉ㄥ唽闄勯瓟鍒嗙鎻掑叆鎷︽埅鍣紙澶氶檮榄斾功/闄勯瓟鐗╁搧杩涚綉缁滄椂鑷姩鍒嗙锛?*/
    private void registerEnchantmentBookSeparator() {
        com.solr98.beyondintegration.feature.enchant.EnchantmentBookSeparatorHandler.register();
        LOGGER.info("Registered EnchantmentBookSeparatorHandler");
    }

    /** 娉ㄥ唽妗跺叆缃戣嚜鍔ㄥ垎绂绘嫤鎴櫒锛堝惈娴佷綋鐨勬《鎷嗕负"娴佷綋 + 绌哄鍣?鍒嗗埆鍏ョ綉锛?*/
    private void registerBucketSeparator() {
        com.solr98.beyondintegration.handler.BucketSeparatorHandler.register();
        LOGGER.info("Registered BucketSeparatorHandler");
    }

    /** 娉ㄥ唽鐗╁搧榛戝悕鍗曟彃鍏ユ嫤鎴櫒 */
    private void registerItemBlacklistHandler() {
        com.solr98.beyondintegration.feature.blacklist.ItemBlacklistHandler.register();
        LOGGER.info("Registered ItemBlacklistHandler");
    }

    /** 娉ㄥ唽 TACZ 寮硅嵂绠?寮硅嵂搴撴柟鍧楄嚜鍔ㄦ彁鍙栨嫤鎴櫒锛堜粎鍦?tacz 鍔犺浇鏃讹級 */
    private void registerAmmoBoxExtractHandler() {
        if (ModList.get().isLoaded("tacz")) {
            com.solr98.beyondintegration.modules.tacz.AmmoBoxExtractHandler.register();
            // 1.2.0 寮硅嵂搴撴柟鍧楋細鍏ョ綉鏃舵媶瑙ｅ唴閮ㄥ脊鑽紝绌烘牸鍏ュ簱
            com.solr98.beyondintegration.modules.tacz.AmmoStorageExtractHandler.register();
            LOGGER.info("Registered AmmoBoxExtractHandler");
        }
    }

    /** 娉ㄥ唽 SW 寮硅嵂鎻掑叆鎷︽埅鍣紙浠呭湪 superbwarfare 鍔犺浇鏃讹級 */
    private void registerSuperbAmmoInsertHandler() {
        if (ModList.get().isLoaded("superbwarfare")) {
            com.solr98.beyondintegration.modules.sw.SuperbAmmoInsertHandler.register();
            LOGGER.info("Registered SuperbAmmoInsertHandler");
        }
    }

    /**
     * 娉ㄥ唽 SW 铏氭嫙寮硅嵂杞鏈嶅姟锛氭瘡闂撮殧鎺ㄩ€佸樊寮傦紝骞跺湪
     * 鏈嶅姟鍣ㄥ仠姝?/ 缃戠粶閿€姣佹椂娓呯悊寮硅嵂杩借釜鏁版嵁銆?
     */
    private void registerSwAmmoPollingService() {
        if (ModList.get().isLoaded("superbwarfare")) {
            MinecraftForge.EVENT_BUS.register(new SwAmmoPollingService());
            MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStoppingEvent event) -> {
                    com.solr98.beyondintegration.modules.sw.SwAmmoTracker.clear();
                }
            );
            MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) -> {
                    if (event.getEntity() != null) {
                        com.solr98.beyondintegration.modules.sw.SwAmmoPollingService
                                .onPlayerLoggedOut(event.getEntity().getUUID());
                    }
                }
            );
            MinecraftForge.EVENT_BUS.addListener(
                (com.wintercogs.beyonddimensions.api.event.dimensionnet.DimensionsNetEvent.Destroyed event) -> {
                    com.solr98.beyondintegration.modules.sw.SwAmmoTracker.removeById(event.getDestroyedId());
                }
            );
            LOGGER.info("Registered SwAmmoPollingService");
        }
    }

    /**
     * 娉ㄥ唽 TACZ 寮硅嵂杩借釜鏈嶅姟锛氬懆鏈熸€ф壂鎻忕綉缁滃脊鑽苟鎺ㄩ€侊紝
     * 骞跺湪鏈嶅姟鍣ㄥ仠姝?/ 缃戠粶閿€姣?/ 鐜╁鐧诲嚭鏃舵竻鐞嗗搴旇拷韪暟鎹€?
     */
    private void registerTaczTrackerDrain() {
        if (ModList.get().isLoaded("tacz")) {
            MinecraftForge.EVENT_BUS.register(new com.solr98.beyondintegration.modules.tacz.TaczAmmoPollingService());
            MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStoppingEvent event) -> {
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoTracker.clear();
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoIndex.clear();
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoPollingService.clear();
                    com.solr98.beyondintegration.modules.tacz.PlayerNetUsageTracker.clear();
                    com.solr98.beyondintegration.modules.tacz.tud.TudMappingProvider.clear();
                }
            );
            MinecraftForge.EVENT_BUS.addListener(
                (com.wintercogs.beyonddimensions.api.event.dimensionnet.DimensionsNetEvent.Destroyed event) -> {
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoTracker.removeById(event.getDestroyedId());
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoIndex.removeById(event.getDestroyedId());
                    com.solr98.beyondintegration.modules.tacz.TaczAmmoPollingService.onNetworkDestroyed(
                            event.getDestroyedId(),
                            net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer());
                    NetworkAmmoData.remove(event.getDestroyedId());
                }
            );
            MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) -> {
                    if (event.getEntity() != null) {
                        com.solr98.beyondintegration.modules.tacz.PlayerNetUsageTracker.remove(event.getEntity().getUUID());
                        com.solr98.beyondintegration.modules.tacz.tud.TudMappingProvider.remove(event.getEntity().getUUID());
                    }
                }
            );
            LOGGER.info("Registered TaczAmmoPollingService");
        }
    }

    /** 涓讳笘鐣屽姞杞芥椂鍒濆鍖栫綉缁滃脊鑽寔涔呭寲鏁版嵁锛堝厛鍏煎杩佺Щ鏃у瓨妗ｏ紝鍐嶆寜缁熶竴閿悕鍔犺浇锛?*/
    @SubscribeEvent
    public void onWorldLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && serverLevel.dimension() == ServerLevel.OVERWORLD) {
            com.solr98.beyondintegration.handler.NetworkDataStore.migrateLegacy(serverLevel.getServer());
            NetworkAmmoData.initialize(serverLevel);
        }
    }

    /** 涓讳笘鐣屼繚瀛樻椂鏍囪缃戠粶寮硅嵂鏁版嵁涓哄緟淇濆瓨 */
    @SubscribeEvent
    public void onWorldSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && serverLevel.dimension() == ServerLevel.OVERWORLD) {
            NetworkAmmoData.markDirty();
        }
    }

}
