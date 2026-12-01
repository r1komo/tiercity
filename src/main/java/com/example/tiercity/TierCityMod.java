package com.example.tiercity;

import com.mojang.serialization.Codec;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

@Mod(TierCityMod.MODID)
public class TierCityMod {
    public static final String MODID = "tiercity";

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);

    /** 손전등(우클릭으로 켜고 끔). */
    public static final RegistryObject<Item> FLASHLIGHT = ITEMS.register("flashlight", () -> new FlashlightItem(new Item.Properties().stacksTo(1)));
    /** 전투식량: 폐허에서 줍는 주식(든든함). */
    public static final RegistryObject<Item> RATION = ITEMS.register("ration", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(12).saturationMod(0.6F).build())));
    /** 연료통: 탈것(케텐크라트풍)의 연료. 시설층에서 많이 나온다. */
    public static final RegistryObject<Item> FUEL_CAN = ITEMS.register("fuel_can", () -> new Item(new Item.Properties().stacksTo(16)));

    /** 볼트액션 소총과 소총탄. */
    public static final RegistryObject<Item> RIFLE = ITEMS.register("rifle", () -> new RifleItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RIFLE_ROUND = ITEMS.register("rifle_round", () -> new Item(new Item.Properties().stacksTo(64)));
    /** 빈 깡통(과녁 블록). */
    public static final RegistryObject<Block> EMPTY_CAN = BLOCKS.register("empty_can", () -> new CanBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).instabreak().noOcclusion().sound(SoundType.LANTERN).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> EMPTY_CAN_ITEM = ITEMS.register("empty_can", () -> new net.minecraft.world.item.BlockItem(EMPTY_CAN.get(), new Item.Properties()));

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    /** 케텐크라트풍 반궤도 차량. */
    public static final RegistryObject<EntityType<HalftrackEntity>> HALFTRACK = ENTITIES.register("halftrack",
            () -> EntityType.Builder.<HalftrackEntity>of(HalftrackEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.2F).clientTrackingRange(10).build("halftrack"));
    public static final RegistryObject<Item> HALFTRACK_ITEM = ITEMS.register("halftrack", () -> new HalftrackItem(new Item.Properties().stacksTo(1)));
    /** 오래된 카메라와 인화한 사진. */
    /** 개량어(원작의 양식 생선): 날것 2칸, 구우면 4.5칸. 물에 사는 엔티티, 양동이, 생성 알. */
    public static final RegistryObject<EntityType<ImprovedFish>> FISH = ENTITIES.register("improved_fish",
            () -> EntityType.Builder.<ImprovedFish>of(ImprovedFish::new, MobCategory.WATER_AMBIENT).sized(0.7F, 0.4F).clientTrackingRange(4)
                    .build(MODID + ":improved_fish"));
    /** 아직 움직이는 거대 건설 기계(철거 현장마다 하나). */
    public static final RegistryObject<EntityType<ConstructionMachine>> MACHINE = ENTITIES.register("construction_machine",
            () -> EntityType.Builder.<ConstructionMachine>of(ConstructionMachine::new, MobCategory.MISC).sized(1.2F, 30.0F)
                    .clientTrackingRange(10).updateInterval(2).fireImmune().build(MODID + ":construction_machine"));
    /** 탑 바깥 임시 승강기 객실(바닥판 5x5가 충돌 상자). */
    public static final RegistryObject<EntityType<ElevatorCar>> ELEVATOR = ENTITIES.register("elevator",
            () -> EntityType.Builder.<ElevatorCar>of(ElevatorCar::new, MobCategory.MISC).sized(5.0F, ElevatorCar.FLOOR)
                    .clientTrackingRange(12).updateInterval(1).fireImmune().build(MODID + ":elevator"));
    /** 자율 관리 기계(수조 시설). */
    public static final RegistryObject<EntityType<CaretakerRobot>> CARETAKER = ENTITIES.register("caretaker",
            () -> EntityType.Builder.<CaretakerRobot>of(CaretakerRobot::new, MobCategory.MISC).sized(0.7F, 2.5F)
                    .clientTrackingRange(8).fireImmune().build(MODID + ":caretaker"));
    public static final RegistryObject<Item> CARETAKER_EGG = ITEMS.register("caretaker_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(CARETAKER, 0xE6E6E2, 0x26262A, new Item.Properties()));
    public static final RegistryObject<Item> RAW_FISH = ITEMS.register("improved_fish", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(4).saturationMod(0.1F).build())));
    public static final RegistryObject<Item> COOKED_FISH = ITEMS.register("cooked_improved_fish", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(9).saturationMod(0.6F).build())));
    public static final RegistryObject<Item> FISH_BUCKET = ITEMS.register("improved_fish_bucket", () -> new net.minecraft.world.item.MobBucketItem(
            FISH, () -> net.minecraft.world.level.material.Fluids.WATER, () -> net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_FISH,
            new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> FISH_EGG = ITEMS.register("improved_fish_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(FISH, 0xEDE2CC, 0x2A2626, new Item.Properties()));
    /** 따뜻한 수프: 그릇 + 전투식량이나 개량어 + 물 양동이. */
    public static final RegistryObject<Item> SOUP = ITEMS.register("warm_soup", () -> new net.minecraft.world.item.BowlFoodItem(new Item.Properties()
            .stacksTo(1).food(new FoodProperties.Builder().nutrition(10).saturationMod(0.8F).build())));

    public static final RegistryObject<Item> CAMERA = ITEMS.register("camera", () -> new CameraItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PHOTO = ITEMS.register("photo", () -> new PhotoItem(new Item.Properties().stacksTo(1)));
    /** 쪽지·일기(옛 사람들이 남긴 글, 연작은 순서대로). 루트 함수 tiercity:note가 층과 연작을 정한다. */
    public static final RegistryObject<Item> NOTE = ITEMS.register("note", () -> new NoteItem(new Item.Properties().stacksTo(1)));
    /** 환경음(tools/sounds/make_sounds.py로 합성한 OGG, sounds.json). client/AmbientSounds가 튼다. */
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_FACILITY_DRONE = sound("facility.drone");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_FACILITY_CLANG = sound("facility.clang");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_FACILITY_GROAN = sound("facility.groan");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_FACILITY_STEAM = sound("facility.steam");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_FACILITY_FLOW = sound("facility.flow");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DECK = sound("rain.deck");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_CAN = sound("rain.drip_can");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_DRUM = sound("rain.drip_drum");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_METAL = sound("rain.drip_metal");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_GLASS = sound("rain.drip_glass");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_SUMMIT_WIND = sound("summit.wind");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RUINS_COLLAPSE = sound("ruins.collapse");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_NEAR_LIGHT = sound("rain.near_light");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_NEAR_SHOWER = sound("rain.near_shower");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_ROOF = sound("rain.roof");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_SOFT = sound("rain.drip_soft");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_PUDDLE = sound("rain.drip_puddle");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_WOOD = sound("rain.drip_wood");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_RAIN_DRIP_LEAF = sound("rain.drip_leaf");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_MACHINE_HUM = sound("machine.hum");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_MACHINE_STEP = sound("machine.step");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_MACHINE_STRIKE = sound("machine.strike");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_MACHINE_CRUMBLE = sound("machine.crumble");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ROBOT_BEEP = sound("robot.beep");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ROBOT_TALK = sound("robot.talk");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ROBOT_STEP = sound("robot.step");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ELEVATOR_START = sound("elevator.start");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ELEVATOR_STOP = sound("elevator.stop");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ELEVATOR_RUN = sound("elevator.run");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_ELEVATOR_JOLT = sound("elevator.jolt");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_PUDDLE_STEP = sound("puddle.step");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> SND_PUDDLE_LAND = sound("puddle.land");

    private static RegistryObject<net.minecraft.sounds.SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(MODID, name)));
    }

    public static final DeferredRegister<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType> LOOT_FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, MODID);
    public static final RegistryObject<net.minecraft.world.level.storage.loot.functions.LootItemFunctionType> NOTE_LOOT = LOOT_FUNCTIONS.register("note",
            () -> new net.minecraft.world.level.storage.loot.functions.LootItemFunctionType(new NoteItem.Loot.Serializer()));
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /**
     * 인공 하늘 패널: 아랫면이 화면에서 진짜 하늘로 그려진다(client/SkyWindowRenderer).
     * 그 렌더링이 꺼진 환경(셰이더 팩 등)에서는 블록 자체의 하늘색 아랫면이 보인다.
     */
    public static final RegistryObject<Block> SKY_PANEL = BLOCKS.register("sky_panel", () -> new Block(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.STONE)));

    /** 하얀 석상 몸통(점무늬 돌). */
    public static final RegistryObject<Block> STATUE_STONE = BLOCKS.register("statue_stone", () -> new Block(statueProps()));
    /** 1x1 석상의 얼굴(둥근 머리, 두 눈과 작은 입). */
    public static final RegistryObject<Block> STATUE_FACE = BLOCKS.register("statue_face", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    /** 2x2 석상: 윗줄 왼눈/오른눈(둥근 머리 바깥쪽), 아랫줄 입 왼쪽/오른쪽 절반, 뒷줄 둥근 머리. */
    public static final RegistryObject<Block> STATUE_EYE_LEFT = BLOCKS.register("statue_eye_left", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    public static final RegistryObject<Block> STATUE_EYE_RIGHT = BLOCKS.register("statue_eye_right", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    public static final RegistryObject<Block> STATUE_MOUTH_LEFT = BLOCKS.register("statue_mouth_left", () -> new StatueFaceBlock(statueProps()));
    public static final RegistryObject<Block> STATUE_MOUTH_RIGHT = BLOCKS.register("statue_mouth_right", () -> new StatueFaceBlock(statueProps()));
    public static final RegistryObject<Block> STATUE_HEAD = BLOCKS.register("statue_head", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    public static final RegistryObject<Block> STATUE_HEAD_RIGHT = BLOCKS.register("statue_head_right", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    /** 머리 바로 아래 몸통(뒷면이 비스듬히 깎임): 1x1용, 2x2 뒷줄용. */
    public static final RegistryObject<Block> STATUE_NECK = BLOCKS.register("statue_neck", () -> new StatueFaceBlock(statueProps().noOcclusion()));
    public static final RegistryObject<Block> STATUE_NECK_BACK = BLOCKS.register("statue_neck_back", () -> new StatueFaceBlock(statueProps().noOcclusion()));

    /** 거리 설비: 전봇대, 완목, 전선, 가는 배관 두 굵기. */
    public static final RegistryObject<Block> UTILITY_POLE = BLOCKS.register("utility_pole", () -> new FixtureBlocks.Pole(fixtureProps(MapColor.STONE).noOcclusion()));
    public static final RegistryObject<Block> POLE_CROSSARM = BLOCKS.register("pole_crossarm", () -> new FixtureBlocks.Crossarm(fixtureProps(MapColor.STONE).noOcclusion()));
    public static final RegistryObject<Block> POWER_LINE = BLOCKS.register("power_line", () -> new FixtureBlocks.Wire(fixtureProps(MapColor.COLOR_BLACK).noOcclusion().noCollission().instabreak()));
    public static final RegistryObject<Block> PIPE_SMALL = BLOCKS.register("pipe_small", () -> new FixtureBlocks.Pipe(fixtureProps(MapColor.METAL).noOcclusion(), 5));
    public static final RegistryObject<Block> PIPE_MEDIUM = BLOCKS.register("pipe_medium", () -> new FixtureBlocks.Pipe(fixtureProps(MapColor.METAL).noOcclusion(), 10));
    public static final RegistryObject<Block> PIPE_LARGE = BLOCKS.register("pipe_large", () -> new FixtureBlocks.Pipe(fixtureProps(MapColor.METAL).noOcclusion(), 13));
    public static final RegistryObject<Block> PIPE_CLAMP_V = BLOCKS.register("pipe_clamp_v", () -> new FixtureBlocks.Clamp(fixtureProps(MapColor.METAL).noOcclusion(), true));
    public static final RegistryObject<Block> PIPE_CLAMP_H = BLOCKS.register("pipe_clamp_h", () -> new FixtureBlocks.Clamp(fixtureProps(MapColor.METAL).noOcclusion(), false));
    public static final RegistryObject<Block> PIPE_ELBOW_V = BLOCKS.register("pipe_elbow_v", () -> new FixtureBlocks.Elbow(fixtureProps(MapColor.METAL).noOcclusion(), false));
    public static final RegistryObject<Block> PIPE_ELBOW_H = BLOCKS.register("pipe_elbow_h", () -> new FixtureBlocks.Elbow(fixtureProps(MapColor.METAL).noOcclusion(), true));
    public static final RegistryObject<Block> WIRE_ANCHOR = BLOCKS.register("wire_anchor", () -> new FixtureBlocks.Anchor(fixtureProps(MapColor.STONE).noOcclusion()));

    /** 조명 전용 블록(LampBlocks). */
    public static final RegistryObject<Block> STREET_LAMP = BLOCKS.register("street_lamp", () -> new LampBlocks.Switchable(lampProps(15, true).noOcclusion(), LampBlocks.STREET));
    public static final RegistryObject<Block> FLOOD_LIGHT = BLOCKS.register("flood_light", () -> new LampBlocks.Switchable(lampProps(15, true).noOcclusion(), LampBlocks.FLOOD));
    public static final RegistryObject<Block> PENDANT_LAMP = BLOCKS.register("pendant_lamp", () -> new LampBlocks.Switchable(lampProps(14, true).noOcclusion(), LampBlocks.PENDANT));
    public static final RegistryObject<Block> WALL_LIGHT = BLOCKS.register("wall_light", () -> new LampBlocks.Switchable(lampProps(12, true), null));
    public static final RegistryObject<Block> CEILING_LIGHT = BLOCKS.register("ceiling_light", () -> new LampBlocks.Switchable(lampProps(14, true).noOcclusion(), LampBlocks.CEILING));
    public static final RegistryObject<Block> HEADLIGHT = BLOCKS.register("headlight", () -> new LampBlocks.Fixed(lampProps(0, false), null));
    public static final RegistryObject<Block> UNDERWATER_LIGHT = BLOCKS.register("underwater_light", () -> new LampBlocks.Fixed(lampProps(14, false), null));
    public static final RegistryObject<Block> CORE_LIGHT = BLOCKS.register("core_light", () -> new LampBlocks.Fixed(lampProps(15, false), null));
    public static final RegistryObject<Block> RUNWAY_LIGHT = BLOCKS.register("runway_light", () -> new LampBlocks.Fixed(lampProps(10, false), null));
    public static final RegistryObject<Block> FLOOR_LIGHT = BLOCKS.register("floor_light", () -> new LampBlocks.Fixed(lampProps(12, false), null));
    public static final RegistryObject<Block> WALL_SCONCE = BLOCKS.register("wall_sconce", () -> new LampBlocks.Fixed(lampProps(12, false), null));
    public static final RegistryObject<Block> POST_LANTERN = BLOCKS.register("post_lantern", () -> new LampBlocks.Fixed(lampProps(14, false).noOcclusion(), LampBlocks.POST));

    /** 켜고 끄는 등은 LIT일 때만 빛난다. 모양이 꽉 찬 블록이 아니면 noOcclusion은 따로 붙인다. */
    private static BlockBehaviour.Properties lampProps(int level, boolean switchable) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.GLASS);
        if (switchable) return p.lightLevel(s -> s.getValue(LampBlocks.LIT) ? level : 0);
        return p.lightLevel(s -> level);
    }

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    /** 전선 연결점(완목, 벽 연결점). */
    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<WireBlockEntity>> WIRE_BE = BLOCK_ENTITIES.register("wire",
            () -> BlockEntityType.Builder.of(WireBlockEntity::new, POLE_CROSSARM.get(), WIRE_ANCHOR.get()).build(null));

    private static BlockBehaviour.Properties fixtureProps(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(1.5F, 6.0F).sound(SoundType.METAL);
    }

    /** 가짜 잉어 3색(주황, 흰색, 홍백). */
    public static final RegistryObject<Block> KOI_ORANGE = BLOCKS.register("koi_orange", () -> new KoiBlock(koiProps()));
    public static final RegistryObject<Block> KOI_WHITE = BLOCKS.register("koi_white", () -> new KoiBlock(koiProps()));
    public static final RegistryObject<Block> KOI_KOHAKU = BLOCKS.register("koi_kohaku", () -> new KoiBlock(koiProps()));

    // ---------------- 잠수함 가구 ----------------
    public static final RegistryObject<Block> BUNK_BED = BLOCKS.register("bunk_bed", () -> new FurnitureBlocks.Bunk(furnProps(SoundType.METAL),
            FurnitureBlocks.shapes(new double[]{0, 0, 1, 16, 8, 14.5}, new double[]{0, 0, 14.5, 16, 16, 16}),
            FurnitureBlocks.shapes(new double[]{0, 3, 1, 16, 9, 14.5}, new double[]{0, 0, 14.5, 16, 12, 16})));
    public static final RegistryObject<Block> CABINET = BLOCKS.register("cabinet", () -> new FurnitureBlocks.Locker(furnProps(SoundType.METAL),
            FurnitureBlocks.shapes(new double[]{1, 0, 2.5, 15, 16, 16})));
    public static final RegistryObject<Block> AMMO_CRATE = BLOCKS.register("ammo_crate", () -> new FurnitureBlocks.Locker(furnProps(SoundType.WOOD),
            FurnitureBlocks.shapes(new double[]{0.5, 0, 1.5, 15.5, 10, 14.5})));
    public static final RegistryObject<Block> MESS_TABLE = BLOCKS.register("mess_table", () -> new FurnitureBlocks.Facing(furnProps(SoundType.METAL),
            FurnitureBlocks.shapes(new double[]{0, 13, 0, 16, 15, 16}, new double[]{6, 0, 6, 10, 13, 10})));
    public static final RegistryObject<Block> CHAIR = BLOCKS.register("chair", () -> new FurnitureBlocks.Facing(furnProps(SoundType.METAL),
            FurnitureBlocks.shapes(new double[]{3, 0, 3, 13, 10, 13}, new double[]{3, 10, 11.5, 13, 17, 13})));
    public static final RegistryObject<Block> CONSOLE = BLOCKS.register("console", () -> new FurnitureBlocks.Facing(furnProps(SoundType.METAL)
            .lightLevel(st -> 4), FurnitureBlocks.shapes(new double[]{0, 0, 4, 16, 12, 16}, new double[]{0, 12, 12, 16, 16, 16})));

    // ---------------- 박물관 화석 ----------------
    public static final RegistryObject<Block> FOSSIL_SPINE = BLOCKS.register("fossil_spine", () -> new FurnitureBlocks.Bone(fossilProps(), 3.5,
            st -> st.is(Blocks.BONE_BLOCK) || st.getBlock() == TierCityMod.FOSSIL_SKULL.get()));
    public static final RegistryObject<Block> FOSSIL_LIMB = BLOCKS.register("fossil_limb", () -> new FurnitureBlocks.Bone(fossilProps(), 2.5,
            st -> st.is(Blocks.BONE_BLOCK)));
    public static final RegistryObject<Block> FOSSIL_RIB = BLOCKS.register("fossil_rib", () -> new FurnitureBlocks.Rib(fossilProps(),
            FurnitureBlocks.shapes(new double[]{2, 0, 2, 14, 15, 16})));
    public static final RegistryObject<Block> FOSSIL_SKULL = BLOCKS.register("fossil_skull", () -> new FurnitureBlocks.Facing(fossilProps(),
            FurnitureBlocks.shapes(new double[]{3, 0, 0, 13, 13, 16})));
    public static final RegistryObject<Block> FOSSIL_PLATE = BLOCKS.register("fossil_plate", () -> new FurnitureBlocks.Facing(fossilProps(),
            FurnitureBlocks.shapes(new double[]{0, 0, 14, 16, 16, 16})));

    private static BlockBehaviour.Properties fossilProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6.0F).sound(SoundType.BONE_BLOCK).noOcclusion();
    }

    private static BlockBehaviour.Properties furnProps(SoundType snd) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(snd).noOcclusion();
    }

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<FurnitureBlocks.LockerBlockEntity>> LOCKER_BE = BLOCK_ENTITIES.register("locker",
            () -> BlockEntityType.Builder.of(FurnitureBlocks.LockerBlockEntity::new, CABINET.get(), AMMO_CRATE.get()).build(null));

    private static BlockBehaviour.Properties koiProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.METAL).noOcclusion();
    }

    /** 모드 블록을 모두 아이템으로도 쓸 수 있게(손에 들고 놓기, 부수면 그 블록이 나옴). */
    public static final java.util.List<RegistryObject<Item>> BLOCK_ITEMS = blockItems(SKY_PANEL, STATUE_STONE, STATUE_FACE,
            STATUE_EYE_LEFT, STATUE_EYE_RIGHT, STATUE_MOUTH_LEFT, STATUE_MOUTH_RIGHT, STATUE_HEAD, STATUE_HEAD_RIGHT, STATUE_NECK, STATUE_NECK_BACK,
            UTILITY_POLE, POLE_CROSSARM, WIRE_ANCHOR, POWER_LINE, PIPE_SMALL, PIPE_MEDIUM, PIPE_LARGE, PIPE_CLAMP_V, PIPE_CLAMP_H, PIPE_ELBOW_V, PIPE_ELBOW_H,
            STREET_LAMP, FLOOD_LIGHT, PENDANT_LAMP, WALL_LIGHT, CEILING_LIGHT, HEADLIGHT, UNDERWATER_LIGHT, CORE_LIGHT, RUNWAY_LIGHT,
            FLOOR_LIGHT, WALL_SCONCE, POST_LANTERN, KOI_ORANGE, KOI_WHITE, KOI_KOHAKU,
            CABINET, AMMO_CRATE, MESS_TABLE, CHAIR, CONSOLE, FOSSIL_SPINE, FOSSIL_LIMB, FOSSIL_RIB, FOSSIL_SKULL, FOSSIL_PLATE);
    public static final RegistryObject<Item> BUNK_BED_ITEM = ITEMS.register("bunk_bed",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(BUNK_BED.get(), new Item.Properties()));

    @SafeVarargs
    private static java.util.List<RegistryObject<Item>> blockItems(RegistryObject<Block>... blocks) {
        java.util.List<RegistryObject<Item>> out = new java.util.ArrayList<>();
        for (RegistryObject<Block> b : blocks) {
            out.add(ITEMS.register(b.getId().getPath(), () -> new net.minecraft.world.item.BlockItem(b.get(), new Item.Properties())));
        }
        return out;
    }

    /** 크리에이티브 전용 탭: 이 모드의 아이템과 블록을 모두 모아 둔다. */
    public static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final RegistryObject<net.minecraft.world.item.CreativeModeTab> TAB = TABS.register("main",
            () -> net.minecraft.world.item.CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.tiercity"))
                    .icon(() -> new net.minecraft.world.item.ItemStack(RIFLE.get()))
                    .displayItems((params, out) -> ITEMS.getEntries().forEach(r -> out.accept(r.get())))
                    .build());

    private static BlockBehaviour.Properties statueProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.5F, 6.0F).sound(SoundType.CALCITE);
    }

    /** 석상 블록 상태를 생성 코드(Landmarks)에 넣는다. 방향 번호: 0 남, 1 북, 2 동, 3 서. */
    static synchronized void injectStatueBlocks() {
        if (Landmarks.statueFace != null) return;
        Direction[] dirs = {Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST};
        Landmarks.statueStone = STATUE_STONE.get().defaultBlockState();
        Landmarks.statueEyeL = faced(STATUE_EYE_LEFT.get(), dirs);
        Landmarks.statueEyeR = faced(STATUE_EYE_RIGHT.get(), dirs);
        Landmarks.statueMouthL = faced(STATUE_MOUTH_LEFT.get(), dirs);
        Landmarks.statueMouthR = faced(STATUE_MOUTH_RIGHT.get(), dirs);
        Landmarks.statueHead = faced(STATUE_HEAD.get(), dirs);
        Landmarks.statueHeadR = faced(STATUE_HEAD_RIGHT.get(), dirs);
        Landmarks.statueNeck = faced(STATUE_NECK.get(), dirs);
        Landmarks.statueNeckBack = faced(STATUE_NECK_BACK.get(), dirs);
        Block[] kois = {KOI_ORANGE.get(), KOI_WHITE.get(), KOI_KOHAKU.get()};
        BlockState[][] ks = new BlockState[3][];
        for (int c = 0; c < 3; c++) {
            ks[c] = faced(kois[c], dirs);
            for (int i = 0; i < 4; i++) ks[c][i] = ks[c][i].setValue(BlockStateProperties.WATERLOGGED, true);
        }
        Landmarks.koiStates = ks;
        // 거리 설비
        Fixtures.pole = UTILITY_POLE.get().defaultBlockState();
        Fixtures.crossarm = new BlockState[]{
                POLE_CROSSARM.get().defaultBlockState().setValue(FixtureBlocks.Crossarm.AXIS, Direction.Axis.X),
                POLE_CROSSARM.get().defaultBlockState().setValue(FixtureBlocks.Crossarm.AXIS, Direction.Axis.Z)};
        BlockState[][] w = new BlockState[2][Fixtures.SAG_LEVELS];
        for (int a = 0; a < 2; a++) for (int s = 0; s < Fixtures.SAG_LEVELS; s++) {
            w[a][s] = POWER_LINE.get().defaultBlockState().setValue(FixtureBlocks.Wire.AXIS, a == 0 ? Direction.Axis.X : Direction.Axis.Z)
                    .setValue(FixtureBlocks.Wire.SAG, s);
        }
        Fixtures.wire = w;
        Direction.Axis[] ax3 = {Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z};
        BlockState[] ps = new BlockState[3], pm = new BlockState[3];
        for (int i = 0; i < 3; i++) {
            ps[i] = PIPE_SMALL.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, ax3[i]);
            pm[i] = PIPE_MEDIUM.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, ax3[i]);
        }
        Fixtures.pipeS = ps;
        Fixtures.pipeM = pm;
        BlockState[] pl = new BlockState[3];
        for (int i = 0; i < 3; i++) pl[i] = PIPE_LARGE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, ax3[i]);
        Fixtures.pipeL = pl;
        Fixtures.clampV = faced(PIPE_CLAMP_V.get(), dirs);
        Fixtures.clampH = faced(PIPE_CLAMP_H.get(), dirs);
        Fixtures.anchor = faced(WIRE_ANCHOR.get(), dirs);
        Fixtures.elbowV = faced(PIPE_ELBOW_V.get(), dirs);
        BlockState[][] eh = new BlockState[4][2];
        for (int i = 0; i < 4; i++) for (int f = 0; f < 2; f++) {
            eh[i][f] = PIPE_ELBOW_H.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dirs[i])
                    .setValue(FixtureBlocks.Elbow.FLIP, f == 1);
        }
        Fixtures.elbowH = eh;
        Fixtures.barrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        Fixtures.fuelBarrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
        Fixtures.rail = new BlockState[]{
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST),
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH)};
        Fixtures.railUp = new BlockState[]{
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_EAST),
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_WEST),
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_SOUTH),
                Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_NORTH)};
        BlockState[] lev = new BlockState[4];
        for (int i = 0; i < 4; i++) {
            lev[i] = Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(net.minecraft.world.level.block.LeverBlock.FACING, dirs[i]);
        }
        Fixtures.lever = lev;
        BlockState bar = Blocks.IRON_BARS.defaultBlockState();
        Fixtures.bars = new BlockState[]{
                bar.setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true).setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true),
                bar.setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH, true).setValue(net.minecraft.world.level.block.IronBarsBlock.SOUTH, true)};
        // 조명
        Fixtures.streetLamp = lit(STREET_LAMP.get());
        Fixtures.floodLight = lit(FLOOD_LIGHT.get());
        Fixtures.pendantLamp = lit(PENDANT_LAMP.get());
        Fixtures.wallLight = lit(WALL_LIGHT.get());
        Fixtures.ceilingLight = lit(CEILING_LIGHT.get());
        Fixtures.headlight = HEADLIGHT.get().defaultBlockState();
        Fixtures.underwaterLight = UNDERWATER_LIGHT.get().defaultBlockState();
        Fixtures.coreLight = CORE_LIGHT.get().defaultBlockState();
        Fixtures.runwayLight = RUNWAY_LIGHT.get().defaultBlockState();
        Fixtures.floorLight = FLOOR_LIGHT.get().defaultBlockState();
        Fixtures.wallSconce = WALL_SCONCE.get().defaultBlockState();
        Fixtures.postLantern = POST_LANTERN.get().defaultBlockState();
        for (BlockState[] a : new BlockState[][]{Fixtures.streetLamp, Fixtures.floodLight, Fixtures.pendantLamp, Fixtures.wallLight, Fixtures.ceilingLight}) Fixtures.registerLamps(a);
        Fixtures.registerLamps(Fixtures.headlight, Fixtures.underwaterLight, Fixtures.coreLight, Fixtures.runwayLight, Fixtures.floorLight,
                Fixtures.wallSconce, Fixtures.postLantern);
        Landmarks.metalPlant = Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        // 잠수함 가구(방향 0 남, 1 북, 2 동, 3 서 = 정면이 보는 쪽)
        BlockState[][] bunk = new BlockState[4][4];           // [위 칸 * 2 + 발 칸][방향]
        for (int i = 0; i < 4; i++) {
            BlockState b0 = BUNK_BED.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dirs[i]);
            for (int k = 0; k < 4; k++) {
                bunk[k][i] = b0.setValue(FurnitureBlocks.Bunk.HALF, k >= 2 ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER
                        : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                        .setValue(FurnitureBlocks.Bunk.PART, (k & 1) == 1 ? net.minecraft.world.level.block.state.properties.BedPart.FOOT
                        : net.minecraft.world.level.block.state.properties.BedPart.HEAD);
            }
        }
        Fixtures.bunk = bunk;
        Fixtures.cabinet = faced(CABINET.get(), dirs);
        Fixtures.ammoCrate = faced(AMMO_CRATE.get(), dirs);
        Fixtures.messTable = MESS_TABLE.get().defaultBlockState();
        Fixtures.chair = faced(CHAIR.get(), dirs);
        Fixtures.console = faced(CONSOLE.get(), dirs);
        Fixtures.ladder = faced(Blocks.LADDER, dirs);
        // 이어지는 뼈: mask = 방향(0 남, 1 북, 2 동, 3 서)마다 2비트(0 없음, 1 수평, 2 대각선 위, 3 대각선 아래) + 위(256) + 아래(512)
        BlockState[] fs = new BlockState[1024], fl = new BlockState[1024];
        FurnitureBlocks.BoneSide[] kinds = FurnitureBlocks.BoneSide.values();
        for (int m = 0; m < 1024; m++) {
            BlockState a = FOSSIL_SPINE.get().defaultBlockState(), b = FOSSIL_LIMB.get().defaultBlockState();
            for (int i = 0; i < 4; i++) {
                FurnitureBlocks.BoneSide k = kinds[(m >> (2 * i)) & 3];
                a = a.setValue(FurnitureBlocks.Bone.SIDES.get(i), k);
                b = b.setValue(FurnitureBlocks.Bone.SIDES.get(i), k);
            }
            boolean up = (m & 256) != 0, dn = (m & 512) != 0;
            fs[m] = a.setValue(FurnitureBlocks.Bone.UP, up).setValue(FurnitureBlocks.Bone.DOWN, dn);
            fl[m] = b.setValue(FurnitureBlocks.Bone.UP, up).setValue(FurnitureBlocks.Bone.DOWN, dn);
        }
        Fixtures.fossilSpine = fs;
        Fixtures.fossilLimb = fl;
        BlockState[] rib = new BlockState[16];                // [방향 * 4 + 위 * 2 + 아래]
        for (int i = 0; i < 16; i++) {
            rib[i] = FOSSIL_RIB.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dirs[i >> 2])
                    .setValue(FurnitureBlocks.Rib.UP, (i & 2) != 0).setValue(FurnitureBlocks.Rib.DOWN, (i & 1) != 0);
        }
        Fixtures.fossilRib = rib;
        Fixtures.fossilSkull = faced(FOSSIL_SKULL.get(), dirs);
        Fixtures.fossilPlate = faced(FOSSIL_PLATE.get(), dirs);
        Landmarks.statueFace = faced(STATUE_FACE.get(), dirs);
    }

    /** [0] 꺼짐, [1] 켜짐. */
    private static BlockState[] lit(Block b) {
        return new BlockState[]{b.defaultBlockState().setValue(LampBlocks.LIT, false), b.defaultBlockState().setValue(LampBlocks.LIT, true)};
    }

    private static BlockState[] faced(Block b, Direction[] dirs) {
        BlockState[] out = new BlockState[4];
        for (int i = 0; i < 4; i++) out[i] = b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dirs[i]);
        return out;
    }

    static {
        CHUNK_GENERATORS.register("layered_city", () -> LayeredCityChunkGenerator.CODEC);
    }

    public TierCityMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        CHUNK_GENERATORS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        LOOT_FUNCTIONS.register(bus);
        SOUNDS.register(bus);
        TierCityNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, TierCityConfig.SPEC);
    }
}
