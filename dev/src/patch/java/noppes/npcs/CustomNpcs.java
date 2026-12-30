/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.authlib.GameProfile
 *  net.minecraft.block.Block
 *  net.minecraft.block.BlockIce
 *  net.minecraft.block.BlockLeaves
 *  net.minecraft.block.BlockVine
 *  net.minecraft.client.Minecraft
 *  net.minecraft.command.ICommand
 *  net.minecraft.entity.SharedMonsterAttributes
 *  net.minecraft.entity.ai.attributes.RangedAttribute
 *  net.minecraft.nbt.NBTBase
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.util.EnumFacing
 *  net.minecraft.util.ResourceLocation
 *  net.minecraftforge.common.ForgeChunkManager
 *  net.minecraftforge.common.ForgeChunkManager$LoadingCallback
 *  net.minecraftforge.common.ForgeModContainer
 *  net.minecraftforge.common.MinecraftForge
 *  net.minecraftforge.common.capabilities.Capability
 *  net.minecraftforge.common.capabilities.Capability$IStorage
 *  net.minecraftforge.common.capabilities.CapabilityManager
 *  net.minecraftforge.common.util.FakePlayer
 *  net.minecraftforge.fml.common.Mod
 *  net.minecraftforge.fml.common.Mod$EventHandler
 *  net.minecraftforge.fml.common.ObfuscationReflectionHelper
 *  net.minecraftforge.fml.common.SidedProxy
 *  net.minecraftforge.fml.common.event.FMLInitializationEvent
 *  net.minecraftforge.fml.common.event.FMLPreInitializationEvent
 *  net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent
 *  net.minecraftforge.fml.common.event.FMLServerStartedEvent
 *  net.minecraftforge.fml.common.event.FMLServerStartingEvent
 *  net.minecraftforge.fml.common.event.FMLServerStoppedEvent
 *  net.minecraftforge.fml.common.network.FMLEventChannel
 *  net.minecraftforge.fml.common.network.IGuiHandler
 *  net.minecraftforge.fml.common.network.NetworkRegistry
 */
package noppes.npcs;

import com.mojang.authlib.GameProfile;
import java.io.File;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import net.minecraft.block.Block;
import net.minecraft.block.BlockIce;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockVine;
import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommand;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.RangedAttribute;
import net.minecraft.nbt.NBTBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import noppes.npcs.AbilityEventHandler;
import noppes.npcs.CommonProxy;
import noppes.npcs.CustomEntities;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.LogWriter;
import noppes.npcs.ScriptItemEventHandler;
import noppes.npcs.ScriptPlayerEventHandler;
import noppes.npcs.ServerEventsHandler;
import noppes.npcs.ServerTickHandler;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.api.wrapper.ItemStackWrapper;
import noppes.npcs.api.wrapper.WrapperEntityData;
import noppes.npcs.api.wrapper.WrapperNpcAPI;
import noppes.npcs.command.CommandNoppes;
import noppes.npcs.config.ConfigLoader;
import noppes.npcs.config.ConfigProp;
import noppes.npcs.controllers.BankController;
import noppes.npcs.controllers.ChunkController;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.GlobalDataController;
import noppes.npcs.controllers.LinkedNpcController;
import noppes.npcs.controllers.MassBlockController;
import noppes.npcs.controllers.PixelmonHelper;
import noppes.npcs.controllers.PlayerDataController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.RecipeController;
import noppes.npcs.controllers.ScriptController;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.controllers.SpawnController;
import noppes.npcs.controllers.TransportController;
import noppes.npcs.controllers.data.Availability;
import noppes.npcs.controllers.data.MarkData;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.items.ItemScripted;
import noppes.npcs.rework.data.WorldSaveSession;
import noppes.npcs.rework.ai.AttackPriority;
import noppes.npcs.rework.ai.CommandRwAttack;
import noppes.npcs.rework.ai.CommandRwTarget;
import noppes.npcs.rework.nav.CommandRwPath;
import noppes.npcs.rework.entity.CollideSkip;
import noppes.npcs.rework.entity.CommandRwCollide;
import noppes.npcs.rework.core.CollisionGate;
import noppes.npcs.rework.core.CollisionWatcher;
import noppes.npcs.rework.core.CommandRwCore;
import noppes.npcs.rework.core.CommandRwMove;
import noppes.npcs.rework.entity.CommandRwData;
import noppes.npcs.rework.entity.DataShadow;
import noppes.npcs.rework.nav.PathFollowCache;
import noppes.npcs.rework.ai.TargetPrefilter;
import noppes.npcs.rework.diag.CommandRwDiag;
import noppes.npcs.rework.diag.ConfigDefaults;
import noppes.npcs.rework.diag.DiagChunkLoader;
import noppes.npcs.rework.diag.DiagEventCollector;
import noppes.npcs.rework.entity.CommandRwHitbox;
import noppes.npcs.rework.entity.HitboxTrack;
import noppes.npcs.rework.entity.CommandRwMount;
import noppes.npcs.rework.nav.CommandRwNav;
import noppes.npcs.rework.nav.NegativePathCache;
import noppes.npcs.rework.nav.FlightFollow;
import noppes.npcs.rework.nav.PathFollowSoft;
import noppes.npcs.rework.nav.PathDiagonal;
import noppes.npcs.rework.nav.PathResume;
import noppes.npcs.rework.nav.PathSearchMemo;
import noppes.npcs.rework.entity.RiderState;
import noppes.npcs.rework.formation.CommandRwSquad;
import noppes.npcs.rework.formation.SquadManager;
import noppes.npcs.rework.net.AssociatedPlayers;
import noppes.npcs.rework.net.CommandRwBlink;
import noppes.npcs.rework.far.CommandRwFar;
import noppes.npcs.rework.far.FarRegistry;
import noppes.npcs.rework.far.FarServer;
import noppes.npcs.rework.anim.AnimationHooks;
import noppes.npcs.rework.anim.BlendServer;
import noppes.npcs.rework.anim.CommandNpcAnim;
import noppes.npcs.rework.army.ArmyCommandService;
import noppes.npcs.rework.army.ArmyNet;
import noppes.npcs.rework.army.ArmyMarches;
import noppes.npcs.rework.army.ArmyTickets;
import noppes.npcs.rework.army.CommandRwArmy;
import noppes.npcs.rework.linked.CommandRwLinked;
import noppes.npcs.rework.linked.LinkedNet;
import noppes.npcs.rework.anim.ReloadServer;
import noppes.npcs.rework.script.AutoClasspath;
import noppes.npcs.rework.script.hooks.JavaLanguage;

@Mod(modid="customnpcs", name="CustomNpcs", version="1.12", acceptedMinecraftVersions="1.12, 1.12.1, 1.12.2")
public class CustomNpcs {
    public static final String MODID = "customnpcs";
    @ConfigProp(info="Whether scripting is enabled or not")
    public static boolean EnableScripting = true;
    @ConfigProp(info="Arguments given to the Nashorn scripting library")
    public static String NashorArguments = "-strict";
    @ConfigProp(info="Disable Chat Bubbles")
    public static boolean EnableChatBubbles = true;
    @ConfigProp(info="Navigation search range for NPCs. Not recommended to increase if you have a slow pc or on a server")
    public static int NpcNavRange = 32;
    @ConfigProp(info="Set to true if you want the dialog command option to be able to use op commands like tp etc")
    public static boolean NpcUseOpCommands = false;
    @ConfigProp
    public static boolean InventoryGuiEnabled = true;
    @ConfigProp
    public static boolean FixUpdateFromPre_1_12 = false;
    @ConfigProp(info="If you are running sponge and you want to disable the permissions set this to true")
    public static boolean DisablePermissions = false;
    @ConfigProp
    public static boolean SceneButtonsEnabled = true;
    @ConfigProp
    public static boolean EnableDefaultEyes = true;
    @ConfigProp(info="Rework M3.3 (R1): who steers an NPC mount carrying an NPC rider. 0 = original (rider overwrites the mount's path every tick), 1 = the mount steers itself unless only the rider has a path, 2 = the mount always steers")
    public static int RwMountSteering = 0;
    @ConfigProp(info="Rework M3.6: priority of the melee attack task against the movement task added after it (wander, moving path). 0 = original (same priority: a wandering NPC finishes its wander path before it starts attacking), 1 = attack before movement")
    public static int RwAttackPriority = 0;
    @ConfigProp(info="Rework M5-S S1: target search rejects candidates the NPC is certainly not hostile to (no guard target, faction not aggressive) before the line-of-sight raytrace. 0 = original order (raytrace first), 1 = hostility first, 2 = hostility first and (M5-S S2) the area query asks only for players when the NPC can target nothing else (no guard job, no companion guard, no AttackOtherFactions). Same targets are chosen; players that may be attacked keep the original order. Default 2 since 2026-10-07 (D-027)")
    public static int RwTargetPrefilter = 2;
    @ConfigProp(info="Rework M18 (before: M5.11): ground NPC path following (PathNavigateGround.isDirectPathBetweenPoints, asked every tick for every candidate point while an NPC follows a path) keeps what each block is for a path and shares it between all NPCs until any block changes, at most for 10 ticks; the original reads the same blocks many times. Same result: every 1024th answer is also asked from the original, and one difference (another mod changed the vanilla check) switches back to mode 3 until restart. 0 = original, 1 = shared blocks, 2 = verify (runs both, returns the original, counts mismatches; double cost, for test scenarios only), 3 = M5.11 (reuse node types within one call). Default 1")
    public static int RwPathFollowCache = 1;
    @ConfigProp(info="Rework M5.16 (D-031): World.getCollisionBoxes skips the entity query while no entity in the world can contribute a collision box. Entity.getCollisionBoundingBox() and Entity.getCollisionBox(Entity) both return null in vanilla, so only classes that override one of them contribute (boat, minecart, shulker, modded classes); such classes are counted conservatively per world. The query is skipped only when that count is 0 and the moving entity class does not override getCollisionBox(Entity). Same result. This needs the coremod patch of net.minecraft.world.World; without it the switch does nothing. 0 = original, 1 = skip when provably empty, 2 = verify (runs the query and counts entities that would have contributed). Default 1 since 2026-10-14 (D-032): idle-500 MSPT average 2.787 to 2.540 ms, p95 4.194 to 3.867, five repetitions per series with separated ranges, 0 mismatches in 945162 comparisons")
    public static int RwMoveBoxes = 1;
    @ConfigProp(info="Rework M5-K K14b (client): the 3D headwear layer (HeadWearType=1) skips the quads that sample only fully transparent texels of the NPC skin (41 percent of the CustomNPCs skins have no visible hat at all). The alpha test discards every fragment of such a quad. Texels exactly on a quad edge are ignored: a fragment exactly on the edge line could sample them in the original, so the result is not proven identical (0 differing pixels in 7 checked skin series). idle-500 frame p50 11.49 to 8.60 ms. Falls back to the original drawing with OptiFine, URL or player skins, textures with metadata, or when the alpha test is not active. 0 = original, 1 = skip transparent quads. Default 1 since 2026-10-21 (D-049, owner decision Q30)")
    public static int RwHeadwearSkip = 1;
    @ConfigProp(info="Rework M5-K K4 (client): the NPC name and title label is drawn from a display list recorded the second time the same text, colour and font settings are drawn, instead of one immediate-mode draw per character. The list holds the same GL commands with the same values; GlStateManager is kept in sync. The original drawing is used for the first draw of a text, for font renderer subclasses (font mods), with OptiFine, and for texts with the obfuscated, underline or strikethrough codes. 0 = original, 1 = display list. Default 1 since 2026-10-19 (D-032): idle-200 frame p50 6.556 to 6.100 ms, idle-50 2.164 to 2.025, three repetitions per series with separated ranges, 0 differing pixels")
    public static int RwLabelCache = 1;
    @ConfigProp(info="Rework M5-K K5 (client): level of detail L1. An NPC farther from the camera than this many blocks is drawn without the eye layer, name or chat bubbles, and with a flat hat layer instead of 3D headwear. 0 disables L1. Default 32 blocks")
    public static int RwLodStart = 32;
    @ConfigProp(info="Rework M5-V.2 (D-034): NPCs beyond the vanilla entity tracker range (64 blocks) are sent as light placeholders (position, rotation, look id, flags; about 16 bytes, about once per second, only when changed) over the rwfar channel to clients that ask for them, up to RwFarRange blocks and never beyond (view-distance - 1) * 16. Invisible NPCs and killed NPCs with a hidden body are never sent. Server: 0 = send nothing (original), 1 or 2 = send. Client: 0 = original (does not ask), 1 = ask for placeholders and draw them as impostors beyond the tracker range (L3, M5-V.5), 2 = also draw tracked distant NPCs as impostors (M5-V.6). Default 2 since acceptance M5-V.8 on 2026-10-22 (D-035, D-051): at view distance 24 with 5,000 NPCs frame p95 is 9.188 ms original, 8.893 ms with 2 and 10.873 ms with 1 (L3 without L2, not recommended on a client); rwfar code 91.5 us per tick per player, 0 B/s idle, about 0.5 KB/s while walking. Existing configs keep their value")
    public static int RwFarView = 2;
    @ConfigProp(info="Rework M5-V.2: largest distance in blocks (Chebyshev, as the vanilla tracker) at which the server sends far NPC placeholders; limited by (view-distance - 1) * 16. 16..1024")
    public static int RwFarRange = 384;
    @ConfigProp(info="Rework M5-V.4 (client, D-046): side in texels of the impostor atlas for far NPCs (one strip of 8 views of 32 x 64 texels per look, 4 mipmap levels). 1024 = 42 looks (about 5 MB VRAM), 2048 = 168 looks (about 21 MB), 4096 = 672 looks (about 85 MB); other values mean 2048, and the size is lowered to the GPU limit. Used only with RwFarView >= 1")
    public static int RwImpostorAtlas = 2048;
    @ConfigProp(info="Rework M5-V.6 (client): with RwFarView=2, a tracked NPC farther from the camera than this many blocks is drawn as an impostor from the atlas instead of the model (level L2); it switches back to the model 4 blocks closer (hysteresis). Only standing, visible, living NPCs that do not ride and are not ridden; until the look is baked the model is drawn. Tracked NPCs that vanilla does not draw because of their render distance (NPCs without a hitbox, beyond about 38 blocks at render distance 8) are also drawn as impostors, up to the fog end. 8..512, default 56")
    public static int RwImpostorStart = 56;
    @ConfigProp(info="Rework M5-V.7 (client, D-050): far NPC impostors (RwFarView levels L2 and L3) while an OptiFine shader pack is active. 0 = off: with a shader pack the client draws every NPC as the original model and draws no impostors (the impostors would be drawn by the block entity shader program, and shadow passes call the entity rendering again). 1 = draw impostors also with shaders, but never in the shadow pass. Without OptiFine or without a shader pack this setting has no effect. Default 0")
    public static int RwFarShaders = 0;
    @ConfigProp(info="Rework M5-K K12 (client, D-052): the box used for frustum culling and by occlusion mods such as Entity Culling encloses the NPC model (arms, lying body, part scales) and is never smaller than the hitbox, so the original never draws an NPC this box would cull. An NPC without a hitbox (width 0.00001) gets the render distance it would have with a hitbox (64 instead of 38.4 blocks for Size 5 at render distance 8); the render distance of an NPC with a hitbox is unchanged. 0 = original (hitbox), 1 = model box. Default 1 since 2026-10-22 (D-052)")
    public static int RwRenderBox = 1;
    @ConfigProp(info="Rework M5.14 (S16): the NPC keeps its own EntityDataManager keys (Attacking, IsDead, Walking, FactionData) in plain fields refreshed by notifyDataManagerChange, and reads them from there. Every write to a data manager value calls that hook after storing the value (EntityDataManager.set and setEntryValues), so the field always equals the stored value. Same result; it avoids a read lock and a HashMap lookup per read (EntityDataManager.get is 11.6 percent of the server thread in idle-500). 0 = original, 1 = read from the fields, 2 = verify (reads the data manager, compares with the field, counts mismatches). Default 1 since 2026-10-10 (D-032)")
    public static int RwDataShadow = 1;
    @ConfigProp(info="Rework M18: the synched values of every entity (health, flags, air) are read from an array by their number instead of a HashMap behind a read lock, NPCs remember their attribute instances, and an NPC does not look for its team when the scoreboard has none. Same objects, same result. Needs the coremod patch of EntityDataManager; without it only the last two work. 0 = original, 1 = on, 2 = verify (reads the original, compares, counts mismatches)")
    public static int RwEntityTable = 1;
    @ConfigProp(info="Rework M18: the search for entities near an entity (pushing in a crowd, collide events) keeps the boxes of a crowded chunk section side by side and tests those first; only entities whose box touches the searched box are then looked at the original way. Same entities in the same order. Needs the coremod patches of Chunk, Entity and ClassInheritanceMultiMap; without them the switch does nothing. 0 = original, 1 = on, 2 = verify (runs both, uses the original, counts mismatches)")
    public static int RwCrowdIndex = 1;
    @ConfigProp(info="Rework M18: blocks around an entity on the server. The chunks a world was just asked for stay at hand (every change of the loaded chunks forgets them), and the block boxes for a movement look up the chunk once per column instead of once per block. Same boxes in the same order. Needs the coremod patches of World, ChunkProviderServer and BlockStateContainer; without them the switch does nothing. 0 = original, 1 = on, 2 = verify (runs both, uses the original, counts mismatches)")
    public static int RwBlockReads = 1;
    @ConfigProp(info="Rework M5.17 (S14c): the path search (PathFinder.findPath) evaluates the path node type of each block position once per search and reuses it; the original evaluates the same positions several times because every node checks its neighbours and the neighbourhoods overlap. Same result (same memoised method and same invariants as M5.11). 0 = original, 1 = reuse node types during a search, 2 = verify (every evaluation is computed and compared with the memoised one; no saving, for test scenarios only). Default 1 since 2026-10-10 (D-032)")
    public static int RwPathSearchMemo = 1;
    @ConfigProp(info="Rework M5.6 (S5): after a path search that found no complete path to the target, the same NPC does not search for (almost) the same target again for 20 ticks. M5.9 measured that a visible but unreachable target costs 51 percent of the tick in path searching, 180 microseconds per search, because the vanilla A* spends its whole 200 node budget when it cannot reach the goal. This CHANGES BEHAVIOUR: if a path opens in the meantime, the NPC reacts up to 20 ticks later, so it is a behaviour switch (D-007). 0 = original, 1 = skip repeated failed searches, 2 = verify (searches anyway, answers with the original, counts how often the cached answer would have differed). Default 1 since 2026-10-16 by user decision (Q21, D-037): nedosegljiva-500 MSPT average 17.854 to 14.462 ms, allocation 292 to 135 MB/s")
    public static int RwPathNegCache = 1;
    @ConfigProp(info="Rework M4.10 (D-084): continue a partial path and reach a goal beyond the navigation range for walking and flying NPCs. The vanilla path search accepts only nodes whose path from the NPC is shorter than the range (FOLLOW_RANGE = NpcNavRange, 32), so a goal 48 blocks away gets no path at all, and an NPC that walks to the end of a partial path stops there. With 1 the navigator searches towards a point on the line to the goal (range minus 4 blocks, Manhattan) when the goal is out of range, and when a path that did not end at the goal is finished it searches again from where the NPC stands; it stops when a path ends at the goal, when a new path does not end at least 1 block closer to the goal, after 16 resumes per command, or when the path is cleared (stuck, script, attack target). The negative path cache (RwPathNegCache) is not applied to a resume search. This CHANGES BEHAVIOUR: a command that ended without a path or before the goal now brings the NPC to the goal. 0 = original, 1 = continue. Default 0")
    public static int RwPathResume = 0;
    @ConfigProp(info="Rework M4.17 (D-085): line of sight when a flying NPC follows its path. The vanilla flying navigator treats every later path point at the same height as directly reachable (its check never reads a block), so the NPC flies straight at the last point of that height, around a corner or through a wall, and its move helper waits in front of the wall. With 1 a path point counts as directly reachable only when it is at most 6 blocks away and the NPC hitbox (shrunk by 0.05 blocks) moved from where the NPC is to that point in steps of at most 0.5 blocks does not hit a block; otherwise the NPC keeps flying to the earlier path point. This CHANGES BEHAVIOUR: a flying NPC follows its path around obstacles. 0 = original, 1 = line of sight. Default 0")
    public static int RwFlyLineOfSight = 0;
    @ConfigProp(info="Rework M4.13 (S15): softer path following for walking NPCs, as in Minecraft 1.21.1. Every tick the vanilla 1.12 navigator checks, from the last path point at the same height backwards, whether the NPC can walk straight to that point (it reads the blocks of the whole box between them) and skips to the first one it can; this cuts corners and costs about a third of the tick in large fights. With 1 the NPC moves on to the next path point when it reaches the current one (same distance as vanilla), or when it is within 2 blocks of the current point, the next point is closer and the NPC has already passed the current point; no blocks are read for this. Path points of doors and danger (fire, cactus) are never skipped. Stuck detection is unchanged. This CHANGES BEHAVIOUR: a walking NPC goes from path point to path point instead of cutting corners in a straight line. Flying NPCs are not affected. 0 = original, 1 = soft following. Default 0")
    public static int RwPathFollowSoft = 0;
    @ConfigProp(info="Rework M4.11: safe level diagonals for walking NPCs, sqrt(2) step cost and octile heuristic. Full hitbox, both sides and solid support must be clear of doors, water and danger. Cardinal steps, priorities, range and 200-node budget unchanged. CHANGES BEHAVIOUR. 0 = original, 1 = ground diagonals. Default 0")
    public static int RwPathDiagonal = 0;
    @ConfigProp(info="Rework M5.12 (S4): an NPC without enabled scripts skips the collide area query (every 4th tick) when nothing listens for NpcEvent.CollideEvent on the CustomNPCs event bus; with no script and no listener the original query has no effect. Listeners are checked on every call. 0 = original, 1 = skip without an observer, 2 = verify (original, counts calls and events that would be skipped). Default 1 since 2026-10-09 (D-032)")
    public static int RwCollideSkip = 1;
    @ConfigProp(info="Rework M5.13 (S7): recipients of the eye blink packet (every NPC blinks about once every 140 ticks) are found by walking world.playerEntities with the same selection the vanilla area query makes, instead of scanning every loaded chunk in a 160 block cube (about 441 chunks). Same recipients. 0 = original, 1 = walk playerEntities, 2 = verify (runs both, sends by the original list, counts mismatches; double cost, for test scenarios only). Default 1 since 2026-10-10 (D-032)")
    public static int RwBlinkRecipients = 1;
    @ConfigProp(info="Rework M7: allow NPC Baritone as an optional navigation backend for NPCs with RwNavBackend=1 in NBT. 0 = original vanilla navigation, 1 = permit opt-in NPCs")
    public static int RwNavBackend = 0;
    @ConfigProp(info="Rework M3.8 (R6): honour per-NPC hitbox modes (NBT RwHitboxMode: 1 = solid, cannot be moved by entity pushing; 2 = smart, push strength by hitbox size and shield). With 1, an NPC carrier ridden only by NPCs is pushed too, with the mass of carrier and riders (D-028). 0 = original vanilla pushing for every NPC, 1 = honour the modes")
    public static int RwHitbox = 0;
    @ConfigProp(info="Rework M3.8: in smart mode an entity holding a shield counts as this percent of its mass (200 = twice as hard to push)")
    public static int RwHitboxShieldWeight = 200;
    @ConfigProp(info="Rework M3.8: extra shield items for smart hitbox, comma separated registry names (mod:item). Items extending ItemShield or named *shield*, *buckler*, *pavise* are detected automatically")
    public static String RwHitboxShieldItems = "";
    @ConfigProp(info="Rework M6.2 (D-090): compiler classpath for scripts with ScriptLanguage=Java (NPC, player, forge, block, door and item scripts; server side, trusted script authors only; needs a JDK 8 with javac). auto (P5) = built from this exact runtime: every game, Forge and mod file of the game class loader, and in production a once-generated jar of the game classes with their runtime (SRG) names under customnpcs-java/. Otherwise a file that holds the classpath or the classpath itself; it must contain the CustomNPCs API and the game classes of this exact runtime. Empty = Java is not offered and a Java tab stops with a clear error; JS and the other languages are not affected. Default empty")
    public static String RwJavaClasspath = "";
    @ConfigProp(info="Rework M7.5 (D-095, Q194): animation script hooks for animated NPCs of the optional mod customnpcentities 0.7.0. With 1 the server calls the NPC script hooks animationStart, animationEvent (timed clip events such as hit or sound) and animationEnd, in JS and Java, at world tick end from an exact log of every action start, fired event and stop (P7a: the loaded class of the optional mod gets journal calls at class load; a mismatch leaves it original and the hooks off). 2 = also the idle, walk and death layers (event source idle/walk/death, server clocks of the optional mod, hooks only). 1 and 2 also enable IAnimator.blendTo (P7b): the server sends the blend on its own channel rwanim and a client with 1 or 2 moves from its last drawn pose to the new clip (the client class of the optional mod gets a pose call at class load; otherwise the clip just plays). Without the optional mod nothing is tracked. Read at startup. 0 = original (no listener, no hooks, class untouched), 1 = action hooks, 2 = action and layer hooks. Default 0")
    public static int RwAnimHooks = 0;
    @ConfigProp(info="Rework M16 (Q444): built-in animation core. With 1 an NPC with NBT RwRig (a model with bones: humanoid, knight, skeleton_warrior, ogre, troll, warg, giant_spider, cave_bear, or one from customnpcs/rigs/) is drawn as that model and animated: idle and walk loops, hurt and death clips, and action clips started by /rwrig play, scripts (noppes.npcs.rework.anim.Animators.of(npc), noppes.npcs.rework.rig.RigApi) or the clip queue. Timed clip events hit, sound, lunge and heal act on the server; every event also calls the script hook animationEvent (and animationStart/animationEnd). The own clips of an NPC are kept in its NBT (RwRig.Clips), so a clone carries them. The server sends clip starts on channel rwrig. Read at startup; client and server should match. 0 = original: RwRig is kept in NBT but not drawn, played or sent. Default 0")
    public static int RwAnimCore = 0;
    @ConfigProp(info="Rework M16.6: readable clone files only. 1 writes versioned UTF-8 JSON with descriptive sections, frozen defaults, script lines and typed unknown data; explicit overwrite of a legacy file keeps its exact bytes in .json.v0.bak. Both formats are read at 0 and 1. 0 writes the original clone format. The original mod cannot read the new format: restore backup or save at 0 before rollback. Independent of RwAnimCore. Q484: on by default; a config written earlier keeps its value. Default 1")
    public static int RwReadableClones = 1;
    @ConfigProp(info="Rework M14 (client): draw the twelve main parts of an ordinary CNPC player model in one draw call. Requires OpenGL 3.2 compatibility and ARB_gpu_shader5. Uses the original renderer with OptiFine, unsupported render states or NPC models, and on batch failure. 0 = original renderer. Default 1")
    public static int RwNpcInstancing = 1;
    @ConfigProp(info="Rework M17 (client): draw all NPCs of a frame together. Models, armour, held items, eyes and names are collected on the CPU and sent in a few draw calls instead of about a hundred per armed NPC; the picture stays the same. Needs OpenGL 3.3 with base instance; steps aside with OptiFine or when the engine patch did not apply. Speech bubbles, elytra, Armourer's Workshop skins and unknown layers of other mods are drawn the original way. 0 = every NPC on its own (then RwNpcInstancing applies). Default 1")
    public static int RwNpcScene = 1;
    @ConfigProp(info="Rework M14.5 (client): equipment level of detail. NPCs farther than this many blocks from the camera are drawn without held items (RwGearLodMode=1) or without held items and armour (RwGearLodMode=2); nearer NPCs and impostors keep everything. Saves frame time with large armed armies. CHANGES THE LOOK. 0 = original (all equipment at every distance). Default 0")
    public static int RwGearLodStart = 0;
    @ConfigProp(info="Rework M14.5 (client): what RwGearLodStart leaves out beyond its distance. 1 = held items and shields (armour stays), 2 = held items, shields and armour. Default 1")
    public static int RwGearLodMode = 1;
    @ConfigProp(info="Rework (13. 12. 2026): seconds a dead body (Respawn setting \"Dead body\" of an NPC) lies on the ground before it is removed; 0 = it stays until killed with /kill @e[type=customnpcs:corpse]. Bodies have no AI, collision or hitbox. Default 600")
    public static int RwCorpseSeconds = 600;
    @ConfigProp(info="Rework (13. 12. 2026): most dead bodies loaded in one world; when one more falls the oldest is removed. 0 = no limit. Default 300")
    public static int RwCorpseMax = 300;
    @ConfigProp(info="Rework M19: with RwArmies=1, members of an army (same army name) fight like a medieval army as soon as they meet an enemy: they charge, fight man against man with cuts, thrusts, blocks, kicks and falls, the rear ranks keep their distance and step into gaps, flanks go round, archers shoot volleys over the others, riders go through and come again; with battle sounds, horns, flying pieces of armour. Strength, delay, range and scripts of the NPC stay. The moves are in assets/rwbattle/moves.animation.json, own ones in customnpcs/battle/moves.animation.json (/rwbattle reload). NPCs without an army are not touched. Read at startup; client and server should match. 0 = original fighting. Default 1")
    public static int RwBattle = 1;
    @ConfigProp(info="Rework M28: 1 = an NPC on a horse finds the way of a horse (wider than a man, over steps, hedges and water), gallops at his enemy, past him and round again, shoots while he circles, gets off before a house or dense wood and whistles for the horse afterwards, and rides home when it is over; 0 = the horse follows the path of a man on foot, as in the original. Default 1")
    public static int RwRiders = 1;
    @ConfigProp(info="Rework M19: 1 = an army member that falls in such a battle leaves its body on the field (RwCorpseMax and RwCorpseSeconds apply), 0 = only NPCs with the Respawn setting \"Dead body\". Default 1")
    public static int RwBattleBodies = 1;
    @ConfigProp(info="Rework M19 (client): men in such a battle are drawn as moving models up to this many blocks from the camera, farther ones as the still pictures of RwFarView=2. Default 128")
    public static int RwBattleModels = 128;
    @ConfigProp(info="Rework M19 (client): most pieces of armour, weapons, sparks and dust in the air or on the ground at once; 0 = none. Default 900")
    public static int RwBattleDebris = 900;
    @ConfigProp(info="Rework M19 (client): loudness of battle sounds in percent (din, cries, horns, clashing); 0 = none of them. Default 100")
    public static int RwBattleSound = 100;
    @ConfigProp(info="Rework M19: one man in this many of an army carries a banner in the colour and with the arms of his faction, on the march and in battle; it falls with him. The server chooses the men, the client draws the banners. 0 = no banners. Default 24")
    public static int RwBattleBanners = 24;
    @ConfigProp(info="Rework M36 (server): NPCs use the shield in their left hand: down in peace, raised before an enemy, over the head under arrows; it stops shots and blows from the front until heavy weapons beat it aside. 0 = a shield is only for looks, as in the original. Default 1")
    public static int RwShields = 1;
    @ConfigProp(info="Rework M19: arrows shot in a battle of armies that stay visible in the ground for two minutes. They are pictures drawn together, no entities (they cannot be picked up; NPC arrows never can). The server needs a value above 0 to send them, the client keeps this many. 0 = arrows stay entities for a minute as in the original. Default 1500")
    public static int RwBattleArrows = 1500;
    @ConfigProp(info="Rework M19 (client): 1 = small dark red drops fly where a blade cuts, 0 = none. Default 1")
    public static int RwBattleBlood = 1;
    @ConfigProp(info="Rework M19 (client): 1 = NPCs with helmets of Epic Knights share one model per helmet; that mod builds a new one for every NPC in every frame, which costs most of the FPS and never frees its memory. 0 = original. Default 1")
    public static int RwArmorModels = 1;
    @ConfigProp(info="Rework M20: 1 = NPCs climb ladders: ordinary NPCs on their paths, marching armies and men in battle go up and down hand over hand, keep their distance to the one above, open wooden hatches and step onto the wall. Ladders of other mods count too, vines do not. 0 = original (an NPC only slides up a ladder it happens to push against). Read at startup. Default 1")
    public static int RwClimb = 1;
    @ConfigProp(info="Rework M20: with RwArmies=1, a member of an army whose weapon is a ladder (the block, or any item named Ladder, Lestev or Lojtra) carries a long siege ladder: when a wall of 3 to 12 blocks cuts the army off from its goal or its enemies, or saves it a long way round, he runs to the wall and raises it, and the others climb it. Defenders on the wall can throw it down. No blocks are placed. The number is the most ladders one army has standing at a time, 0 = none. Needs RwClimb=1. Default 12")
    public static int RwSiege = 12;
    @ConfigProp(info="Rework M12 (client): bounded asynchronous HTTP/HTTPS URL skins, four workers, size/time limits and bounded GPU uploads. 0 = original ImageDownloadAlt. Existing texture objects keep their loader until restart. Default 0")
    public static int RwSkinPipeline = 0;
    @ConfigProp(info="Rework M12.3 (client, only with RwSkinPipeline=1): disk cache of validated URL skins in customnpcs/cache/url-skins/v1, at most this many MiB; least recently used entries are removed first. Follows HTTP freshness: a fresh entry loads without a request, a stale or no-cache entry is checked with ETag/Last-Modified (304 keeps it), no-store is never written, 404/410 removes it, and a server error shows the stored skin unless it forbade that. A resource reload (F3+T) checks every entry with the server. A damaged entry is removed and downloaded again; an unwritable folder keeps the memory-only path. Read when the first URL skin loads. 0 = no disk cache. Default 256")
    public static int RwSkinDiskCacheMiB = 256;
    @ConfigProp(info="Rework M12.5 (client): skins of NPCs that use a player profile (skin type Player). 1 = profile textures are cached by player id, name and textures payload, so a changed profile shows its new skin at once, and a profile without a skin is tried again at most 15 s later even while the NPC stays in view (vanilla keeps such a result while it is looked at every frame). Skin images still load through the vanilla skin downloader. 0 = vanilla SkinManager cache. Default 0")
    public static int RwSkinProfileCache = 0;
    @ConfigProp(info="Rework M11.1 (Q297, Q299): armies. With 1 the server has the command /rwarmy (create, assign, unassign, list, info, remove; operators) and the script API noppes.npcs.rework.army.ArmyApi; the army register is saved with the world in data/rwarmies.dat and an NPC stores its army name in NBT RwArmy. An army is owned by a player (UUID) or a CustomNPCs faction. The channel rwarmy only answers snapshot requests. M11.3 adds move/stop/status: saved orders, companies of RwArmyCompany ground members sharing one army path, and join orders for stragglers. Long paths and chunk tickets are later packages. Read at startup. 0 = original: no command, the API changes nothing, the register is not loaded; an RwArmy name already on an NPC is kept unchanged. Default 0")
    public static int RwArmies = 0;
    @ConfigProp(info="Enable the Command Staff for selecting NPCs, issuing formation moves and setting their orders. Match on client and server. Default 0")
    public static int RwCommandStaff = 0;
    @ConfigProp(info="Jaka's Builder Wand in Creative Tools. Building requires /fill permission. Match client and server. Disable on dedicated servers for clients without the item. Default 1")
    public static int RwBuilderWand = 1;
    @ConfigProp(info="Rework M26: the role Slave NPC, the slave whistle, the slave chest, the scaffold and the command /slave: crews that dig a mine, fell trees and build whole towns from previews. Registers one item and two blocks, so match client and server. Read at startup. 0 = none of it. Default 1")
    public static int RwSlaves = 1;
    @ConfigProp(info="Rework M26 (server): how fast slaves walk and work, in percent of their normal pace (25-400). Default 100")
    public static int RwSlavePace = 100;
    @ConfigProp(info="Rework M26 (server): 1 = the building sites, the mine and the paths of a crew at work stay loaded when no player is near. Default 1")
    public static int RwSlaveLoad = 1;
    @ConfigProp(info="Rework M47 (server): villages from world/customnpcs/villages that found and run themselves: a chief and his officers (smart NPCs) lead thralls at the herds, the fields, the mine and the building sites, and the village stays loaded. 0 = nobody leads and nothing stays loaded. Needs RwSlaves and RwSmart. Default 1")
    public static int RwVillage = 1;
    @ConfigProp(info="Rework M21 (server): the role Smart NPC, an NPC who plays like a player (needs the mod NPC Baritone), and the command /smart. 0 = the role does nothing. Default 1")
    public static int RwSmart = 1;
    @ConfigProp(info="Rework M21 (server): at most this many smart NPCs with a task keep their land loaded when no player is near. Default 24")
    public static int RwSmartMax = 24;
    @ConfigProp(info="Rework M21 (server): 1 = smart NPCs may also break what looks built by people. Default 0 = natural blocks and their own only")
    public static int RwSmartGrief = 0;
    @ConfigProp(info="Rework M23.2 (server): NPCs chosen with /rwquiet (citizens) compute five times more rarely while no player is within so many blocks and nobody fights near. 0 = never. Default 64")
    public static int RwQuietDistance = 64;
    @ConfigProp(info="Rework M21 (server): 1 = smart NPCs with the switch on in the editor talk through the Claude program logged in on this computer; 2 = all of them. What players say to them in chat is sent to Claude. Default 0 = off")
    public static int RwSmartClaude = 0;
    @ConfigProp(info="Rework M21 (server): the Claude program. Default claude")
    public static String RwSmartClaudeCommand = "claude";
    @ConfigProp(info="Rework M21 (server): the model for talk. Default claude-haiku-5-5")
    public static String RwSmartClaudeTalk = "claude-haiku-5-5";
    @ConfigProp(info="Rework M21 (server): the model for the council of a team. Default claude-sonnet-5-6")
    public static String RwSmartClaudePlan = "claude-sonnet-5-6";
    @ConfigProp(info="Rework M21 (server): at most this many questions to Claude in an hour. Default 60")
    public static int RwSmartClaudePerHour = 60;
    @ConfigProp(info="Rework M21: the language of smart NPCs, sl or en. Default sl")
    public static String RwSmartLanguage = "sl";
    @ConfigProp(info="Rework M27 (server): smart NPCs with a character from customnpcs/characters think with a Claude session of their own, lead armies and slaves and have anything drawn and built; the command /soul. Works only with RwSmartClaude=1: what players say to them is sent to Claude. 0 = plain smart NPCs. Default 1")
    public static int RwSoul = 1;
    @ConfigProp(info="Rework M27 (server): the model a character thinks with, unless its file names another. Default claude-sonnet-5-6")
    public static String RwSoulModel = "claude-sonnet-5-6";
    @ConfigProp(info="Rework M27 (server): the model of the architect who draws the buildings. Default claude-opus-5-6")
    public static String RwSoulArchitect = "claude-opus-5-6";
    @ConfigProp(info="Rework M27 (server): at most this many thoughts (turns) of all characters together in an hour. Default 240")
    public static int RwSoulPerHour = 240;
    @ConfigProp(info="Rework M27 (server): at most this many characters keep their mind open at the same time; each is a program of about 200 MB. Default 3")
    public static int RwSoulLive = 3;
    @ConfigProp(info="Rework M27: how many soldiers (NPC clones saved on the server) one character may call to arms at once on the word of his lord. 0 = none. Default 150")
    public static int RwSoulSoldiers = 150;
    @ConfigProp(info="Rework M27: speech with characters. Players hold a key (Y) and speak; the server writes it down with whisper.cpp and lets characters speak with Piper, two free programs in customnpcs/voice that run on the server itself; no sound leaves it. Match on client and server. 2 = both, 1 = only listening, 0 = no channel and no key. Default 2")
    public static int RwVoice = 2;
    @ConfigProp(info="Rework M27 (client): 1 = the microphone listens without a key while a character can hear you and the game is in front; begin with his name, then just talk. A short tap on the key (Y) turns it on and off and remembers it here; a small microphone beside the hotbar shows it. 0 = only while the key is held. Default 0")
    public static int RwVoiceOpen = 0;
    @ConfigProp(info="Rework M10.4 (server): keep only the newest N combat tracker entries per NPC to bound memory use in ongoing fights. Older hits no longer count for the best attacker and death message. 0 = original unbounded hit history during combat. Default 64")
    public static int RwCombatEntryCap = 64;
    @ConfigProp(info="Rework M11.2: with RwArmies=1, members of one army this close (blocks, horizontally, 1-512) are one cluster, the point of the army on a map. Read at startup. Default 48")
    public static int RwArmyClusterRadius = 48;
    @ConfigProp(info="Rework M11.2: with RwArmies=1, a cluster with at least this many members (1-1024) is a group; a smaller one is a straggler. The largest cluster is always the main one. Read at startup. Default 8")
    public static int RwArmyClusterMin = 8;
    @ConfigProp(info="Rework M11.3/Q298: with RwArmies=1, members per company (1-24). Only 8 has formation acceptance evidence. Stored with each move; a restart keeps its size. Default 8")
    public static int RwArmyCompany = 8;
    @ConfigProp(info="Rework M11.6 (Q301, Q349-Q353): with RwArmies=1, how many armies with an active move may hold chunk tickets at once (0-16). The tickets travel with the members (their chunks plus one ring, at most 49 chunks per army), so a march continues without a player nearby; after a restart an active move first holds the area of its saved last known position until its members are loaded. Further armies march without tickets until a slot is free. Tickets are released at arrival, block, stop and server stop. Read at startup. 0 = no tickets (M11.3 behaviour). Default 2")
    public static int RwArmyMaxMarches = 2;
    @ConfigProp(info="Rework M13.1 (Q380): 1 = a linked NPC keeps its own home, orientation, moving path and place on that path when its Linked NPC group data is applied; 0 = original behaviour, every member takes the orientation and path index of the NPC edited last, and a member with a path has its home moved to the first point of its own path. Position, rotation, RwArmy, RwNavBackend and RwFlightMode are never group data. Default 0")
    public static int RwLinkedOwnFields = 0;
    @ConfigProp(info="Rework M13.2 (Q389): 1 = Linked NPC groups pass on only their selected categories (appearance, name, stats, ai, inventory, advanced, scripts, transform; scripts off by default), keep the last version in <group>.json_prev for undo and spread transfers with RwLinkedBudget; removing a group also deletes its <group>.json and <group>.json_prev (Q459, the original kept the file and the group came back after a restart); adds the operator command /rwlinked, the boxes and undo button in Global, Linked NPCs and multiple selection in the wand list (channel rwlinked, both sides need 1). Read at startup. 0 = original: everything but scripts, at once, no undo, no command. Default 0")
    public static int RwLinkedGroups = 0;
    @ConfigProp(info="Rework M13.2 (Q391): with RwLinkedGroups=1, at most this many group transfers per server tick; a member over the budget waits for its next check, 20 ticks later. Transfers when a chunk loads are not limited. 0 = no limit. Default 50")
    public static int RwLinkedBudget = 50;
    @ConfigProp(info="Rework SaveGuard: stops entity duplication. An NPC riding a boat or horse is saved only by its vehicle (the original also saved it in its chunk, one more copy per reload); copies the world refuses as UUID duplicates (\"Keeping entity ... that already exists\") are dropped from the chunk on load instead of being saved again, for every entity type; CustomNPCs projectiles despawn after 6000 ticks (5 minutes) of loaded life and keep their stuck block and timers across reloads. 0 = original, 1 = guard on. Default 1")
    public static int RwSaveGuard = 1;
    public static long ticks;
    @SidedProxy(clientSide="noppes.npcs.client.ClientProxy", serverSide="noppes.npcs.CommonProxy")
    public static CommonProxy proxy;
    @ConfigProp(info="Enables CustomNpcs startup update message")
    public static boolean EnableUpdateChecker;
    public static CustomNpcs instance;
    public static boolean FreezeNPCs;
    @ConfigProp(info="Only ops can create and edit npcs")
    public static boolean OpsOnly;
    @ConfigProp(info="Default interact line. Leave empty to not have one")
    public static String DefaultInteractLine;
    @ConfigProp(info="Number of chunk loading npcs that can be active at the same time")
    public static int ChuckLoaders;
    public static File Dir;
    @ConfigProp(info="Enables leaves decay")
    public static boolean LeavesDecayEnabled;
    @ConfigProp(info="Enables Vine Growth")
    public static boolean VineGrowthEnabled;
    @ConfigProp(info="Enables Ice Melting")
    public static boolean IceMeltsEnabled;
    @ConfigProp(info="Normal players can use soulstone on animals")
    public static boolean SoulStoneAnimals;
    @ConfigProp(info="Normal players can use soulstone on all npcs")
    public static boolean SoulStoneNPCs;
    @ConfigProp(info="Type 0 = Normal, Type 1 = Solid")
    public static int HeadWearType;
    @ConfigProp(info="When set to Minecraft it will use minecrafts font, when Default it will use OpenSans. Can only use fonts installed on your PC")
    public static String FontType;
    @ConfigProp(info="Font size for custom fonts (doesn't work with minecrafts font)")
    public static int FontSize;
    public static FMLEventChannel Channel;
    public static FMLEventChannel ChannelPlayer;
    public static ConfigLoader Config;
    public static CommandNoppes NoppesCommand;
    public static boolean VerboseDebug;
    public static MinecraftServer Server;

    public CustomNpcs() {
        instance = this;
    }

    @Mod.EventHandler
    public void load(FMLPreInitializationEvent ev) {
        Channel = NetworkRegistry.INSTANCE.newEventDrivenChannel("CustomNPCs");
        ChannelPlayer = NetworkRegistry.INSTANCE.newEventDrivenChannel("CustomNPCsPlayer");
        Dir = new File(new File(ev.getModConfigurationDirectory(), ".."), MODID);
        Dir.mkdir();
        // M5.Z (D-055): privzete vrednosti stikal kode, preden jih prepise config; -Drwprivzeto=1
        // jih po nalaganju vrne (regresijski prehod), datoteke ne spremeni.
        ConfigDefaults rwDefaults = ConfigDefaults.capture(CustomNpcs.class);
        Config = new ConfigLoader(this.getClass(), ev.getModConfigurationDirectory(), "CustomNpcs");
        Config.loadConfig();
        String rwDefaultsLine = rwDefaults.apply(System.getProperty(ConfigDefaults.PROPERTY));
        if (rwDefaultsLine != null) {
            LogWriter.info(rwDefaultsLine);
        }
        String rwSetLine = rwDefaults.applySet(System.getProperty(ConfigDefaults.SET_PROPERTY));
        if (rwSetLine != null) {
            LogWriter.info(rwSetLine);
        }
        if (NpcNavRange < 16) {
            NpcNavRange = 16;
        }
        CustomItems.load();
        CapabilityManager.INSTANCE.register(PlayerData.class, new Capability.IStorage(){

            public NBTBase writeNBT(Capability capability, Object instance, EnumFacing side) {
                return null;
            }

            public void readNBT(Capability capability, Object instance, EnumFacing side, NBTBase nbt) {
            }
        }, PlayerData.class);
        CapabilityManager.INSTANCE.register(WrapperEntityData.class, new Capability.IStorage(){

            public NBTBase writeNBT(Capability capability, Object instance, EnumFacing side) {
                return null;
            }

            public void readNBT(Capability capability, Object instance, EnumFacing side, NBTBase nbt) {
            }
        }, WrapperEntityData.class);
        CapabilityManager.INSTANCE.register(MarkData.class, new Capability.IStorage(){

            public NBTBase writeNBT(Capability capability, Object instance, EnumFacing side) {
                return null;
            }

            public void readNBT(Capability capability, Object instance, EnumFacing side, NBTBase nbt) {
            }
        }, MarkData.class);
        CapabilityManager.INSTANCE.register(ItemStackWrapper.class, (Capability.IStorage)new Capability.IStorage<ItemStackWrapper>(){

            public NBTBase writeNBT(Capability capability, ItemStackWrapper instance, EnumFacing side) {
                return null;
            }

            public void readNBT(Capability capability, ItemStackWrapper instance, EnumFacing side, NBTBase nbt) {
            }
        }, () -> null);
        NetworkRegistry.INSTANCE.registerGuiHandler((Object)this, (IGuiHandler)proxy);
        // M5.16 (D-031): stevec entitet, ki lahko prispevajo trkalno skatlo, po svetovih.
        MinecraftForge.EVENT_BUS.register(CollisionWatcher.createEventHandler());
        // M5-V.2 (D-034): register NPC-jev po svetovih in kanal rwfar; brez HELLO klienta in z
        // RwFarView=0 se ne poslje nic. Klientska stran prek refleksije, kot harness spodaj.
        MinecraftForge.EVENT_BUS.register(FarRegistry.createEventHandler());
        FarServer.init();
        // SaveGuard: no riding-NPC double saves, no re-saved refused UUID duplicates.
        noppes.npcs.rework.entity.SaveGuard.setMode(RwSaveGuard);
        MinecraftForge.EVENT_BUS.register(noppes.npcs.rework.entity.SaveGuard.createEventHandler());
        // M7.5/P7a: only the switch registers the animation hook observer; 0 adds no listener.
        if (RwAnimHooks >= 1) {
            AnimationHooks.install(RwAnimHooks);
            // P7b: rwanim channel for IAnimator.blendTo; the client also gets its receiver.
            BlendServer.init();
            // P7c: /npcanim reload transaction on the same channel.
            ReloadServer.install();
            if (ev.getSide().isClient()) {
                try {
                    Class.forName("noppes.npcs.rework.anim.BlendClient").getMethod("install").invoke(null);
                } catch (ReflectiveOperationException e) {
                    LogWriter.error("RWANIM blend client not installed", e);
                }
            }
        }
        // The sounds and creatures of the built-in models: on every client, whatever the setting (see Entries).
        if (noppes.npcs.rework.core.Entries.here(RwAnimCore == 1)) {
            MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.rig.RigSounds());
            MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.rig.RigCreatures());
        }
        // M16: built-in animation core; nothing else registered with 0.
        if (RwAnimCore == 1) {
            noppes.npcs.rework.rig.RigNet.init();
            if (ev.getSide().isClient()) {
                try {
                    Class.forName("noppes.npcs.rework.rig.client.RigClient").getMethod("install").invoke(null);
                } catch (ReflectiveOperationException e) {
                    LogWriter.error("RWRIG client not installed", e);
                }
            }
        }
        // M19: battles of armies; nothing registered with 0.
        if (RwBattle == 1) {
            noppes.npcs.rework.battle.Battles.install();
            if (ev.getSide().isClient()) {
                try {
                    Class.forName("noppes.npcs.rework.battle.client.BattleClient").getMethod("install").invoke(null);
                } catch (ReflectiveOperationException e) {
                    LogWriter.error("RWBATTLE client not installed", e);
                }
            }
        }
        // M20: NPCs on ladders; nothing registered with 0.
        if (RwClimb == 1) {
            noppes.npcs.rework.climb.Climbs.install();
            if (RwSiege > 0) { noppes.npcs.rework.army.Siege.install(); }
        }
        // Siege ladder: the entity on both sides, its renderer on the client.
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.siege.SiegeRegistration());
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.siege.client.SiegeLadderRender").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWSIEGE renderer", e); }
        }
        // M22.4: the grappling hook, part of Varied Commodities.
        noppes.npcs.rework.hook.Hooks.install();
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.shield.Scutum.Registration());
        if (net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide().isClient()) {
            try { MinecraftForge.EVENT_BUS.register(Class.forName("noppes.npcs.rework.shield.client.ShieldClient").newInstance()); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        }
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.hook.client.HookClient").getMethod("install").invoke(null);
                Class.forName("noppes.npcs.rework.diag.HookHarness").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWHOOK client", e); }
        }
        // M24: guns, part of Varied Commodities.
        noppes.npcs.rework.guns.Guns.install();
        // M41: the staffs of Varied Commodities, each with a spell of its own.
        noppes.npcs.rework.staffs.Staffs.install();
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.guns.client.GunClient").getMethod("install").invoke(null);
                Class.forName("noppes.npcs.rework.staffs.client.StaffClient").getMethod("install").invoke(null);
                Class.forName("noppes.npcs.rework.diag.GunHarness").getMethod("install").invoke(null);
                Class.forName("noppes.npcs.rework.diag.SlaveHarness").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWGUNS client", e); }
        }
        // M11.8a/Q435: staff on every client, on a dedicated server only with the switch; no channel or action at 0.
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.army.ArmyStaff.Registration());
        // M29: the general staff, a view from the air to lead the armies.
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.general.GeneralStaff.Registration());
        if (ev.getSide().isClient()) { try { Class.forName("noppes.npcs.rework.general.client.GeneralClient").getMethod("install").invoke(null); } catch (ReflectiveOperationException e) { LogWriter.error("RWGENERAL client", e); } }
        // Dead body: the corpse entity on both sides, its renderer on the client.
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.corpse.Corpses.Registration());
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.corpse.client.CorpseRender").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWCORPSE renderer", e); }
        }
        // Clone mount (skeleton horse with its own texture) on both sides, its renderer on the client.
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.mount.CloneMounts.Registration());
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.mount.client.MountRender").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWMOUNT renderer", e); }
        }
        noppes.npcs.rework.builder.BuilderWand.install();
        noppes.npcs.rework.smart.Smart.install();
        noppes.npcs.rework.slave.Slaves.install();
        noppes.npcs.rework.village.Villages.install();
        noppes.npcs.rework.soul.Souls.install();
        if (RwAnimCore == 1) { noppes.npcs.rework.dragon.Dragons.install(ev.getSide().isClient()); }
        if (ev.getSide().isClient()) { try { Class.forName("noppes.npcs.rework.air.client.AirPose").getMethod("install").invoke(null); } catch (ReflectiveOperationException e) { LogWriter.error("RWAIR client", e); } }
        MinecraftForge.EVENT_BUS.register(new noppes.npcs.rework.commandstaff.CommandStaff.Registration());
        if (RwCommandStaff == 1) { noppes.npcs.rework.commandstaff.StaffNetwork.install(); }
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.builder.BuilderClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("Builder wand client", e); }
            if (RwSoul > 0) try {
                Class.forName("noppes.npcs.rework.soul.client.WindowClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWSOUL window client", e); }
            if (RwSoul > 0 && RwVoice > 0) try {
                Class.forName("noppes.npcs.rework.soul.client.VoiceClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWSOUL voice client", e); }
            try {
                Class.forName("noppes.npcs.rework.slave.client.SlaveClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWSLAVE client", e); }
            try {
                Class.forName("noppes.npcs.rework.army.ArmyStaffClient").getMethod("installModel").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("RWARMY staff model", e); }
            try {
                Class.forName("noppes.npcs.rework.commandstaff.StaffClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) { LogWriter.error("Command staff client", e); }
        }
        // M11.2 (Q299): the rwarmy channel exists only with the switch.
        if (RwArmies >= 1) {
            ArmyNet.init();
            noppes.npcs.rework.general.GeneralNet.init();
            if (ev.getSide().isClient()) {
                try {
                    Class.forName("noppes.npcs.rework.army.ArmyClient").getMethod("install").invoke(null);
                } catch (ReflectiveOperationException e) {
                    LogWriter.error("RWARMY client not installed", e);
                }
            }
        }
        // M13.2b (Q395): the rwlinked channel exists only with the switch.
        if (RwLinkedGroups == 1) {
            LinkedNet.init();
            if (ev.getSide().isClient()) {
                try {
                    Class.forName("noppes.npcs.rework.linked.LinkedClient").getMethod("install").invoke(null);
                } catch (ReflectiveOperationException e) {
                    LogWriter.error("RWLINKED client not installed", e);
                }
            }
        }
        if (ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.far.FarClient").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                LogWriter.error("RWFAR klient ni namescen", e);
            }
        }
        MinecraftForge.EVENT_BUS.register((Object)new ServerEventsHandler());
        MinecraftForge.EVENT_BUS.register((Object)new ServerTickHandler());
        MinecraftForge.EVENT_BUS.register((Object)new CustomEntities());
        MinecraftForge.EVENT_BUS.register((Object)proxy);
        NpcAPI.Instance().events().register((Object)new AbilityEventHandler());
        // M11.6: only with armies on, a wrapper first releases army tickets a crash left in forcedchunks.dat.
        ForgeChunkManager.setForcedChunkLoadingCallback((Object)this, noppes.npcs.rework.smart.Tickets.callback(RwArmies >= 1 ? ArmyTickets.callback(new ChunkController())
                : (ForgeChunkManager.LoadingCallback)new ChunkController()));
        proxy.load();
        // M5-K.0: klientski merilni harness, samo z -Drwharness=<navodilo>. Refleksija, da
        // dedicated server razreda s klientskimi tipi nikoli ne nalozi.
        String rwHarness = System.getProperty("rwharness");
        if (rwHarness != null && ev.getSide().isClient()) {
            try {
                Class.forName("noppes.npcs.rework.diag.ClientHarness")
                        .getMethod("install", String.class).invoke(null, rwHarness);
            } catch (ReflectiveOperationException e) {
                System.out.println("RWHARNESS-NAPAKA namestitev: " + e);
            }
        }
        ObfuscationReflectionHelper.setPrivateValue(RangedAttribute.class,
                (RangedAttribute)SharedMonsterAttributes.MAX_HEALTH, Double.MAX_VALUE, 1);
    }

    @Mod.EventHandler
    public void load(FMLInitializationEvent ev) {
        PixelmonHelper.load();
        ScriptController controller = new ScriptController();
        // M6.12: Java joins the existing language list only with RwJavaClasspath set.
        JavaLanguage.register(controller.languages, RwJavaClasspath);
        if (EnableScripting && controller.languages.size() > 0) {
            MinecraftForge.EVENT_BUS.register((Object)controller);
            MinecraftForge.EVENT_BUS.register((Object)new ScriptPlayerEventHandler().registerForgeEvents());
            MinecraftForge.EVENT_BUS.register((Object)new ScriptItemEventHandler());
        }
        ForgeModContainer.fullBoundingBoxLadders = true;
        new RecipeController();
        proxy.postload();
        new CustomNpcsPermissions();
    }

    @Mod.EventHandler
    public void setAboutToStart(FMLServerAboutToStartEvent event) {
        Availability.scoreboardValues.clear();
        Server = event.getServer();
        noppes.npcs.rework.rig.RigCreatureTransfer.start();
        // M11.1 (Q299): the army service reads its own copy, before any world or script loads.
        ArmyCommandService.setSwitch(RwArmies);
        ArmyCommandService.setClusters(RwArmyClusterRadius, RwArmyClusterMin);
        ArmyCommandService.setCompanySize(RwArmyCompany);
        ArmyTickets.setMaxMarches(RwArmyMaxMarches);
        // P5: build the auto Java classpath before the first tick, never on a script event.
        if (EnableScripting && AutoClasspath.isAuto(RwJavaClasspath)) {
            try {
                AutoClasspath.get();
            } catch (Exception e) {
                LogWriter.error("RWJAVA auto classpath failed; Java tabs report it, JS is unchanged", e);
            }
        }
        WorldSaveSession.begin(CustomNpcs.getWorldSaveDirectory());
        ChunkController.instance.clear();
        FactionController.instance.load();
        new PlayerDataController();
        new TransportController();
        new GlobalDataController();
        new SpawnController();
        new LinkedNpcController();
        new MassBlockController();
        ScriptController.Instance.loadCategories();
        ScriptController.Instance.loadStoredData();
        ScriptController.Instance.loadPlayerScripts();
        ScriptController.Instance.loadForgeScripts();
        ScriptController.HasStart = false;
        WrapperNpcAPI.clearCache();
        Set<ResourceLocation> names = Block.REGISTRY.getKeys();
        for (ResourceLocation name : names) {
            Block block = Block.REGISTRY.getObject(name);
            if (block instanceof BlockLeaves) {
                block.setTickRandomly(LeavesDecayEnabled);
            }
            if (block instanceof BlockVine) {
                block.setTickRandomly(VineGrowthEnabled);
            }
            if (!(block instanceof BlockIce)) continue;
            block.setTickRandomly(IceMeltsEnabled);
        }
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) {
        RecipeController.instance.load();
        new BankController();
        DialogController.instance.load();
        QuestController.instance.load();
        ScriptController.HasStart = true;
        ServerCloneController.Instance = new ServerCloneController();
        noppes.npcs.rework.diag.LinkedProbeDiagnostics.start();
    }

    @Mod.EventHandler
    public void stopping(FMLServerStoppingEvent event) {
        // P1 (Q241): merilne tickete sprosti, dokler so svetovi se nalozeni in pred zadnjim
        // shranjevanjem; po FMLServerStoppedEvent bi releaseTicket vrgel NPE.
        DiagChunkLoader.disable();
        // M11.6: army tickets likewise, before the last save.
        ArmyMarches.releaseTickets();
        noppes.npcs.rework.soul.Souls.stopping();
        noppes.npcs.rework.smart.Smart.stopping();
        noppes.npcs.rework.village.Villages.stopping();
        noppes.npcs.rework.slave.Slaves.stopping();
        noppes.npcs.rework.battle.Battles.clear();
        noppes.npcs.rework.climb.Climbs.clear();
    }

    @Mod.EventHandler
    public void stopped(FMLServerStoppedEvent event) {
        DiagEventCollector.disable();
        // M2.1d: merilni ticketi ne smejo prezivet zaustavitve serverja. Ce bi se zapisali
        // v forcedchunks.dat, bi naslednji zagon tiho tekel pod drugacnim pogojem meritve.
        DiagChunkLoader.disable();
        ArmyMarches.clear();
        noppes.npcs.rework.smart.Smart.stopped();
        noppes.npcs.rework.soul.Souls.stopped();
        noppes.npcs.rework.village.Villages.stopped();
        noppes.npcs.rework.slave.Slaves.stopped();
        noppes.npcs.rework.linked.LinkedUpdates.clear();
        noppes.npcs.rework.diag.LinkedProbeDiagnostics.stop();
        SquadManager.clear();
        HitboxTrack.stop();
        ReloadServer.stopped();
        noppes.npcs.rework.rig.RigCreatureTransfer.stop();
        if (!WorldSaveSession.end(30L, TimeUnit.SECONDS)) {
            LogWriter.error("CustomNPCs world save queue did not drain cleanly before shutdown");
        }
        ServerCloneController.Instance = null;
        Server = null;
        ItemScripted.Resources.clear();
    }

    @Mod.EventHandler
    public void serverstart(FMLServerStartingEvent event) {
        event.registerServerCommand((ICommand)NoppesCommand);
        // M2.1: instrumentacija je privzeto izklopljena in takrat sploh ni prijavljena na
        // event bus. Ukaz je registriran vedno, da jo je mogoce vklopiti brez zagona z
        // drugacnimi parametri; -Drwdiag=on jo vklopi ze pred prvim tickom.
        event.registerServerCommand((ICommand)new CommandRwDiag());
        event.registerServerCommand((ICommand)new noppes.npcs.rework.smart.CommandSmart());
        event.registerServerCommand((ICommand)new noppes.npcs.rework.soul.CommandSoul());
        if (RwSlaves == 1) { event.registerServerCommand((ICommand)new noppes.npcs.rework.slave.CommandSlave()); event.registerServerCommand((ICommand)new noppes.npcs.rework.village.CommandVillage()); }
        DiagEventCollector.enableIfRequestedByProperty();
        // M3.3: nacin krmiljenja nosilca iz configa; /rwmount ga med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwMount());
        RiderState.setMode(RwMountSteering);
        // M3.6: prioriteta napada pred gibanjem; /rwattack jo med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwAttack());
        AttackPriority.setMode(RwAttackPriority);
        // M5-S S1: predzavrnitev v iskalniku tarc; /rwtarget jo med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwTarget());
        TargetPrefilter.setMode(RwTargetPrefilter);
        // M5.11 (S14b): pomnjenje tipa vozlisca v sledenju poti; /rwpath ga med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwPath());
        // M5.12 (S4): onCollide brez opazovalca; /rwcollide ga med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwCollide());
        CollideSkip.setMode(RwCollideSkip);
        // M5.14 (S16): sencna polja CNPC kljucev; /rwdata jih med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwData());
        DataShadow.setMode(RwDataShadow);
        // M18: podatki bitij po stevilki, skatle v gneci in bloki; /rwfast jih med tekom preklopi.
        event.registerServerCommand((ICommand)new noppes.npcs.rework.core.CommandRwFast());
        event.registerServerCommand((ICommand)noppes.npcs.rework.live.CommandRwLive.start());
        event.registerServerCommand((ICommand)new noppes.npcs.rework.quiet.CommandRwQuiet());
        noppes.npcs.rework.quiet.Quiet.load(event.getServer());
        noppes.npcs.rework.core.EntityTable.setMode(RwEntityTable);
        noppes.npcs.rework.core.Crowd.setMode(RwCrowdIndex);
        noppes.npcs.rework.core.ChunkMap.setMode(RwBlockReads);
        // M5.15 (D-031): stanje coremoda; transformer ne spremeni nicesar.
        event.registerServerCommand((ICommand)new CommandRwCore());
        // M5.16 (D-031): preskok poizvedbe entitet za trke; /rwmove ga med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwMove());
        CollisionGate.setMode(RwMoveBoxes);
        PathFollowCache.setMode(RwPathFollowCache);
        NegativePathCache.setMode(RwPathNegCache);
        PathResume.setMode(RwPathResume);
        FlightFollow.setMode(RwFlyLineOfSight);
        PathFollowSoft.setMode(RwPathFollowSoft);
        PathDiagonal.setMode(RwPathDiagonal);
        PathSearchMemo.setMode(RwPathSearchMemo);
        // M5.13 (S7): prejemniki utripa oci; /rwblink jih med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwBlink());
        AssociatedPlayers.setMode(RwBlinkRecipients);
        // M5-V.2: posiljanje nadomestkov oddaljenih NPC-jev; /rwfar ga med tekom preklopi.
        event.registerServerCommand((ICommand)new CommandRwFar());
        FarServer.start(RwFarView, RwFarRange);
        // M4.14: formacije. Brez ukaza (ali klica iz skripte) paket ni prijavljen na event
        // bus in ne doda nobenega AI taska, zato je obnasanje brez ukaza enako originalu.
        event.registerServerCommand((ICommand)new CommandRwSquad());
        event.registerServerCommand((ICommand)new CommandRwNav());
        event.registerServerCommand((ICommand)new CommandRwHitbox());
        // P7c: only the switch adds the reload command.
        if (RwAnimHooks >= 1) { event.registerServerCommand((ICommand)new CommandNpcAnim()); }
        event.registerServerCommand(new noppes.npcs.rework.air.CommandRwAir());
        // M16: only the switch adds the rig command.
        if (RwAnimCore == 1) {
            event.registerServerCommand(new noppes.npcs.rework.rig.CommandRwRig());
            event.registerServerCommand(new noppes.npcs.rework.rig.CommandRwCreature());
            event.registerServerCommand(new noppes.npcs.rework.dragon.CommandRwDragon());
        }
        // M13.2: only the switch adds the linked group command.
        if (RwLinkedGroups == 1) { event.registerServerCommand((ICommand)new CommandRwLinked()); }
        // M11.1 (Q299): only the switch adds the army command.
        if (RwArmies >= 1) {
            event.registerServerCommand((ICommand)new CommandRwArmy());
            if (RwBattle == 1) { event.registerServerCommand(new noppes.npcs.rework.battle.CommandRwBattle()); }
            ArmyMarches.install(event.getServer());
        }
        EntityNPCInterface.ChatEventPlayer = new FakePlayer(event.getServer().getWorld(0), (GameProfile)EntityNPCInterface.ChatEventProfile);
        EntityNPCInterface.CommandPlayer = new FakePlayer(event.getServer().getWorld(0), (GameProfile)EntityNPCInterface.CommandProfile);
        EntityNPCInterface.GenericPlayer = new FakePlayer(event.getServer().getWorld(0), (GameProfile)EntityNPCInterface.GenericProfile);
    }

    public static File getWorldSaveDirectory() {
        return CustomNpcs.getWorldSaveDirectory(null);
    }

    public static File getWorldSaveDirectory(String s) {
        try {
            File dir = new File(".");
            if (Server != null) {
                if (!Server.isDedicatedServer()) {
                    dir = new File(Minecraft.getMinecraft().mcDataDir, "saves");
                }
                dir = new File(new File(dir, Server.getFolderName()), MODID);
            }
            if (s != null) {
                dir = new File(dir, s);
            }
            if (!dir.exists()) {
                dir.mkdirs();
            }
            return dir;
        }
        catch (Exception e) {
            LogWriter.error("Error getting worldsave", e);
            return null;
        }
    }

    static {
        EnableUpdateChecker = true;
        FreezeNPCs = false;
        OpsOnly = false;
        DefaultInteractLine = "Hello @p";
        ChuckLoaders = 20;
        LeavesDecayEnabled = true;
        VineGrowthEnabled = true;
        IceMeltsEnabled = true;
        SoulStoneAnimals = true;
        SoulStoneNPCs = false;
        HeadWearType = 1;
        FontType = "Default";
        FontSize = 18;
        NoppesCommand = new CommandNoppes();
        VerboseDebug = false;
    }
}
