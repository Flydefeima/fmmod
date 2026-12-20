package com.feima.movements.config;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class MoveConfig {

    public static final ForgeConfigSpec SPEC;
    public static final MoveConfig INSTANCE;

    static {
        Pair<MoveConfig, ForgeConfigSpec> pair =
                new ForgeConfigSpec.Builder().configure(MoveConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    // ============================================================
    // 字段
    // ============================================================
    public final ForgeConfigSpec.BooleanValue slideEnabled;
    public final ForgeConfigSpec.BooleanValue proneEnabled;
    public final ForgeConfigSpec.BooleanValue peekEnabled;

    public final ForgeConfigSpec.BooleanValue staminaEnabled;
    public final ForgeConfigSpec.DoubleValue  staminaMax;
    public final ForgeConfigSpec.DoubleValue  staminaRegenPerTick;
    public final ForgeConfigSpec.IntValue     staminaRegenDelayTicks;

    public final ForgeConfigSpec.BooleanValue staminaHungerEnabled;
    public final ForgeConfigSpec.DoubleValue  staminaHungerExhaustionPerStamina;
    public final ForgeConfigSpec.DoubleValue  staminaHungerLowStaminaBonus;

    public final ForgeConfigSpec.BooleanValue staminaSlideAllowWhenEmpty;
    public final ForgeConfigSpec.DoubleValue  staminaSlideCostOnStart;
    public final ForgeConfigSpec.DoubleValue  staminaSlideCostPerTick;
    public final ForgeConfigSpec.DoubleValue  staminaSlideLevel1Threshold;
    public final ForgeConfigSpec.DoubleValue  staminaSlideLevel2Threshold;
    public final ForgeConfigSpec.DoubleValue  staminaSlideLevel2Speed;
    public final ForgeConfigSpec.DoubleValue  staminaSlideLevel3Speed;

    public final ForgeConfigSpec.DoubleValue  staminaDiveCostOnStart;
    public final ForgeConfigSpec.DoubleValue  staminaDiveCostPerTick;

    public final ForgeConfigSpec.DoubleValue  staminaPeekCostPerTick;

    public final ForgeConfigSpec.BooleanValue slideHoldEnabled;
    public final ForgeConfigSpec.BooleanValue requireSprint;
    public final ForgeConfigSpec.BooleanValue slideParticle;

    public final ForgeConfigSpec.DoubleValue startSpeed;
    public final ForgeConfigSpec.IntValue    decayDelay;
    public final ForgeConfigSpec.DoubleValue friction;
    public final ForgeConfigSpec.DoubleValue endSpeed;
    public final ForgeConfigSpec.IntValue    slideTriggerCd;

    public final ForgeConfigSpec.BooleanValue followLook;
    public final ForgeConfigSpec.DoubleValue  turnFactor;
    public final ForgeConfigSpec.DoubleValue  maxTurnOffset;
    public final ForgeConfigSpec.DoubleValue  turnOffsetZeroYaw;
    public final ForgeConfigSpec.DoubleValue  turnSpeed;

    public final ForgeConfigSpec.DoubleValue  slideJumpForward;
    public final ForgeConfigSpec.DoubleValue  slideJumpUp;
    public final ForgeConfigSpec.BooleanValue slideJumpFollowLook;

    public final ForgeConfigSpec.BooleanValue proneHoldEnabled;
    public final ForgeConfigSpec.BooleanValue diveEnabled;
    public final ForgeConfigSpec.BooleanValue diveRequireSprint;
    public final ForgeConfigSpec.DoubleValue  diveHorizontalSpeed;
    public final ForgeConfigSpec.DoubleValue  diveFriction;
    public final ForgeConfigSpec.DoubleValue  diveEndSpeed;
    public final ForgeConfigSpec.DoubleValue  diveUpBoost;
    public final ForgeConfigSpec.BooleanValue diveConvertToProneOnLand;

    public final ForgeConfigSpec.BooleanValue peekLastPressWins;
    public final ForgeConfigSpec.DoubleValue peekDistance;
    public final ForgeConfigSpec.DoubleValue peekFirstPersonCameraMultiplier;
    public final ForgeConfigSpec.DoubleValue peekAngleThirdPerson;
    public final ForgeConfigSpec.BooleanValue peekThirdPersonCameraRoll;
    public final ForgeConfigSpec.DoubleValue peekAngleFirstPerson;
    public final ForgeConfigSpec.DoubleValue peekTransitionSeconds;

    // 新增：上下半身分离探头（默认 false，保持原版整体探头）
    public final ForgeConfigSpec.BooleanValue peekSplitBody;

    // ============================================================
    // 构造
    // ============================================================
    private MoveConfig(ForgeConfigSpec.Builder b) {

        // ---------------- 顶层开关 ----------------
        slideEnabled = b
                .comment("Enable sliding.")
                .translation("feimasmovements.configuration.slideEnabled")
                .define("slideEnabled", true);

        proneEnabled = b
                .comment("Enable prone. Turning this off also disables dive.")
                .translation("feimasmovements.configuration.proneEnabled")
                .define("proneEnabled", true);

        peekEnabled = b
                .comment("Enable peeking.")
                .translation("feimasmovements.configuration.peekEnabled")
                .define("peekEnabled", true);

        // ---------------- stamina ----------------
        b.comment("Stamina",
                  "Shared stamina system. Consumed by slide, dive and peek.")
                .push("stamina");

        staminaEnabled = b
                .comment("Enable stamina.")
                .translation("feimasmovements.configuration.stamina.enabled")
                .define("enabled", true);

        staminaMax = b
                .comment("Maximum stamina.")
                .translation("feimasmovements.configuration.stamina.max")
                .defineInRange("max", 100.0D, 1.0D, 10000.0D);

        staminaRegenPerTick = b
                .comment("Per-tick regeneration.")
                .translation("feimasmovements.configuration.stamina.regenPerTick")
                .defineInRange("regenPerTick", 0.6D, 0.0D, 100.0D);

        staminaRegenDelayTicks = b
                .comment("Delay before regeneration starts after the last consumption (ticks).")
                .translation("feimasmovements.configuration.stamina.regenDelayTicks")
                .defineInRange("regenDelayTicks", 20, 0, 400);

        b.comment("Hunger exhaustion driven by stamina consumption.").push("hunger");

        staminaHungerEnabled = b
                .comment("Enable hunger exhaustion from stamina consumption.")
                .translation("feimasmovements.configuration.stamina.hunger.enabled")
                .define("enabled", true);

        staminaHungerExhaustionPerStamina = b
                .comment("Food exhaustion added per point of stamina consumed.")
                .translation("feimasmovements.configuration.stamina.hunger.exhaustionPerStamina")
                .defineInRange("exhaustionPerStamina", 0.05D, 0.0D, 10.0D);

        staminaHungerLowStaminaBonus = b
                .comment("Extra multiplier when stamina is low.")
                .translation("feimasmovements.configuration.stamina.hunger.lowStaminaBonus")
                .defineInRange("lowStaminaBonus", 1.0D, 0.0D, 10.0D);

        b.pop(); // hunger

        b.comment("Slide stamina").push("slide");

        staminaSlideAllowWhenEmpty = b
                .comment("If true, sliding is allowed at zero stamina, but speed drops to tier 3 (slowest).")
                .translation("feimasmovements.configuration.stamina.slide.allowWhenEmpty")
                .define("allowWhenEmpty", true);

        staminaSlideCostOnStart = b
                .comment("One-time cost when starting a slide.")
                .translation("feimasmovements.configuration.stamina.slide.costOnStart")
                .defineInRange("costOnStart", 20.0D, 0.0D, 10000.0D);

        staminaSlideCostPerTick = b
                .comment("Per-tick cost while sliding.")
                .translation("feimasmovements.configuration.stamina.slide.costPerTick")
                .defineInRange("costPerTick", 0.4D, 0.0D, 100.0D);

        b.comment("Tier thresholds (stamina ratio 0~1).").push("thresholds");

        staminaSlideLevel1Threshold = b
                .comment("Tier-1 threshold.")
                .translation("feimasmovements.configuration.stamina.slide.thresholds.level1")
                .defineInRange("level1", 0.6D, 0.0D, 1.0D);

        staminaSlideLevel2Threshold = b
                .comment("Tier-2 threshold.")
                .translation("feimasmovements.configuration.stamina.slide.thresholds.level2")
                .defineInRange("level2", 0.3D, 0.0D, 1.0D);

        b.pop(); // thresholds

        b.comment("Speed per tier (blocks/tick). Tier-1 speed is slide.startSpeed.").push("speeds");

        staminaSlideLevel2Speed = b
                .comment("Tier-2 speed.")
                .translation("feimasmovements.configuration.stamina.slide.speeds.level2Speed")
                .defineInRange("level2Speed", 0.45D, 0.0D, 5.0D);

        staminaSlideLevel3Speed = b
                .comment("Tier-3 speed.")
                .translation("feimasmovements.configuration.stamina.slide.speeds.level3Speed")
                .defineInRange("level3Speed", 0.3D, 0.0D, 5.0D);

        b.pop(); // speeds
        b.pop(); // slide

        b.comment("Dive stamina").push("dive");

        staminaDiveCostOnStart = b
                .comment("One-time cost when starting a dive.")
                .translation("feimasmovements.configuration.stamina.dive.costOnStart")
                .defineInRange("costOnStart", 10.0D, 0.0D, 10000.0D);

        staminaDiveCostPerTick = b
                .comment("Per-tick cost while diving.")
                .translation("feimasmovements.configuration.stamina.dive.costPerTick")
                .defineInRange("costPerTick", 0.5D, 0.0D, 100.0D);

        b.pop(); // dive

        b.comment("Peek stamina").push("peek");

        staminaPeekCostPerTick = b
                .comment("Per-tick cost while peeking. Peek auto-exits at zero stamina.")
                .translation("feimasmovements.configuration.stamina.peek.costPerTick")
                .defineInRange("costPerTick", 0.3D, 0.0D, 100.0D);

        b.pop(); // peek

        b.pop(); // stamina

        // ---------------- slide ----------------
        b.comment("Slide").push("slide");

        slideHoldEnabled = b
                .comment("If true, hold the slide key while sprinting to slide; releasing the key ends the slide.")
                .translation("feimasmovements.configuration.slide.holdEnabled")
                .define("holdEnabled", false);

        requireSprint = b
                .comment("If true, sprinting is required to start a slide.")
                .translation("feimasmovements.configuration.slide.requireSprint")
                .define("requireSprint", false);

        slideParticle = b
                .comment("If true, spawn sprint-like ground particles while sliding.")
                .translation("feimasmovements.configuration.slide.slideParticle")
                .define("slideParticle", true);

        startSpeed = b
                .comment("Tier-1 initial speed (blocks/tick).")
                .translation("feimasmovements.configuration.slide.startSpeed")
                .defineInRange("startSpeed", 0.6D, 0.0D, 5.0D);

        decayDelay = b
                .comment("Ticks to hold speed before decay begins.")
                .translation("feimasmovements.configuration.slide.decayDelay")
                .defineInRange("decayDelay", 3, 0, 200);

        friction = b
                .comment("Per-tick speed decay factor.")
                .translation("feimasmovements.configuration.slide.friction")
                .defineInRange("friction", 0.9D, 0.0D, 1.0D);

        endSpeed = b
                .comment("End speed; slide stops when speed drops to or below this value.")
                .translation("feimasmovements.configuration.slide.endSpeed")
                .defineInRange("endSpeed", 0.2D, 0.0D, 5.0D);

        slideTriggerCd = b
                .comment("Minimum cooldown between two slide starts (ticks).")
                .translation("feimasmovements.configuration.slide.slideTriggerCd")
                .defineInRange("slideTriggerCd", 22, 0, 200);

        b.comment("Steering").push("steering");

        followLook = b
                .comment("Whether view direction affects slide direction.")
                .translation("feimasmovements.configuration.slide.steering.followLook")
                .define("followLook", true);

        turnFactor = b
                .comment("Ratio of direction following view (0~1).")
                .translation("feimasmovements.configuration.slide.steering.turnFactor")
                .defineInRange("turnFactor", 0.5D, 0.0D, 1.0D);

        maxTurnOffset = b
                .comment("Maximum offset angle relative to the initial direction (degrees).")
                .translation("feimasmovements.configuration.slide.steering.maxTurnOffset")
                .defineInRange("maxTurnOffset", 45.0D, 0.0D, 180.0D);

        turnOffsetZeroYaw = b
                .comment("View offset beyond which the target direction is zeroed (degrees).")
                .translation("feimasmovements.configuration.slide.steering.turnOffsetZeroYaw")
                .defineInRange("turnOffsetZeroYaw", 120.0D, 0.0D, 180.0D);

        turnSpeed = b
                .comment("Max angular speed when chasing the view direction (degrees/tick).")
                .translation("feimasmovements.configuration.slide.steering.turnSpeed")
                .defineInRange("turnSpeed", 3.0D, 0.0D, 30.0D);

        b.pop(); // steering

        b.comment("Slide jump").push("jump");

        slideJumpForward = b
                .comment("Horizontal speed (blocks/tick).")
                .translation("feimasmovements.configuration.slide.jump.slideJumpForward")
                .defineInRange("slideJumpForward", 0.5D, 0.0D, 5.0D);

        slideJumpUp = b
                .comment("Upward speed (blocks/tick).")
                .translation("feimasmovements.configuration.slide.jump.slideJumpUp")
                .defineInRange("slideJumpUp", 0.42D, 0.0D, 5.0D);

        slideJumpFollowLook = b
                .comment("If true, use current view direction; if false, use the slide's initial direction.")
                .translation("feimasmovements.configuration.slide.jump.slideJumpFollowLook")
                .define("slideJumpFollowLook", true);

        b.pop(); // jump
        b.pop(); // slide

        // ---------------- prone / dive ----------------
        b.comment("Prone and Dive").push("prone");

        proneHoldEnabled = b
                .comment("If true, hold the prone key to stay prone; releasing it stands up.",
                         "A sprinting press still starts a dive. If dive converts to prone on landing,",
                         "the key must still be held for the prone state to remain active.")
                .translation("feimasmovements.configuration.prone.holdEnabled")
                .define("holdEnabled", false);

        b.comment("Dive").push("dive");

        diveEnabled = b
                .comment("Enable dive. Requires proneEnabled to be true.")
                .translation("feimasmovements.configuration.prone.dive.enabled")
                .define("enabled", true);

        diveRequireSprint = b
                .comment("If true, dive requires sprinting.")
                .translation("feimasmovements.configuration.prone.dive.requireSprint")
                .define("requireSprint", true);

        diveHorizontalSpeed = b
                .comment("Initial horizontal speed (blocks/tick).")
                .translation("feimasmovements.configuration.prone.dive.horizontalSpeed")
                .defineInRange("horizontalSpeed", 0.6D, 0.0D, 5.0D);

        diveFriction = b
                .comment("Per-tick horizontal speed decay factor.")
                .translation("feimasmovements.configuration.prone.dive.friction")
                .defineInRange("friction", 0.9D, 0.0D, 1.0D);

        diveEndSpeed = b
                .comment("End speed; dive stops when horizontal speed drops to or below this value.")
                .translation("feimasmovements.configuration.prone.dive.endSpeed")
                .defineInRange("endSpeed", 0.2D, 0.0D, 5.0D);

        diveUpBoost = b
                .comment("Upward boost applied at dive start (blocks/tick).")
                .translation("feimasmovements.configuration.prone.dive.upBoost")
                .defineInRange("upBoost", 0.32D, 0.0D, 2.0D);

        diveConvertToProneOnLand = b
                .comment("If true, dive converts to prone when it ends on solid ground.")
                .translation("feimasmovements.configuration.prone.dive.convertToProneOnLand")
                .define("convertToProneOnLand", true);

        b.pop(); // dive
        b.pop(); // prone

        // ---------------- peek ----------------
        b.comment("Peek").push("peek");

        peekLastPressWins = b
                .comment("If true, when both peek keys are held, the most recently pressed one wins.",
                         "If false, holding both cancels out and returns to standing.")
                .translation("feimasmovements.configuration.peek.lastPressWins")
                .define("lastPressWins", true);

        peekDistance = b
                .comment("The unified lateral offset for peek (blocks).",
                         "Controls hitbox, model, and camera shift simultaneously.")
                .translation("feimasmovements.configuration.peek.distance")
                .defineInRange("distance", 0.3D, 0.0D, 2.0D);

        peekFirstPersonCameraMultiplier = b
                .comment("Multiplier applied to the unified lateral offset for both first-person and third-person cameras.",
                         "The player model and hitbox keep the raw offset; only the camera is scaled.")
                .translation("feimasmovements.configuration.peek.firstPersonCameraMultiplier")
                .defineInRange("firstPersonCameraMultiplier", 2.2D, 0.0D, 5.0D);

        peekAngleThirdPerson = b
                .comment("Whole-body tilt angle in third person (degrees).")
                .translation("feimasmovements.configuration.peek.angleThirdPerson")
                .defineInRange("angleThirdPerson", 15.0D, 0.0D, 90.0D);

        peekThirdPersonCameraRoll = b
                .comment("If true, the third-person camera also rolls with the peek tilt.",
                         "If false (default), the third-person camera stays level and only",
                         "the player model tilts, matching gd656peek's third-person feel.")
                .translation("feimasmovements.configuration.peek.thirdPersonCameraRoll")
                .define("thirdPersonCameraRoll", false);

        peekAngleFirstPerson = b
                .comment("First-person camera roll angle (degrees).")
                .translation("feimasmovements.configuration.peek.angleFirstPerson")
                .defineInRange("angleFirstPerson", 15.0D, 0.0D, 90.0D);

        peekTransitionSeconds = b
                .comment("Transition time from center to max peek, in seconds.",
                         "0 = instant snap.")
                .translation("feimasmovements.configuration.peek.transitionSeconds")
                .defineInRange("transitionSeconds", 0.32D, 0.0D, 2.0D);

        peekSplitBody = b
                .comment("If true, peeking uses split upper/lower body pose (upper body tilts, legs stay upright/support) and split hitboxes.",
                         "If false, keeps the original whole-body tilt.")
                .translation("feimasmovements.configuration.peek.splitBody")
                .define("splitBody", false);

        b.pop(); // peek
    }
}