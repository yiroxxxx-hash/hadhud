package fr.hadhud;

import fr.hadhud.HudData.FarmerEntry;
import fr.hadhud.HudData.Job;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.MelonBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.block.PumpkinBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardPlayerScore;
import net.minecraft.scoreboard.Team;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class HadHudMod implements ClientModInitializer {

	// ---------- Patterns (formats vus sur Hadaria) ----------
	// Actionbar : [Métier] Tu as gagné : 162540.00 ✹ 6.00 ❄ 416.00 EXP
	static final Pattern GAIN = Pattern.compile(
			"Tu as gagn[ée]\\s*:?\\s*([0-9][0-9.,]*)\\D+?([0-9][0-9.,]*)\\D+?([0-9][0-9.,]*)\\s*EXP",
			Pattern.CASE_INSENSITIVE);
	// Chat : "Tu es classé #2 avec 111,743 Rubis"
	static final Pattern CLASSE = Pattern.compile(
			"class[ée]\\s*#(\\d+)\\s*avec\\s*([0-9][0-9.,]*)\\s*Rubis", Pattern.CASE_INSENSITIVE);
	// Chat : "Dracarys ♦ 209,013 Rubis"
	static final Pattern FACT = Pattern.compile(
			"^(.+?)\\s+[^\\p{L}\\p{Nd}\\s]+\\s+([0-9][0-9.,]*)\\s*Rubis", Pattern.CASE_INSENSITIVE);
	// Menu "Mon métier" > "Mon profil"
	static final Pattern LVL = Pattern.compile("Niveau actuel\\s*:\\s*(\\d+)\\s*/\\s*(\\d+)");
	static final Pattern EXP = Pattern.compile(
			"Exp[ée]rience\\s*:\\s*([0-9][0-9.,]*)\\s*/\\s*([0-9][0-9.,]*)");
	static final Pattern POS = Pattern.compile("Position\\s*:\\s*#(\\d+)");
	static final Pattern PROFILE_RUBIS = Pattern.compile("Rubis\\s*:\\s*([0-9][0-9.,]*)");
	static final Pattern JOBNAME = Pattern.compile("M[ée]tier\\s*:\\s*(\\S.*)");
	// Menu "Classement des farmeurs" : "[#1] _OneWay (Francis)"
	static final Pattern HEAD = Pattern.compile("\\[#(\\d+)\\]\\s*(\\S+)\\s*(?:\\((.*?)\\))?");
	static final Pattern[] PERIOD_PATTERNS = {
			Pattern.compile("Cette semaine\\s*:\\s*([0-9][0-9.,]*)\\s*Rubis(?:.*?\\(#(\\d+)\\))?"),
			Pattern.compile("Aujourd.hui\\s*:\\s*([0-9][0-9.,]*)\\s*Rubis(?:.*?\\(#(\\d+)\\))?"),
			Pattern.compile("Ce mois\\s*:\\s*([0-9][0-9.,]*)\\s*Rubis(?:.*?\\(#(\\d+)\\))?")
	};

	// Scoreboard : "- Rubis: 553,730"
	static final Pattern SB_RUBIS = Pattern.compile("Rubis\\s*:\\s*([0-9][0-9.,]*)");

	static Pattern killP, cropP;

	// comptage des rubis via le scoreboard (fiable même si l'actionbar est renvoyée en boucle)
	static long sbRubis = -1;
	static boolean sbMode = false;
	static double lastR, lastM, lastE;
	static int sbCounter = 0;

	// debug
	static boolean debug = false, muting = false;
	static long lastOverlayAt = 0;
	static String lastChat = "";
	static long lastChatAt = 0;
	static long lastFactLineAt = 0;

	static KeyBinding kEdit, kReset, kFactions, kMenus, kPeriod, kDebug;

	static final Map<Integer, Long> tracked = new HashMap<>();
	static final Deque<String> queue = new ArrayDeque<>();
	static String awaiting = null;
	static int awaitTicks = 0, cooldown = 0, scanCounter = 0;

	@Override
	public void onInitializeClient() {
		Config.load();
		compilePatterns();

		kEdit = key("key.hadhud.edit", GLFW.GLFW_KEY_K);
		kReset = key("key.hadhud.reset", GLFW.GLFW_KEY_U);
		kFactions = key("key.hadhud.factions", GLFW.GLFW_KEY_J);
		kMenus = key("key.hadhud.menus", GLFW.GLFW_KEY_N);
		kPeriod = key("key.hadhud.period", GLFW.GLFW_KEY_M);
		kDebug = key("key.hadhud.debug", GLFW.GLFW_KEY_G);

		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (!overlay) onChat(msg); // l'actionbar passe par InGameHudMixin
		});
		ClientTickEvents.END_CLIENT_TICK.register(HadHudMod::tick);
		HudRenderCallback.EVENT.register(HudRenderer::render);

		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClient && entity instanceof LivingEntity
					&& !(entity instanceof PlayerEntity) && !(entity instanceof ArmorStandEntity)) {
				tracked.put(entity.getId(), System.currentTimeMillis());
			}
			return ActionResult.PASS;
		});
	}

	private static KeyBinding key(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(
				new KeyBinding(name, InputUtil.Type.KEYSYM, code, "category.hadhud"));
	}

	static void compilePatterns() {
		Config c = Config.get();
		killP = compile(c.killRegex);
		cropP = compile(c.cropRegex);
	}

	private static Pattern compile(String s) {
		if (s == null || s.isBlank()) return null;
		try {
			return Pattern.compile(s);
		} catch (PatternSyntaxException e) {
			System.err.println("[HadHUD] regex invalide : " + s);
			return null;
		}
	}

	// ---------- Messages (actionbar + chat serveur) ----------

	static String norm(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFC).replace('\u00a0', ' ').replace('\u202f', ' ');
	}

	static void dbg(String msg) {
		MinecraftClient c = MinecraftClient.getInstance();
		if (c.player == null) return;
		muting = true;
		try {
			c.player.sendMessage(Text.literal("[HadHUD] " + msg), false);
		} finally {
			muting = false;
		}
	}

	/** Actionbar (appelé par InGameHudMixin). */
	public static void onOverlay(Text t) {
		if (muting) return;
		try {
			String raw = norm(t.getString());
			long now = System.currentTimeMillis();
			if (debug) dbg("actionbar (+" + (now - lastOverlayAt) + " ms) : " + raw.replace("§", "&"));
			lastOverlayAt = now;
			Matcher g = GAIN.matcher(raw);
			if (g.find()) account(num(g.group(1)), num(g.group(2)), num(g.group(3)));
			countCustom(raw);
		} catch (Exception e) {
			System.err.println("[HadHUD] erreur actionbar : " + e);
		}
	}

	/** Chat (appelé par ChatHudMixin et par l'évènement Fabric ; les doublons rapprochés sont ignorés). */
	public static void onChat(Text t) {
		if (muting) return;
		try {
			String raw = norm(t.getString());
			long now = System.currentTimeMillis();
			if (raw.equals(lastChat) && now - lastChatAt < 250) return;
			lastChat = raw;
			lastChatAt = now;
			if (debug && (raw.contains("Rubis") || raw.contains("lassement"))) dbg("chat : " + raw);
			countCustom(raw);
			parseFactions(raw);
		} catch (Exception e) {
			System.err.println("[HadHUD] erreur chat : " + e);
		}
	}

	/** Un gain lu dans l'actionbar. */
	static void account(double money, double rub, double exp) {
		long now = System.currentTimeMillis();
		lastR = rub;
		lastM = money;
		lastE = exp;
		HudData.Session s = HudData.session;
		long hash = Double.hashCode(money) * 31L + Double.hashCode(rub) * 17L + Double.hashCode(exp);
		boolean dup = hash == s.lastGainHash && now - s.lastGainAt < Config.get().repeatWindowMs;
		s.lastGainHash = hash;
		s.lastGainAt = now;
		if (dup) return;
		if (sbMode && rub > 0) return; // ces gains sont comptés via la variation des rubis du scoreboard
		s.touch();
		s.money += money;
		s.rubis += rub;
		s.exp += exp;
	}

	/** Lit les rubis du scoreboard et en déduit les gains (argent / exp = ratio du dernier message). */
	static void pollScoreboard(MinecraftClient c) {
		if (++sbCounter % 5 != 0) return;
		Scoreboard sb = c.world.getScoreboard();
		ScoreboardObjective obj = sb.getObjectiveForSlot(1);
		if (obj == null) return;
		for (ScoreboardPlayerScore sc : sb.getAllPlayerScores(obj)) {
			String name = sc.getPlayerName();
			Team team = sb.getPlayerTeam(name);
			String line = norm(Team.decorateName(team, Text.literal(name)).getString());
			Matcher m = SB_RUBIS.matcher(line);
			if (!m.find()) continue;
			long v = digits(m.group(1));
			sbMode = true;
			if (sbRubis >= 0 && v > sbRubis) {
				long d = v - sbRubis;
				HudData.Session s = HudData.session;
				s.touch();
				s.rubis += d;
				if (lastR > 0) {
					s.money += d * lastM / lastR;
					s.exp += d * lastE / lastR;
				}
				if (debug) dbg("rubis scoreboard +" + d);
			}
			sbRubis = v;
			return;
		}
	}

	static void countCustom(String raw) {
		HudData.Session s = HudData.session;
		if (killP != null) {
			Matcher m = killP.matcher(raw);
			if (m.find()) {
				s.kills += amount(m);
				s.touch();
			}
		}
		if (cropP != null) {
			Matcher m = cropP.matcher(raw);
			if (m.find()) {
				s.crops += amount(m);
				s.touch();
			}
		}
	}

	private static int amount(Matcher m) {
		try {
			if (m.groupCount() >= 1 && m.group(1) != null) return (int) Math.max(1, Math.round(num(m.group(1))));
		} catch (Exception ignored) {
		}
		return 1;
	}

	static void parseFactions(String raw) {
		HudData.Factions f = HudData.factions;
		for (String line : raw.split("\\r?\\n")) {
			line = line.trim();
			if (line.isEmpty()) continue;
			long now = System.currentTimeMillis();
			if (line.toLowerCase().contains("classement farm")) {
				f.begin();
				lastFactLineAt = now;
				continue;
			}
			Matcher c = CLASSE.matcher(line);
			if (c.find()) {
				f.myRank = Integer.parseInt(c.group(1));
				f.myRubisLine = digits(c.group(2));
				f.updated = now;
				continue;
			}
			String l2 = line.replaceFirst("^[^\\p{L}\\p{Nd}]+", "");
			Matcher m = FACT.matcher(l2);
			if (m.find()) {
				if (now - lastFactLineAt > 3000) f.begin(); // nouvelle série (même sans en-tête)
				f.list.add(new HudData.Faction(m.group(1).trim(), digits(m.group(2))));
				lastFactLineAt = now;
				f.updated = now;
			}
		}
	}

	// ---------- Comptage cultures / monstres côté client ----------

	public static void onBlockBreak(BlockPos pos) {
		if (cropP != null) return;
		MinecraftClient c = MinecraftClient.getInstance();
		if (c.world == null) return;
		BlockState st = c.world.getBlockState(pos);
		Block b = st.getBlock();
		if (b instanceof CropBlock || b instanceof NetherWartBlock || b instanceof SugarCaneBlock
				|| b instanceof MelonBlock || b instanceof PumpkinBlock || b instanceof CocoaBlock
				|| b instanceof CactusBlock) {
			HudData.session.crops++;
			HudData.session.touch();
		}
	}

	static void trackKills(MinecraftClient c) {
		if (killP != null || tracked.isEmpty() || c.world == null) return;
		long now = System.currentTimeMillis();
		Iterator<Map.Entry<Integer, Long>> it = tracked.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Long> e = it.next();
			Entity en = c.world.getEntityById(e.getKey());
			if (en instanceof LivingEntity le && !le.isRemoved()) {
				if (le.isDead()) {
					HudData.session.kills++;
					HudData.session.touch();
					it.remove();
				} else if (now - e.getValue() > 15_000) {
					it.remove();
				}
			} else {
				// disparu juste après un coup : mort instantanée côté serveur
				if (now - e.getValue() < 4000) {
					HudData.session.kills++;
					HudData.session.touch();
				}
				it.remove();
			}
		}
	}

	// ---------- Tick : touches, lecture des menus ----------

	static void tick(MinecraftClient c) {
		if (c.player == null || c.world == null) return;

		trackKills(c);
		pollScoreboard(c);
		scanScreen(c);
		runQueue(c);

		while (kFactions.wasPressed()) {
			if (queue.size() < 4) queue.add(cmd(Config.get().topFarmCommand));
		}
		while (kMenus.wasPressed()) {
			if (queue.size() < 4) {
				queue.add(cmd(Config.get().jobsCommand));
				if (!Config.get().farmersCommand.isBlank()) queue.add(cmd(Config.get().farmersCommand));
			}
		}
		while (kPeriod.wasPressed()) {
			Config cfg = Config.get();
			cfg.period = Config.PERIODS[(cfg.periodIndex() + 1) % Config.PERIODS.length];
			cfg.save();
		}
		while (kDebug.wasPressed()) {
			debug = !debug;
			dbg("debug " + (debug ? "activé" : "désactivé"));
		}
		while (kReset.wasPressed()) {
			HudData.session.reset();
			tracked.clear();
			c.player.sendMessage(Text.literal("[HadHUD] Session réinitialisée"), true);
		}
		while (kEdit.wasPressed()) {
			c.setScreen(new HudEditorScreen());
		}
	}

	private static String cmd(String s) {
		return s.startsWith("/") ? s.substring(1) : s;
	}

	static void runQueue(MinecraftClient c) {
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (awaiting != null) {
			if (++awaitTicks > 80) awaiting = null;
			return;
		}
		if (queue.isEmpty() || c.currentScreen != null) return;
		String cmd = queue.poll();
		c.player.networkHandler.sendChatCommand(cmd);
		Config cfg = Config.get();
		if (cmd.equals(cmd(cfg.jobsCommand))) awaiting = "job";
		else if (!cfg.farmersCommand.isBlank() && cmd.equals(cmd(cfg.farmersCommand))) awaiting = "farmers";
		awaitTicks = 0;
		cooldown = 5;
	}

	static void scanScreen(MinecraftClient c) {
		if (!(c.currentScreen instanceof GenericContainerScreen gcs)) return;
		if (++scanCounter % 4 != 0) return;
		String title = gcs.getTitle().getString().toLowerCase();
		boolean isJob = title.contains("métier");
		boolean isFarm = title.contains("farmeur");
		if (!isJob && !isFarm) return;

		GenericContainerScreenHandler h = gcs.getScreenHandler();
		int n = h.getRows() * 9;
		boolean gotJob = false;
		List<FarmerEntry> found = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			ItemStack st = h.getSlot(i).getStack();
			if (st.isEmpty()) continue;
			List<String> lines = lines(st);
			if (isJob) gotJob |= parseJob(lines);
			if (isFarm) {
				FarmerEntry fe = parseFarmer(lines);
				if (fe != null) found.add(fe);
			}
		}
		if (isFarm && !found.isEmpty()) {
			found.sort((a, b) -> Integer.compare(a.rank, b.rank));
			HudData.farmers.list = found;
			HudData.farmers.updated = System.currentTimeMillis();
		}
		boolean ok = (isJob && gotJob) || (isFarm && !found.isEmpty());
		if (ok && awaiting != null && ((isJob && awaiting.equals("job")) || (isFarm && awaiting.equals("farmers")))) {
			c.player.closeHandledScreen();
			awaiting = null;
			cooldown = 6;
		}
	}

	/** Nom + lore d'un item sous forme de lignes de texte brut. */
	static List<String> lines(ItemStack s) {
		List<String> out = new ArrayList<>();
		out.add(s.getName().getString());
		NbtCompound d = s.getSubNbt("display");
		if (d != null && d.contains("Lore", NbtElement.LIST_TYPE)) {
			NbtList lore = d.getList("Lore", NbtElement.STRING_TYPE);
			for (int i = 0; i < lore.size(); i++) {
				String js = lore.getString(i);
				try {
					Text t = Text.Serializer.fromJson(js);
					out.add(t != null ? t.getString() : js);
				} catch (Exception e) {
					String stripped = Formatting.strip(js);
					out.add(stripped != null ? stripped : js);
				}
			}
		}
		return out;
	}

	static boolean parseJob(List<String> lines) {
		Job j = HudData.job;
		boolean hit = false;
		for (String l : lines) {
			Matcher m = LVL.matcher(l);
			if (m.find()) {
				j.level = Integer.parseInt(m.group(1));
				j.maxLevel = Integer.parseInt(m.group(2));
				hit = true;
				continue;
			}
			m = EXP.matcher(l);
			if (m.find()) {
				// "231,299,301/394,942" : le serveur colle la partie décimale (231 299.301) -> on corrige
				double cur = digits(m.group(1)), max = digits(m.group(2));
				if (max > 0 && cur > max) cur = cur / 1000.0;
				j.exp = cur;
				j.expMax = max;
				j.sessionExpAtRead = HudData.session.exp;
				j.readAt = System.currentTimeMillis();
				hit = true;
				continue;
			}
			m = POS.matcher(l);
			if (m.find()) {
				j.position = Integer.parseInt(m.group(1));
				continue;
			}
			m = PROFILE_RUBIS.matcher(l);
			if (m.find()) {
				j.profileRubis = digits(m.group(1));
				continue;
			}
			m = JOBNAME.matcher(l);
			if (m.find() && !l.contains("Mon m")) {
				String name = m.group(1).trim();
				if (name.length() < 30) j.name = name;
			}
		}
		if (hit) j.loaded = true;
		return hit;
	}

	static FarmerEntry parseFarmer(List<String> lines) {
		if (lines.isEmpty()) return null;
		Matcher h = HEAD.matcher(lines.get(0));
		if (!h.find()) return null;
		FarmerEntry e = new FarmerEntry();
		e.rank = Integer.parseInt(h.group(1));
		e.name = h.group(2);
		e.faction = h.group(3) == null ? "" : h.group(3);
		for (String l : lines) {
			for (int p = 0; p < PERIOD_PATTERNS.length; p++) {
				Matcher m = PERIOD_PATTERNS[p].matcher(l);
				if (m.find()) {
					e.v[p] = digits(m.group(1));
					if (m.group(2) != null) e.r[p] = Integer.parseInt(m.group(2));
				}
			}
		}
		return e;
	}

	// ---------- utilitaires ----------

	static double num(String s) {
		try {
			return Double.parseDouble(s.replace(",", ""));
		} catch (Exception e) {
			return 0;
		}
	}

	static long digits(String s) {
		String d = s.replaceAll("[^0-9]", "");
		if (d.isEmpty()) return 0;
		if (d.length() > 18) d = d.substring(0, 18);
		return Long.parseLong(d);
	}
}
