package io.github.cpearl0.ctnhcore.integration.ftbessentials;

import io.github.cpearl0.ctnhcore.CTNHConfig;
import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.mixin.mc.ServerChunkCacheAccessor;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import com.ctnhlang.CN;
import com.ctnhlang.EN;
import com.ctnhlang.Key;
import dev.architectury.event.EventResult;
import dev.ftb.mods.ftbessentials.FTBEssentialsEvents;
import dev.ftb.mods.ftbessentials.command.TeleportCommands;
import dev.ftb.mods.ftbessentials.config.FTBEConfig;
import dev.ftb.mods.ftbessentials.util.DimensionFilter;
import dev.ftb.mods.ftbessentials.util.FTBEPlayerData;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import tech.vixhentx.mcmod.ctnhlib.langprovider.Lang;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFDimensionSettings;
import twilightforest.init.custom.Restrictions;
import twilightforest.util.LegacyLandmarkPlacements;
import twilightforest.world.components.structures.util.LandmarkStructure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = CTNHCore.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AsyncRtpManager {

    @Key("ctnhcore.rtp.looking")
    @EN("Looking for random location...")
    @CN("正在寻找随机传送点...")
    public static Lang rtpLooking;

    @Key("ctnhcore.rtp.found")
    @EN("Found good location after %d attempts (took %d s) @ [x %d, z %d]")
    @CN("已找到合适的传送点，尝试 %d 次，耗时 %d 秒 @ [x %d, z %d]")
    public static Lang rtpFound;

    @Key("ctnhcore.rtp.dimension_not_allowed")
    @EN("You may not use /rtp in this dimension!")
    @CN("你不能在当前维度使用 /rtp！")
    public static Lang rtpDimensionNotAllowed;

    @Key("ctnhcore.rtp.already_looking")
    @EN("Already looking for a random location!")
    @CN("正在寻找随机传送点中，请稍候！")
    public static Lang rtpAlreadyLooking;

    @Key("ctnhcore.rtp.failed")
    @EN("Could not find a valid location to teleport to!")
    @CN("未能找到可传送的有效位置！")
    public static Lang rtpFailed;

    /**
     * Chunk status a candidate is generated to before it is scanned.
     * <p>
     * FEATURES is the last status that changes actual blocks: terrain, carvers, structures and
     * decoration are all done there, so anything we can inspect about the surface is final. The
     * statuses above it ({@code LIGHT} light propagation, {@code SPAWN} original mob spawning) do
     * not change blocks and are the expensive tail of a full generation, so rejected candidates -
     * which are the vast majority - never pay for them. An accepted candidate is promoted to FULL
     * asynchronously before teleporting.
     */
    private static final ChunkStatus SCAN_STATUS = ChunkStatus.FEATURES;

    // The three concurrency knobs are owned by the config only (rtp.rtpWindowSize,
    // rtp.rtpMaxGlobalInFlight, rtp.rtpFallbackConcurrency) and read on every dispatch through
    // windowSize() / maxGlobalInFlight() / fallbackConcurrency() below; no duplicated constants.

    /**
     * Resample guard so the sampler can never spin forever on rejected points
     * (already-tried chunks, world-border rejects, ignored biomes, RTP_EVENT vetoes).
     */
    private static final int MAX_RESAMPLE = 128;

    /**
     * Upper bound on one chunk request. A future that never completes would otherwise hold a
     * global in-flight slot forever and stall /rtp for every player.
     */
    private static final long CHUNK_TIMEOUT_SECONDS = 30L;

    private static final boolean HAS_TWILIGHT = ModList.get().isLoaded("twilightforest");

    /**
     * How much of a chunk has to be water before the 3x3 fallback scan is skipped. Over open
     * ocean every neighbour is water too, so generating 8 more chunks only to find that out is
     * pure waste; resampling a fresh position is far cheaper.
     */
    private static final int WATER_CHUNK_THRESHOLD = 161;

    private static final Map<UUID, Search> SEARCHES = new HashMap<>();

    /** 按玩家轮转，每轮只发一个请求。 */
    private static final Set<Search> WAITING = new LinkedHashSet<>();
    private static final List<Request> REQUESTS = new ArrayList<>();
    private static final int MAX_DISPATCH = 4;
    private static final int SAMPLE_BATCH = 8;
    private static final long TICK_BUDGET_NS = 2_000_000L;
    private static final int EXPAND_AFTER_TICKS = 10;
    private static long averageLoadNanos;
    private static int loadLimit = Integer.MAX_VALUE;
    private static int recoveryTicks;

    /**
     * Ticket level used to keep a candidate chunk alive (generated to {@link #SCAN_STATUS}, but
     * not lit or ticked) while the search inspects it. Without a ticket, a holder created for a
     * remote chunk can be unloaded again before its future completes (observed as 100%
     * ChunkLoadingFailure via the private getChunkFutureMainThread path).
     * <p>
     * {@code ChunkLevel.byStatus(FEATURES)} is 34, which is the level that lets the chunk reach
     * FEATURES while stopping short of LIGHT/SPAWN; a level of 33 (FULL) would silently promote
     * every rejection back into a full generation, undo the saving and waste light propagation.
     */
    private static final int CHUNK_TICKET_LEVEL = ChunkLevel.byStatus(SCAN_STATUS);

    /**
     * Custom ticket type so the search does not interfere with vanilla/forge chunk tickets.
     * Keyed by player UUID: two searches holding the same chunk must not collapse into one
     * ticket entry, because DistanceManager dedupes tickets by (type, level, key).
     */
    private static final TicketType<UUID> RTP_TICKET = TicketType.create("ctnhcore:rtp", UUID::compareTo);

    /** FULL 就绪后交接给短期票据，覆盖传送到玩家区块加载接管之间的间隔。 */
    private static final TicketType<Unit> RTP_KEEP_TICKET = TicketType.create("ctnhcore:rtp_keep", ($1, $2) -> 0, 200);

    private AsyncRtpManager() {}

    /**
     * Per-search window, read from the config on every use so a reload takes effect immediately.
     * Config values are clamped to the documented ranges by the config library, but a search
     * always needs at least one slot, hence the floor. The config field's own initializer is the
     * single source of the default, so the two can never drift apart.
     */
    private static int windowSize() {
        CTNHConfig config = CTNHConfig.INSTANCE;
        return config == null ? 2 : Math.max(1, config.rtp.rtpWindowSize);
    }

    /** Global concurrency cap; fallback neighbour requests count against it too. */
    private static int maxGlobalInFlight() {
        return Math.min(configuredCap(), loadLimit);
    }

    private static int configuredCap() {
        CTNHConfig config = CTNHConfig.INSTANCE;
        return config == null ? 4 : Math.max(1, config.rtp.rtpMaxGlobalInFlight);
    }

    /** 只在服务端 tick 末尾执行；预算在工作单元之间检查，不中断原版调用。 */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        updateLoadLimit(event.getServer());
        if (SEARCHES.isEmpty() && REQUESTS.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + TICK_BUDGET_NS;
        for (int i = 0; i < REQUESTS.size() && System.nanoTime() < deadline;) {
            Request request = REQUESTS.get(i);
            if (request.ready()) {
                REQUESTS.remove(i);
                request.deliver();
            } else {
                i++;
            }
        }
        // FULL 接替已返回的候选，优先于下一轮采样。降档只压缩新增搜索，不阻塞交接。
        int running = 0;
        for (Request request : REQUESTS) {
            if (request.future != null) {
                running++;
            }
        }
        int started = 0;
        for (Request request : REQUESTS) {
            if (request.status != ChunkStatus.FULL || running >= configuredCap() ||
                    started >= MAX_DISPATCH || System.nanoTime() >= deadline) {
                break;
            }
            if (request.future == null && request.active()) {
                request.start();
                running++;
                started++;
            }
        }
        int cap = maxGlobalInFlight();
        if (REQUESTS.size() < cap && System.nanoTime() < deadline) {
            for (Search search : SEARCHES.values()) {
                if (search.canDispatch()) {
                    WAITING.add(search);
                }
            }
        }
        int batches = 0;
        while (!WAITING.isEmpty() && REQUESTS.size() < cap &&
                batches < MAX_DISPATCH && System.nanoTime() < deadline) {
            Search search = WAITING.iterator().next();
            WAITING.remove(search);
            if (search.canDispatch()) {
                batches++;
                fillWindow(search, deadline);
                if (search.canDispatch()) {
                    WAITING.add(search);
                }
            }
        }
        // 先登记整批票据，首个缺失的 holder 触发距离更新时可一并处理同维度的请求。
        int allowance = Math.min(cap - running, MAX_DISPATCH - started);
        for (int i = 0; i < REQUESTS.size() && allowance > 0 && System.nanoTime() < deadline; i++) {
            Request request = REQUESTS.get(i);
            if (request.status == SCAN_STATUS && request.future == null && request.active()) {
                request.start();
                allowance--;
            }
        }
    }

    /** 高负载时只限制后续派发，已开始的区块生成自然收尾。 */
    private static void updateLoadLimit(MinecraftServer server) {
        float mspt = server.getAverageTickTime();
        int target = mspt >= 45 ? 1 : mspt >= 35 ? 2 : Integer.MAX_VALUE;
        if (target <= loadLimit) {
            loadLimit = target;
            recoveryTicks = 0;
        } else if (mspt >= (loadLimit == 1 ? 35 : 25)) {
            recoveryTicks = 0;
        } else if (++recoveryTicks >= 20) {
            loadLimit = loadLimit == 1 ? 2 : Integer.MAX_VALUE;
            recoveryTicks = 0;
        }
    }

    /** Fallback neighbour concurrency. */
    private static int fallbackConcurrency() {
        CTNHConfig config = CTNHConfig.INSTANCE;
        return config == null ? 2 : Math.max(1, config.rtp.rtpFallbackConcurrency);
    }

    public static int start(ServerPlayer player) {
        if (!player.hasPermissions(2)) {
            TeleportPos.TeleportResult blacklistResult = new TeleportPos(player).checkDimensionBlacklist(player);
            if (!blacklistResult.isSuccess()) {
                return blacklistResult.runCommand(player);
            }
            if (!DimensionFilter.isRtpDimensionOK(player.level().dimension())) {
                player.sendSystemMessage(rtpDimensionNotAllowed.translate()
                        .withStyle(ChatFormatting.RED));
                return 0;
            }
        }

        UUID playerId = player.getUUID();
        if (SEARCHES.containsKey(playerId)) {
            player.sendSystemMessage(rtpAlreadyLooking.translate()
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        return FTBEPlayerData.getOrCreate(player).map(data -> {
            TeleportPos.TeleportResult cooldownResult = data.rtpTeleporter.checkCooldown();
            if (!cooldownResult.isSuccess()) {
                return cooldownResult.runCommand(player);
            }

            MinecraftServer server = player.getServer();
            if (server == null) {
                return 0;
            }

            Search search = new Search(
                    playerId,
                    server,
                    player.level().dimension(),
                    data,
                    FTBEConfig.RTP_MAX_TRIES.get(),
                    FTBEConfig.RTP_MIN_DISTANCE.get(),
                    FTBEConfig.RTP_MAX_DISTANCE.get());
            SEARCHES.put(playerId, search);
            player.sendSystemMessage(rtpLooking.translate());
            WAITING.add(search);
            return 1;
        }).orElse(0);
    }

    /**
     * Sliding-window fill: keep up to {@link Search#windowSize()} candidate chunks in
     * flight at all times (bounded globally by {@link #maxGlobalInFlight()}). When a
     * candidate is rejected, the next one has already been generating in the background,
     * so failures no longer cost a full serial chunk-generation round-trip.
     */
    private static void fillWindow(Search search, long deadline) {
        ServerPlayer player = currentPlayer(search);
        ServerLevel level = currentLevel(search, player);
        if (level == null) {
            cancel(search);
            return;
        }
        if (search.fallbackActive) {
            dispatchFallbackNeighbor(search, level, search.fallbackBand);
            return;
        }

        if (search.nextAttempt < search.maxTries) {
            Candidate candidate = nextCandidate(search, level, player, deadline);
            if (SEARCHES.get(search.playerId) != search) {
                return;
            }
            if (candidate != null) {
                search.resamples = 0;
                search.nextAttempt++;
                search.inFlight++;
                ChunkPos chunkPos = new ChunkPos(candidate.pos);
                search.attemptedChunks.add(ChunkPos.asLong(chunkPos.x, chunkPos.z));
                requestChunk(search, level, chunkPos, SCAN_STATUS,
                        (chunk, delivered) -> onCandidateComplete(search, candidate, chunk, delivered));
            } else if (search.resamples >= MAX_RESAMPLE) {
                search.nextAttempt = search.maxTries;
            }
        } else if (search.inFlight == 0) {
            fail(search);
        }
    }

    /**
     * Samples a fresh candidate, skipping chunks already attempted, world-border rejects and
     * candidates in a biome the pack has excluded from /rtp.
     * <p>
     * The biome test runs here before any chunk is requested:
     * {@code getUncachedNoiseBiome} is a pure climate-noise lookup and never loads a chunk.
     * Rejecting ocean/river positions up front is what keeps the expensive path - a real
     * generation - for positions that can actually host a player.
     */
    private static Candidate nextCandidate(Search search, ServerLevel level, ServerPlayer player, long deadline) {
        int sampleY = Mth.clamp(level.getChunkSource().getGenerator().getSeaLevel(),
                level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);
        int biomeY = sampleY >> 2;
        for (int i = 0; i < SAMPLE_BATCH && search.resamples < MAX_RESAMPLE && System.nanoTime() < deadline; i++) {
            search.resamples++;
            double distance = search.minDistance +
                    level.random.nextDouble() * (search.maxDistance - search.minDistance);
            double angle = level.random.nextDouble() * Math.PI * 2D;
            int x = Mth.floor(Math.cos(angle) * distance);
            int z = Mth.floor(Math.sin(angle) * distance);
            BlockPos candidatePos = new BlockPos(x, sampleY, z);
            if (!level.getWorldBorder().isWithinBounds(candidatePos)) {
                continue;
            }
            if (search.attemptedChunks.contains(ChunkPos.asLong(x >> 4, z >> 4))) {
                continue;
            }
            if (isTwilight(level) && Twilight.nearLandmark(x >> 4, z >> 4)) {
                continue;
            }
            if (isIgnoredBiome(player, level.getUncachedNoiseBiome(x >> 2, biomeY, z >> 2))) {
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug("[RTP] {}: sample [{}, {}] rejected: ignored or locked biome",
                            search.playerId, x, z);
                }
                continue;
            }

            EventResult eventResult = FTBEssentialsEvents.RTP_EVENT.invoker()
                    .teleport(level, player, candidatePos, search.nextAttempt);
            if (eventResult.isFalse()) {
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug("[RTP] {}: sample [{}, {}] vetoed by RTP_EVENT",
                            search.playerId, x, z);
                }
                continue;
            }

            if (CTNHCore.LOGGER.isDebugEnabled()) {
                CTNHCore.LOGGER.debug("[RTP] {}: sample [{}, {}] (chunk ({}, {})) -> requesting {}",
                        search.playerId, x, z, x >> 4, z >> 4, SCAN_STATUS);
            }
            return new Candidate(candidatePos, search.nextAttempt);
        }
        return null;
    }

    /** 已加载区块在当前调度单元内直接扫描，不再递归补充窗口。 */
    private static void requestChunk(Search search, ServerLevel level, ChunkPos chunkPos, ChunkStatus status,
                                     ChunkConsumer consumer) {
        ChunkAccess loaded = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        if (loaded != null) {
            search.markDispatched();
            if (status == SCAN_STATUS) {
                search.cacheHits++;
                search.scanned++;
            }
            consumer.accept(loaded, true);
        } else {
            int index = REQUESTS.size();
            if (status == ChunkStatus.FULL) {
                index = 0;
                while (index < REQUESTS.size() && REQUESTS.get(index).status == ChunkStatus.FULL) {
                    index++;
                }
            }
            REQUESTS.add(index, new Request(search, level, chunkPos, status, consumer));
        }
    }

    private record TicketKey(long chunk, int level) {}

    /** 每个区块只派发一次。取消时立即撤票，已启动的生成仍占物理名额直至返回或超时。 */
    private static final class Request {

        private final Search search;
        private final ServerChunkCacheAccessor cache;
        private final ChunkPos pos;
        private final ChunkStatus status;
        private final ChunkConsumer consumer;
        private final TicketKey ticket;
        private final long queued = System.nanoTime();
        private CompletableFuture<ChunkAccess> future;
        private boolean released;
        private long started;
        private volatile long completed;

        private Request(Search search, ServerLevel level, ChunkPos pos, ChunkStatus status, ChunkConsumer consumer) {
            this.search = search;
            this.cache = (ServerChunkCacheAccessor) (Object) level.getChunkSource();
            this.pos = pos;
            this.status = status;
            this.consumer = consumer;
            ticket = new TicketKey(pos.toLong(), ticketLevel());
            int refs = search.tickets.getOrDefault(ticket, 0);
            if (refs == 0) {
                cache.getDistanceManager().addTicket(RTP_TICKET, pos, ticket.level(), search.playerId);
            }
            search.tickets.put(ticket, refs + 1);
        }

        private int ticketLevel() {
            return status == SCAN_STATUS ? CHUNK_TICKET_LEVEL : ChunkLevel.byStatus(status);
        }

        private boolean active() {
            return !released && SEARCHES.get(search.playerId) == search;
        }

        private void start() {
            search.markDispatched();
            started = System.nanoTime();
            // 只给派生 future 设置超时，不修改原版 holder 的共享 future。
            future = cache.ctnhcore$getChunkFutureMainThread(pos.x, pos.z, status, true)
                    .thenApply(result -> result.left().orElse(null))
                    .orTimeout(CHUNK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .whenComplete((chunk, error) -> {
                        completed = System.nanoTime();
                        if (error != null) {
                            CTNHCore.LOGGER.error("[RTP] Failed loading {} to {}", pos, status, error);
                        }
                    });
        }

        private boolean ready() {
            return future == null ? !active() : future.isDone();
        }

        private void deliver() {
            try {
                if (!active()) {
                    return;
                }
                search.loadNanos += completed - started;
                if (status == ChunkStatus.FULL) {
                    search.fullNanos += completed - started;
                    CTNHCore.LOGGER.debug("[RTP] {} FULL {} queue={}ms future={}ms callbackWait={}ms",
                            search.playerId, pos, (started - queued) / 1_000_000, (completed - started) / 1_000_000,
                            (System.nanoTime() - completed) / 1_000_000);
                }
                ChunkAccess chunk = future.isCompletedExceptionally() ? null : future.getNow(null);
                if (status == SCAN_STATUS && chunk != null) {
                    search.scanned++;
                    long sample = completed - started;
                    averageLoadNanos = averageLoadNanos == 0 ? sample : (averageLoadNanos * 3 + sample) / 4;
                }
                consumer.accept(chunk, chunk != null);
            } finally {
                release();
            }
        }

        private void release() {
            if (!released) {
                released = true;
                int refs = search.tickets.get(ticket) - 1;
                if (refs == 0) {
                    search.tickets.remove(ticket);
                    cache.getDistanceManager().removeTicket(RTP_TICKET, pos, ticket.level(), search.playerId);
                } else {
                    search.tickets.put(ticket, refs);
                }
            }
        }
    }

    /** Releases every still-open load ticket of a search (finish/fail/cancel path). */
    private static void releaseAllTickets(Search search) {
        for (Request request : REQUESTS) {
            if (request.search == search && !request.released) {
                search.discarded++;
                request.release();
            }
        }
    }

    private static void onCandidateComplete(Search search, Candidate candidate, ChunkAccess chunk, boolean delivered) {
        if (SEARCHES.get(search.playerId) != search) {
            return; // this search was finished/cancelled while the chunk was generating
        }
        ServerPlayer player = currentPlayer(search);
        ServerLevel level = currentLevel(search, player);
        if (level == null) {
            cancel(search);
            return;
        }
        search.inFlight--;

        if (!delivered || chunk == null) {
            if (CTNHCore.LOGGER.isDebugEnabled()) {
                CTNHCore.LOGGER.debug("[RTP] {}: candidate [{}, {}] rejected: chunk not delivered",
                        search.playerId, candidate.pos.getX(), candidate.pos.getZ());
            }
            return;
        }

        BlockPos candidatePos = candidate.pos;
        if (isTwilight(level) && Twilight.hasLandmark(chunk)) {
            search.rejected++;
            return;
        }

        // 高度图只提供候选地表，实际方块和净空仍需验证。
        ScanBand band = scanBand(level);
        BlockPos groundPos = scanColumn(chunk, candidatePos.getX(), candidatePos.getZ(), band, hasWaterTop(chunk),
                new BlockPos.MutableBlockPos());
        if (groundPos == null) {
            search.rejected++;
            if (search.fallbackActive) {
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug(
                            "[RTP] {}: candidate [{}, {}] rejected: no dry landing spot in column, fallback busy",
                            search.playerId, candidatePos.getX(), candidatePos.getZ());
                }
            } else if (isMostlyWater(chunk)) {
                // Over open ocean every neighbour chunk is water as well: generating the other 8
                // chunks of the fallback scan only to learn that would be 8 wasted generations.
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug(
                            "[RTP] {}: candidate [{}, {}] rejected: water chunk, resampling instead of fallback",
                            search.playerId, candidatePos.getX(), candidatePos.getZ());
                }
            } else {
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug(
                            "[RTP] {}: candidate [{}, {}] rejected: no dry landing spot, starting fallback",
                            search.playerId, candidatePos.getX(), candidatePos.getZ());
                }
                // Another in-window candidate may own the fallback scan already; keep the
                // neighbour-chunk load bounded by not starting a second one.
                requestFallbackArea(search, candidate, chunk);
            }
        } else if (isIgnoredBiome(player, chunk, groundPos)) {
            search.rejected++;
            // The sampler probe runs on raw climate noise at sea level, which can disagree with the
            // biome that actually reaches the surface here (a beach edge, a ravine exposing a cave
            // biome). Re-testing the real landing biome is exact and, read from the chunk we already
            // hold, costs one section lookup - no noise sampling, no second chunk load.
            if (CTNHCore.LOGGER.isDebugEnabled()) {
                CTNHCore.LOGGER.debug("[RTP] {}: candidate [{}, {}] rejected: landing biome in ignore tag",
                        search.playerId, candidatePos.getX(), candidatePos.getZ());
            }
        } else {
            if (CTNHCore.LOGGER.isDebugEnabled()) {
                CTNHCore.LOGGER.debug(
                        "[RTP] {}: candidate [{}, {}] accepted, ground y={}, block {}, above=[{}, {}, {}]",
                        search.playerId, candidatePos.getX(), candidatePos.getZ(), groundPos.getY(),
                        chunk.getBlockState(groundPos),
                        chunk.getBlockState(groundPos.above()),
                        chunk.getBlockState(groundPos.above(2)),
                        chunk.getBlockState(groundPos.above(3)));
            }
            prepareLanding(search, level, groundPos, candidate.attempt);
        }
    }

    /**
     * Exact biome test for a landing spot against the pack's /rtp blacklist.
     * <p>
     * {@code ChunkAccess#getNoiseBiome} reads the already-generated biome section, so this is a plain
     * array/palette lookup. The equivalent {@code Level#getBiome} would instead interpolate eight
     * corners through the climate sampler and fall back to the noise source - roughly an order of
     * magnitude more work for the same answer once the chunk is in hand.
     */
    private static boolean isIgnoredBiome(ServerPlayer player, ChunkAccess chunk, BlockPos pos) {
        return isIgnoredBiome(player, chunk.getNoiseBiome(pos.getX() >> 2, (pos.getY() + 1) >> 2, pos.getZ() >> 2));
    }

    private static boolean isIgnoredBiome(ServerPlayer player, Holder<Biome> biome) {
        return biome.is(TeleportCommands.IGNORE_RTP_BIOMES) ||
                (isTwilight(player.level()) && !Twilight.unlocked(player, biome));
    }

    private static boolean isTwilight(Level level) {
        return HAS_TWILIGHT && Twilight.matches(level);
    }

    /** 可选依赖隔离。进度只决定群系是否开放，不允许直接传入已解锁的副本。 */
    private static final class Twilight {

        private static boolean matches(Level level) {
            return level.dimension().location().equals(TFDimensionSettings.TWILIGHT_LEVEL_STEM.location());
        }

        private static boolean unlocked(ServerPlayer player, Holder<Biome> biome) {
            return Restrictions.isBiomeSafeFor(biome.value(), player);
        }

        /** 仅按区块坐标计算，避免调用会加载地标起始区块的定位接口。 */
        private static boolean nearLandmark(int chunkX, int chunkZ) {
            BlockPos center = LegacyLandmarkPlacements.getNearestCenterXZ(chunkX, chunkZ);
            return Math.abs(chunkX - (center.getX() >> 4)) <= 2 && Math.abs(chunkZ - (center.getZ() >> 4)) <= 2;
        }

        private static boolean hasLandmark(ChunkAccess chunk) {
            return chunk.getAllReferences().keySet().stream().anyMatch(LandmarkStructure.class::isInstance) ||
                    chunk.getAllStarts().keySet().stream().anyMatch(LandmarkStructure.class::isInstance);
        }

        private static boolean unsafeFloor(BlockState state) {
            return state.is(TFBlocks.FLUFFY_CLOUD.get()) || state.is(TFBlocks.WISPY_CLOUD.get()) ||
                    state.is(TFBlocks.RAINY_CLOUD.get()) || state.is(TFBlocks.SNOWY_CLOUD.get()) ||
                    state.is(TFBlocks.TOWERWOOD.get()) || state.is(TFBlocks.ENCASED_TOWERWOOD.get()) ||
                    state.is(TFBlocks.CRACKED_TOWERWOOD.get()) || state.is(TFBlocks.MOSSY_TOWERWOOD.get()) ||
                    state.is(TFBlocks.INFESTED_TOWERWOOD.get());
        }
    }

    /** 按维度建筑高度检查地表，预留三格净空。 */
    private static ScanBand scanBand(ServerLevel level) {
        return new ScanBand(level.getMinBuildHeight(), level.getMaxBuildHeight() - 4);
    }

    /** 只检查去除树叶后的最高地表。地表不可用时换列，绝不穿过山体寻找下一层。 */
    private static BlockPos scanColumn(ChunkAccess chunk, int x, int z, ScanBand band, boolean useHeightmaps,
                                       BlockPos.MutableBlockPos cursor) {
        if (!useHeightmaps) {
            return null;
        }
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y < band.minY() || y > band.maxY() || !isLandable(chunk, cursor.set(x, y, z)) ||
                !hasRoomAbove(chunk, x, y, z, cursor)) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    /** 只对最终落点核对真实方块，防止存档高度图偏低时把洞底误判为地表。 */
    private static boolean isExposedSurface(ChunkAccess chunk, BlockPos ground) {
        int x = ground.getX();
        int z = ground.getZ();
        if (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) != ground.getY()) {
            return false;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = ground.getY() + 4; y < chunk.getMaxBuildHeight(); y++) {
            BlockState state = chunk.getBlockState(cursor.set(x, y, z));
            if (!isFree(state) && !state.is(BlockTags.LEAVES)) {
                return false;
            }
        }
        return true;
    }

    /** True when a whole chunk is (almost) all open water, so a 3x3 fallback scan is pointless. */
    private static boolean isMostlyWater(ChunkAccess chunk) {
        if (!hasWaterTop(chunk)) {
            return false;
        }
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        int water = 0;
        int dry = 0;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                if (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, baseX + dx, baseZ + dz) >
                        chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, baseX + dx, baseZ + dz)) {
                    water++;
                    if (water >= WATER_CHUNK_THRESHOLD) {
                        return true;
                    }
                } else if (++dry > 256 - WATER_CHUNK_THRESHOLD) {
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * Whether the chunk has the two heightmaps this scan reads.
     * <p>
     * The FEATURES generation task primes {@code MOTION_BLOCKING} and {@code OCEAN_FLOOR} for the
     * whole chunk, so the status is the reliable test. Testing {@code hasPrimedHeightmap} directly
     * would be wrong for the common case: a chunk that is already fully loaded comes back wrapped
     * in an {@code ImposterProtoChunk}, whose own heightmap map stays empty while its wrapped
     * {@code LevelChunk} owns the real maps - and asking for a map the status does not prime runs
     * {@code primeHeightmaps} over the entire chunk, costing more than the scan it saves.
     */
    private static boolean hasWaterTop(ChunkAccess chunk) {
        return chunk.getStatus().isOrAfter(SCAN_STATUS);
    }

    /** A block the player can stand on. Leaves are excluded: they are solid but not a intended floor. */
    private static boolean isLandable(ChunkAccess chunk, BlockPos pos) {
        BlockState state = chunk.getBlockState(pos);
        return state.blocksMotion() && state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES) &&
                !state.is(BlockTags.FENCES) && !state.is(BlockTags.WALLS) && !state.is(BlockTags.FENCE_GATES) &&
                !state.is(Blocks.POINTED_DRIPSTONE) && !state.is(TeleportCommands.IGNORE_RTP_BLOCKS) &&
                state.isFaceSturdy(chunk, pos, Direction.UP) && !(HAS_TWILIGHT && Twilight.unsafeFloor(state));
    }

    /** Air-like: no collision and no fluid, so a player hitbox fits without swimming or suffocating. */
    private static boolean isFree(BlockState state) {
        return !state.blocksMotion() && state.getFluidState().isEmpty();
    }

    /** Player head and body room: 3 free blocks directly above the ground block. */
    private static boolean hasRoomAbove(ChunkAccess chunk, int x, int y, int z, BlockPos.MutableBlockPos cursor) {
        if (y + 3 >= chunk.getMaxBuildHeight()) {
            return false;
        }
        for (int i = 1; i <= 3; i++) {
            if (!isFree(chunk.getBlockState(cursor.set(x, y + i, z)))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Progressive fallback scan. The candidate chunk itself is already generated, so it is
     * scanned immediately; the 8 surrounding chunks are then generated in parallel and
     * each one is scanned as soon as it arrives (no allOf barrier waiting for the
     * slowest chunk). Every failure path re-enters the window via {@link #fillWindow}.
     */
    private static void requestFallbackArea(Search search, Candidate candidate, ChunkAccess candidateChunk) {
        ServerPlayer player = currentPlayer(search);
        ServerLevel level = currentLevel(search, player);
        if (level == null) {
            cancel(search);
            return;
        }

        ScanBand band = scanBand(level);
        ChunkPos center = new ChunkPos(candidate.pos);
        BlockPos centerSpot = scanChunk(player, level, candidateChunk, center.x, center.z, band);
        if (centerSpot != null) {
            prepareLanding(search, level, centerSpot, candidate.attempt);
            return;
        }

        List<ChunkPos> neighbors = new ArrayList<>(8);
        List<ChunkPos> cold = new ArrayList<>(8);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkPos pos = new ChunkPos(center.x + dx, center.z + dz);
                if (search.attemptedChunks.contains(pos.toLong()) || !level.getWorldBorder().isWithinBounds(pos)) {
                    continue;
                }
                if (isTwilight(level) && (Twilight.nearLandmark(pos.x, pos.z) ||
                        !Twilight.unlocked(player, level.getUncachedNoiseBiome((pos.x << 2) + 2,
                                candidate.pos.getY() >> 2, (pos.z << 2) + 2)))) {
                    continue;
                }
                if (level.getChunkSource().getChunkNow(pos.x, pos.z) != null) {
                    neighbors.add(pos);
                } else if (dx == 0 || dz == 0) {
                    cold.add(0, pos);
                } else if (search.nextAttempt >= search.maxTries) {
                    cold.add(pos);
                }
            }
        }
        // 有重采样机会时，优先换区域，不为对角线额外生成区块。
        neighbors.addAll(cold);
        if (neighbors.isEmpty()) {
            return;
        }
        search.fallbackActive = true;
        search.fallbackCandidate = candidate;
        search.fallbackBand = band;
        search.fallbackNeighbors = neighbors;
        search.fallbackNext = 0;
        search.fallbackPending = neighbors.size();
        search.fallbackRunning = 0;
    }

    /** 每次轮转只派发一个未尝试的邻区块。 */
    private static void dispatchFallbackNeighbor(Search search, ServerLevel level, ScanBand band) {
        ChunkPos neighborPos = search.fallbackNeighbors.get(search.fallbackNext++);
        search.attemptedChunks.add(neighborPos.toLong());
        search.fallbackRunning++;
        requestChunk(search, level, neighborPos, SCAN_STATUS, (chunk, delivered) -> {
            if (SEARCHES.get(search.playerId) != search) {
                return; // finish/cancel happened while this neighbor was generating
            }
            search.fallbackRunning--;
            search.fallbackPending--;
            ServerPlayer player = currentPlayer(search);
            if (currentLevel(search, player) != level) {
                cancel(search);
                return;
            }
            BlockPos spot = delivered && chunk != null ?
                    scanChunk(player, level, chunk, neighborPos.x, neighborPos.z, band) :
                    null;
            if (spot != null) {
                if (CTNHCore.LOGGER.isDebugEnabled()) {
                    CTNHCore.LOGGER.debug("[RTP] {}: fallback found spot [{}, {}, {}] in chunk ({}, {})",
                            search.playerId, spot.getX(), spot.getY(), spot.getZ(), neighborPos.x, neighborPos.z);
                }
                prepareLanding(search, level, spot, search.fallbackCandidate.attempt);
                return;
            }
            if (CTNHCore.LOGGER.isDebugEnabled()) {
                CTNHCore.LOGGER.debug("[RTP] {}: fallback chunk ({}, {}) scanned, no spot",
                        search.playerId, neighborPos.x, neighborPos.z);
            }
            if (search.fallbackPending == 0) {
                search.fallbackActive = false;
                search.fallbackNeighbors = null;
                search.fallbackCandidate = null;
            }
        });
    }

    /**
     * Scans a whole chunk column by column for a landing spot. Every column is bounded by its own
     * heightmaps, so water columns and empty sky cost two lookups instead of a full vertical walk.
     */
    private static BlockPos scanChunk(ServerPlayer player, ServerLevel level, ChunkAccess chunk, int chunkX, int chunkZ,
                                      ScanBand band) {
        if (isTwilight(level) && Twilight.hasLandmark(chunk)) {
            return null;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        boolean useHeightmaps = hasWaterTop(chunk);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                BlockPos spot = scanColumn(chunk, baseX + dx, baseZ + dz, band, useHeightmaps, cursor);
                if (spot != null && level.getWorldBorder().isWithinBounds(spot) &&
                        !isIgnoredBiome(player, chunk, spot)) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** 用命中请求腾出的名额异步提升至 FULL，等待期间不再派发候选。 */
    private static void prepareLanding(Search search, ServerLevel level, BlockPos ground, int attempt) {
        search.landing = true;
        WAITING.remove(search);
        releaseAllTickets(search);
        ChunkPos pos = new ChunkPos(ground);
        ChunkConsumer complete = (chunk, delivered) -> {
            ServerPlayer player = currentPlayer(search);
            if (currentLevel(search, player) != level) {
                cancel(search);
            } else if (!delivered || !level.getWorldBorder().isWithinBounds(ground) ||
                    isIgnoredBiome(player, chunk, ground) || !isLandable(chunk, ground) ||
                    (isTwilight(level) && (Twilight.hasLandmark(chunk) ||
                            isIgnoredBiome(player, level.getBiome(ground.above())))) ||
                    !isExposedSurface(chunk, ground) ||
                    !hasRoomAbove(chunk, ground.getX(), ground.getY(), ground.getZ(), new BlockPos.MutableBlockPos())) {
                        search.retryLanding(ground, delivered);
                    } else {
                        finish(search, player, level, ground, attempt);
                    }
        };
        requestChunk(search, level, pos, ChunkStatus.FULL, complete);
    }

    private static void finish(Search search, ServerPlayer player, ServerLevel level, BlockPos groundPos, int attempt) {
        if (!SEARCHES.remove(search.playerId, search)) {
            return;
        }
        WAITING.remove(search);
        releaseAllTickets(search);
        search.logStats("success");
        long tookSec = Math.round((System.currentTimeMillis() - search.startMillis) / 1000.0D);
        if (CTNHCore.LOGGER.isDebugEnabled()) {
            CTNHCore.LOGGER.debug("[RTP] {}: FINISHED at [{}, {}, {}] candidate={} scanned={} took={}s",
                    search.playerId, groundPos.getX(), groundPos.getY(), groundPos.getZ(), attempt + 1, search.scanned,
                    tookSec);
        }

        keepChunkResident(level, new ChunkPos(groundPos));

        TeleportPos foundPos = new TeleportPos(level.dimension(), groundPos.above());
        player.sendSystemMessage(rtpFound.translate(
                search.scanned,
                tookSec,
                foundPos.getPos().getX(),
                foundPos.getPos().getZ()));
        search.playerData.rtpTeleporter.teleport(player, ignored -> foundPos).runCommand(player);
    }

    /** Adds a short-lived FULL ticket so the teleport finds an already generated chunk. */
    private static void keepChunkResident(ServerLevel level, ChunkPos pos) {
        ServerChunkCache cache = (ServerChunkCache) level.getChunkSource();
        DistanceManager distanceManager = ((ServerChunkCacheAccessor) (Object) cache).getDistanceManager();
        distanceManager.addTicket(RTP_KEEP_TICKET, pos, ChunkLevel.byStatus(ChunkStatus.FULL), Unit.INSTANCE);
    }

    private static void fail(Search search) {
        if (!SEARCHES.remove(search.playerId, search)) {
            return;
        }
        WAITING.remove(search);
        releaseAllTickets(search);
        search.logStats("failed");
        long tookSec = Math.round((System.currentTimeMillis() - search.startMillis) / 1000.0D);
        if (CTNHCore.LOGGER.isDebugEnabled()) {
            CTNHCore.LOGGER.debug("[RTP] {}: search failed after {} attempts ({} chunks attempted, took {}s)",
                    search.playerId, search.nextAttempt, search.attemptedChunks.size(), tookSec);
        }
        ServerPlayer player = search.server.getPlayerList().getPlayer(search.playerId);
        if (player != null) {
            player.sendSystemMessage(rtpFailed.translate()
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static ServerPlayer currentPlayer(Search search) {
        if (SEARCHES.get(search.playerId) != search) {
            return null;
        }
        return search.server.getPlayerList().getPlayer(search.playerId);
    }

    private static ServerLevel currentLevel(Search search, ServerPlayer player) {
        if (player == null || !player.level().dimension().equals(search.dimension)) {
            return null;
        }
        return search.server.getLevel(search.dimension);
    }

    private static void cancel(Search search) {
        if (SEARCHES.remove(search.playerId, search)) {
            releaseAllTickets(search);
            search.logStats("cancelled");
        }
        WAITING.remove(search);
    }

    private static void cancel(UUID playerId) {
        Search search = SEARCHES.get(playerId);
        if (search != null) {
            cancel(search);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        cancel(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        cancel(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SEARCHES.clear();
        WAITING.clear();
        REQUESTS.clear();
        averageLoadNanos = 0;
        recoveryTicks = 0;
        loadLimit = Integer.MAX_VALUE;
    }

    /** Vertical scan window, resolved once per search step. */
    private record ScanBand(int minY, int maxY) {}

    /** Chunk delivery callback: {@code delivered == false} means the generation never arrived. */
    @FunctionalInterface
    private interface ChunkConsumer {

        void accept(ChunkAccess chunk, boolean delivered);
    }

    private static final class Search {

        private final UUID playerId;
        private final MinecraftServer server;
        private final ResourceKey<Level> dimension;
        private final FTBEPlayerData playerData;
        private final int maxTries;

        /** RTP distance range, resolved once instead of on every resample iteration. */
        private final double minDistance;

        private final double maxDistance;

        /** Chunks this search already requested (implicitly: already failed ones), keyed by ChunkPos.asLong(). */
        private final LongSet attemptedChunks = new LongOpenHashSet();
        private final Map<TicketKey, Integer> tickets = new HashMap<>();
        private int scanned;
        private int rejected;

        private final long startNanos = System.nanoTime();
        private long queueNanos = -1;
        private long loadNanos;
        private long fullNanos;
        private int cacheHits;
        private int discarded;
        private int resamples;
        private boolean landing;

        private void markDispatched() {
            if (queueNanos < 0) {
                queueNanos = System.nanoTime() - startNanos;
                lastExpansionTick = server.getTickCount();
            }
        }

        private void logStats(String result) {
            if (CTNHCore.LOGGER.isDebugEnabled()) {
                long elapsed = System.nanoTime() - startNanos;
                CTNHCore.LOGGER.debug(
                        "[RTP] {} {} total={}ms firstDispatch={}ms cumulativeLoad={}ms full={}ms chunks={} hits={} discarded={}",
                        playerId, result, elapsed / 1_000_000, (queueNanos < 0 ? elapsed : queueNanos) / 1_000_000,
                        loadNanos / 1_000_000, fullNanos / 1_000_000, attemptedChunks.size(), cacheHits, discarded);
            }
        }

        private int nextAttempt;
        private int inFlight;

        /** A fallback scan owns the search until it finishes; it re-fills the window afterwards. */
        private boolean fallbackActive;
        private List<ChunkPos> fallbackNeighbors;
        private Candidate fallbackCandidate;
        private ScanBand fallbackBand;
        private int fallbackNext;
        private int fallbackPending;
        private int fallbackRunning;

        /** Tick when this search was started, used to report time-to-teleport. */
        private final long startMillis;

        private Search(UUID playerId, MinecraftServer server, ResourceKey<Level> dimension,
                       FTBEPlayerData playerData, int maxTries, double minDistance, double maxDistance) {
            this.playerId = playerId;
            this.server = server;
            this.dimension = dimension;
            this.playerData = playerData;
            this.maxTries = maxTries;
            this.minDistance = minDistance;
            this.maxDistance = Math.max(minDistance, maxDistance);
            this.startMillis = System.currentTimeMillis();
        }

        private int lastExpansionTick;
        private int targetWindow = 2;

        /** 旧请求已经撤票，保留尝试次数和去重记录，从小窗口重新采样。 */
        private void retryLanding(BlockPos ground, boolean delivered) {
            CTNHCore.LOGGER.debug("[RTP] {} FULL {} rejected: {}, remaining={}", playerId, ground,
                    delivered ? "landing changed" : "not delivered", maxTries - nextAttempt);
            landing = false;
            inFlight = 0;
            fallbackActive = false;
            fallbackRunning = 0;
            fallbackPending = 0;
            fallbackNeighbors = null;
            fallbackCandidate = null;
            resamples = 0;
            targetWindow = 2;
            rejected = 0;
            lastExpansionTick = server.getTickCount();
            if (nextAttempt >= maxTries) {
                fail(this);
            } else {
                WAITING.add(this);
            }
        }

        /** 排队时间不计入追加延迟；多人均分预算，余数由等待队列轮转。 */
        private int windowSize() {
            int players = Math.max(1, SEARCHES.size());
            int share = (maxGlobalInFlight() + players - 1) / players;
            int limit = Math.min(AsyncRtpManager.windowSize(), share);
            // 没有失败反馈时，慢生成不等于落点难找。最多追加一个探测，避免挤占生成线程。
            limit = Math.min(limit, 3 + rejected);
            targetWindow = Math.min(targetWindow, limit);
            // 慢区块拉长追加间隔。第四个请求之后，至少再等一秒才追加一个。
            int delay = (int) Math.min(30L, Math.max(EXPAND_AFTER_TICKS, averageLoadNanos / 100_000_000L));
            if (targetWindow >= 4) {
                delay = Math.max(20, delay);
            }
            int tick = server.getTickCount();
            if (!fallbackActive && queueNanos >= 0 && targetWindow < limit && inFlight >= targetWindow &&
                    tick - lastExpansionTick >= delay) {
                targetWindow++;
                lastExpansionTick = tick;
            }
            return targetWindow;
        }

        private boolean canDispatch() {
            if (landing || SEARCHES.get(playerId) != this || inFlight + fallbackRunning >= windowSize()) {
                return false;
            }
            return fallbackActive ? fallbackRunning < fallbackConcurrency() && fallbackNext < fallbackNeighbors.size() :
                    nextAttempt < maxTries || inFlight == 0;
        }
    }

    private record Candidate(BlockPos pos, int attempt) {}
}
