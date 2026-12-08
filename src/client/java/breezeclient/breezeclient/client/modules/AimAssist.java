package breezeclient.breezeclient.client.modules;

import breezeclient.breezeclient.client.humanize.RotationController;
import breezeclient.breezeclient.client.safety.StaffTracker;
import breezeclient.breezeclient.core.Category;
import breezeclient.breezeclient.core.Module;
import breezeclient.breezeclient.core.humanize.AimAssistMath;
import breezeclient.breezeclient.core.humanize.Rotation;
import breezeclient.breezeclient.core.humanize.Rotations;
import breezeclient.breezeclient.core.settings.BoolSetting;
import breezeclient.breezeclient.core.settings.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Pulls your aim toward the target nearest your crosshair. It aims at the point of the target's hitbox closest to where
 * you already look (not a fixed spot on its body), so once the crosshair is on the target it only follows it, and a
 * strafing target is tracked by leading it a little. The correction is added on top of your own mouse movement every
 * rendered frame, so it is smooth at any frame rate and you stay in control.
 */
public class AimAssist extends Module {
	private final NumberSetting range = add(new NumberSetting("Range", 4.5, 2, 8), "Targeting", "Maximum distance to a target.");
	private final NumberSetting fov = add(new NumberSetting("FOV", 60, 10, 180), "Targeting", "Only targets within this many degrees of where you look.");
	private final BoolSetting players = add(new BoolSetting("Players", true), "Targeting", "Assist toward players.");
	private final BoolSetting mobs = add(new BoolSetting("Mobs", false), "Targeting", "Assist toward mobs and animals.");
	private final BoolSetting ignoreStaff = add(new BoolSetting("Ignore listed staff", true), "Targeting", "Never aim at players on the staff list.");
	private final BoolSetting ignoreFriends = add(new BoolSetting("Ignore friends", true), "Targeting", "Never aim at players on your friends list.");
	private final BoolSetting needLos = add(new BoolSetting("Require line of sight", true), "Targeting", "Do not aim through walls.");
	private final NumberSetting smoothing = add(new NumberSetting("Strength (% of angle per tick)", 30, 2, 80), "Feel",
		"How much of the remaining angle is corrected each tick. Higher pulls harder.");
	private final NumberSetting maxSpeed = add(new NumberSetting("Max speed (degrees/tick)", 7, 0.5, 25), "Feel", "Hard cap on one tick's correction.");
	private final NumberSetting deadZone = add(new NumberSetting("Dead zone (degrees)", 0.3, 0, 6), "Feel",
		"No assist this close to the aim point, so it never fights you for the last bit.");
	private final NumberSetting vertical = add(new NumberSetting("Vertical assist (%)", 70, 0, 100), "Feel", "Strength of the up/down correction.");
	private final NumberSetting lead = add(new NumberSetting("Prediction (ticks)", 1, 0, 4), "Feel",
		"Aims this far ahead of a moving target, so strafing targets stay under the crosshair. 0 = aim where it is drawn.");
	private final NumberSetting shrink = add(new NumberSetting("Hitbox margin (%)", 20, 0, 45), "Feel",
		"Keeps the aim point this far inside the hitbox edge, so a small move of the target does not slip off it.");
	private final BoolSetting onlyAttacking = add(new BoolSetting("Only while attacking", true), "Activation",
		"Assist only while you are clicking or holding attack (it stays on for a moment after each click).");
	private final NumberSetting attackGrace = add(new NumberSetting("Stay active after a click (s)", 1.0, 0.2, 3), "Activation",
		"How long \"Only while attacking\" keeps assisting after your last click.");
	private final BoolSetting onlyMoving = add(new BoolSetting("Only while I move the mouse", false), "Activation", "Assist only while you are turning the camera yourself.");
	private final BoolSetting weaponOnly = add(new BoolSetting("Only with a weapon", true), "Activation", "Assist only while holding a sword, axe, mace, spear or trident.");

	/** How long after your own mouse movement "Only while I move the mouse" keeps assisting. */
	private static final long USER_TURN_GRACE_NANOS = 150_000_000L;
	/** Longest frame we act on, in ticks; a hitch should not turn into one big jump. */
	private static final double MAX_FRAME_TICKS = 2.0;
	private static AimAssist instance;

	private LivingEntity current;
	/** The target the sub-step carries were collected for; a new target starts from zero. */
	private LivingEntity carryTarget;
	private boolean haveExpected;
	private float expectedYaw, expectedPitch;
	private long lastUserTurn;
	private long lastAttack;
	private final float[] yawCarry = {0f}, pitchCarry = {0f};

	public AimAssist() {
		super("AimAssist", Category.COMBAT);
		instance = this;
	}

	@Override
	protected void onDisable() {
		reset();
	}

	private void reset() {
		current = carryTarget = null;
		haveExpected = false;
		yawCarry[0] = pitchCarry[0] = 0f;
	}

	private static boolean weapon(ItemStack s) {
		return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.MACE) || s.is(Items.TRIDENT);
	}

	private boolean eligible(LocalPlayer p, Entity e) {
		if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || le.isSpectator()) return false;
		if (e instanceof Player pl) {
			String name = StaffTracker.nameOf(pl);
			if (!players.get()) return false;
			if (ignoreStaff.get() && StaffTracker.profile().isStaff(name)) return false;
			if (ignoreFriends.get() && Friends.is(name)) return false;
		} else if (!mobs.get()) {
			return false;
		}
		return true;
	}

	/** Assist only applies when this holds; checked on ticks (to pick a target) and on frames (to turn). */
	private boolean gatesOpen(Minecraft mc, LocalPlayer p) {
		if (p == null || mc.level == null || mc.gui.screen() != null || mc.isPaused() || mc.getCameraEntity() != p) return false;
		if (onlyAttacking.get()) {
			long now = System.nanoTime();
			if (mc.options.keyAttack.isDown()) lastAttack = now;
			else if (now - lastAttack > (long) (attackGrace.get() * 1e9)) return false;
		}
		return !weaponOnly.get() || weapon(p.getMainHandItem());
	}

	/** The hitbox to aim into: drawn position plus a little lead, pulled in from the edges. */
	private AABB aimBox(LivingEntity t, float pt) {
		Vec3 drawn = t.getPosition(pt);
		Vec3 motion = new Vec3(t.getX() - t.xo, t.getY() - t.yo, t.getZ() - t.zo);
		Vec3 at = drawn.add(motion.scale(lead.get()));
		AABB box = t.getBoundingBox().move(at.subtract(t.position()));
		double m = shrink.get() / 100.0;
		return box.deflate(box.getXsize() * m, box.getYsize() * m, box.getZsize() * m);
	}

	/** The point of the box closest to the line of sight: where the crosshair would land with the least turning. */
	static Vec3 closestPoint(Vec3 eye, Vec3 look, AABB box) {
		double dist = Math.max(0.5, eye.distanceTo(box.getCenter()));
		Vec3 onRay = eye.add(look.scale(dist));
		return new Vec3(clamp(onRay.x, box.minX, box.maxX), clamp(onRay.y, box.minY, box.maxY), clamp(onRay.z, box.minZ, box.maxZ));
	}

	private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

	/** Target selection runs twenty times a second; the camera itself moves in {@link #frame()}. */
	@Override
	protected void onTick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!gatesOpen(mc, p)) {
			reset();
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();

		// keep the current target while it stays reasonable, so the assist does not flip between two players
		if (current != null) {
			boolean ok = eligible(p, current) && current.distanceTo(p) <= range.get() * 1.15
				&& CombatUtil.angleTo(p, closestPoint(eye, look, current.getBoundingBox())) <= fov.get() * 1.3
				&& (!needLos.get() || p.hasLineOfSight(current));
			if (!ok) current = null;
		}
		if (current == null) {
			double bestAngle = fov.get();
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!eligible(p, e) || e.distanceTo(p) > range.get() || (needLos.get() && !p.hasLineOfSight(e))) continue;
				double a = CombatUtil.angleTo(p, closestPoint(eye, look, e.getBoundingBox()));
				if (a < bestAngle) {
					bestAngle = a;
					current = (LivingEntity) e;
				}
			}
		}
	}

	/** Called once per rendered frame, right after the game has applied the real mouse. */
	public static void frame() {
		AimAssist a = instance;
		if (a != null && a.enabled()) a.onFrame();
	}

	private void onFrame() {
		long now = System.nanoTime();
		double dtTicks = Math.min(MAX_FRAME_TICKS, RotationController.frameSeconds() * 20.0);

		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!gatesOpen(mc, p) || RotationController.busy()) {
			haveExpected = false;
			return;
		}

		// did the player turn the camera themselves since our last frame? The first frame after a pause only sets the
		// baseline, so opening a gate (pressing attack, another module finishing its aim) is not mistaken for a turn.
		if (haveExpected && (Math.abs(Rotations.wrapDegrees(p.getYRot() - expectedYaw)) > 0.01f
			|| Math.abs(p.getXRot() - expectedPitch) > 0.01f)) {
			lastUserTurn = now;
		}
		expectedYaw = p.getYRot();
		expectedPitch = p.getXRot();
		haveExpected = true;

		LivingEntity t = current;
		if (t != carryTarget) {
			carryTarget = t;
			yawCarry[0] = pitchCarry[0] = 0f;
		}
		if (t == null || dtTicks <= 0) return;
		if (onlyMoving.get() && now - lastUserTurn > USER_TURN_GRACE_NANOS) return;

		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = p.getEyePosition(pt);
		Vec3 aim = closestPoint(eye, p.getViewVector(pt), aimBox(t, pt));
		Rotation want = RotationController.rotationTo(eye, aim);

		AimAssistMath.Delta d = AimAssistMath.frameStep(p.getYRot(), p.getXRot(), want.yaw(), want.pitch(), smoothing.get() / 100.0,
			maxSpeed.asFloat(), dtTicks, deadZone.asFloat(), vertical.asFloat() / 100f, Rotations.quantum(mc.options.sensitivity().get()),
			yawCarry, pitchCarry);
		if (d.isZero()) return;
		RotationController.turnBy(p, d.yaw(), d.pitch());
		expectedYaw = p.getYRot();
		expectedPitch = p.getXRot();
	}
}
