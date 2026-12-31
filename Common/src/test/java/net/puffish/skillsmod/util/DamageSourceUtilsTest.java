package net.puffish.skillsmod.util;

import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.puffish.skillsmod.access.DamageSourceAccess;
import net.puffish.skillsmod.mixin.CombatTrackerMixin;
import net.puffish.skillsmod.mixin.DamageSourceMixin;
import net.puffish.skillsmod.mixin.LivingEntityMixin;
import net.puffish.skillsmod.mixin.PlayerMixin;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class DamageSourceUtilsTest {

	private static final String DAMAGE_SOURCE_ACCESS_INTERNAL = "net/puffish/skillsmod/access/DamageSourceAccess";
	private static final String ACCESS_PACKAGE_PREFIX = "net/puffish/skillsmod/access/";
	private static final String EXPECTED_INIT_TARGET =
			"<init>(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;)V";

	private static Holder<DamageType> testDamageType;

	@BeforeAll
	public static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		testDamageType = Holder.direct(new DamageType("puffish_skills_test", 0.0f));
	}

	@Test
	public void testNullDamageSourceReturnsEmpty() {
		Assertions.assertEquals(Optional.empty(), DamageSourceUtils.getWeapon(null));
	}

	@Test
	public void testNonMixedVanillaDamageSourceDoesNotThrowClassCastException() {
		var source = new DamageSource(testDamageType);

		Assertions.assertFalse(source instanceof DamageSourceAccess);
		Assertions.assertEquals(Optional.empty(), DamageSourceUtils.getWeapon(source));
	}

	@Test
	public void testNonMixedCustomDamageSourceSubclassFallsBackToWeaponItem() {
		var sword = new ItemStack(Holder.direct(Items.DIAMOND_SWORD));
		var source = new NonMixedCustomDamageSource(testDamageType, sword);

		Assertions.assertFalse(source instanceof DamageSourceAccess);
		var weapon = DamageSourceUtils.getWeapon(source);
		Assertions.assertTrue(weapon.isPresent());
		Assertions.assertSame(sword, weapon.orElseThrow());
	}

	@Test
	public void testNonMixedCustomDamageSourceWithEmptyOrNullWeaponReturnsEmpty() {
		var emptySource = new NonMixedCustomDamageSource(testDamageType, ItemStack.EMPTY);
		var nullSource = new NonMixedCustomDamageSource(testDamageType, null);

		Assertions.assertFalse(emptySource instanceof DamageSourceAccess);
		Assertions.assertFalse(nullSource instanceof DamageSourceAccess);
		Assertions.assertEquals(Optional.empty(), DamageSourceUtils.getWeapon(emptySource));
		Assertions.assertEquals(Optional.empty(), DamageSourceUtils.getWeapon(nullSource));
	}

	@Test
	public void testMixedDamageSourcePrefersDamageSourceAccessWeapon() {
		var capturedWeapon = new ItemStack(Holder.direct(Items.IRON_SWORD));
		var fallbackWeapon = new ItemStack(Holder.direct(Items.DIAMOND_SWORD));
		var source = new MixedDamageSource(testDamageType, Optional.of(capturedWeapon), fallbackWeapon);

		Assertions.assertTrue(source instanceof DamageSourceAccess);
		var weapon = DamageSourceUtils.getWeapon(source);
		Assertions.assertTrue(weapon.isPresent());
		Assertions.assertSame(capturedWeapon, weapon.orElseThrow());
	}

	@Test
	public void testMixedDamageSourcePreservesPresentEmptyStack() {
		var fallbackWeapon = new ItemStack(Holder.direct(Items.DIAMOND_SWORD));
		var source = new MixedDamageSource(testDamageType, Optional.of(ItemStack.EMPTY), fallbackWeapon);

		var weapon = DamageSourceUtils.getWeapon(source);
		Assertions.assertTrue(weapon.isPresent());
		Assertions.assertSame(ItemStack.EMPTY, weapon.orElseThrow());
	}

	@Test
	public void testMixedDamageSourceFallsBackWhenAccessReturnsEmptyOrNull() {
		var fallbackWeapon = new ItemStack(Holder.direct(Items.BOW));
		var emptyAccessSource = new MixedDamageSource(testDamageType, Optional.empty(), fallbackWeapon);
		var nullAccessSource = new MixedDamageSource(testDamageType, null, fallbackWeapon);
		var noWeaponSource = new MixedDamageSource(testDamageType, Optional.empty(), null);

		Assertions.assertSame(fallbackWeapon, DamageSourceUtils.getWeapon(emptyAccessSource).orElseThrow());
		Assertions.assertSame(fallbackWeapon, DamageSourceUtils.getWeapon(nullAccessSource).orElseThrow());
		Assertions.assertEquals(Optional.empty(), DamageSourceUtils.getWeapon(noWeaponSource));
	}

	@Test
	public void testMixinConfigAndDamageSourceTargetDescriptor() throws Exception {
		try (var stream = DamageSourceUtilsTest.class.getResourceAsStream("/puffish_skills.mixins.json")) {
			Assertions.assertNotNull(stream, "puffish_skills.mixins.json must be present on classpath");
			var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			Assertions.assertTrue(root.get("required").getAsBoolean());
			Assertions.assertEquals("net.puffish.skillsmod.mixin", root.get("package").getAsString());

			var mixins = new HashSet<String>();
			for (var element : root.getAsJsonArray("mixins")) {
				mixins.add(element.getAsString());
			}
			Assertions.assertTrue(mixins.contains("DamageSourceMixin"));
			Assertions.assertTrue(mixins.contains("CombatTrackerMixin"));
			Assertions.assertTrue(mixins.contains("LivingEntityMixin"));
			Assertions.assertTrue(mixins.contains("PlayerMixin"));
			Assertions.assertTrue(mixins.contains("LevelChunkMixin"));
		}

		// Verify DamageSource declares the exact canonical 4-arg constructor targeted by DamageSourceMixin.
		var canonicalConstructor = DamageSource.class.getDeclaredConstructor(
				Holder.class,
				Entity.class,
				Entity.class,
				Vec3.class
		);
		Assertions.assertNotNull(canonicalConstructor);

		var mixinClass = ClassFileInfo.read(DamageSourceMixin.class);
		Assertions.assertTrue(
				mixinClass.interfaces.contains(DAMAGE_SOURCE_ACCESS_INTERNAL),
				"DamageSourceMixin must implement DamageSourceAccess"
		);
		Assertions.assertTrue(
				mixinClass.utf8Constants.contains(EXPECTED_INIT_TARGET),
				"DamageSourceMixin must target the explicit canonical DamageSource constructor descriptor"
		);
		Assertions.assertFalse(
				mixinClass.methodAnnotations("puffish_skills$getWeapon")
						.contains("Lorg/spongepowered/asm/mixin/Unique;"),
				"Interface override puffish_skills$getWeapon must not be annotated @Unique"
		);
	}

	@Test
	public void testCombatMixinsHaveNoUnguardedAccessCasts() throws Exception {
		for (var mixinType : List.of(CombatTrackerMixin.class, LivingEntityMixin.class, PlayerMixin.class)) {
			var classInfo = ClassFileInfo.read(mixinType);
			for (var method : classInfo.methods) {
				Assertions.assertFalse(
						method.checkcastTargets.contains(DAMAGE_SOURCE_ACCESS_INTERNAL),
						mixinType.getSimpleName() + "." + method.name
								+ " must not directly cast to DamageSourceAccess"
				);
				for (var castTarget : method.checkcastTargets) {
					if (castTarget.startsWith(ACCESS_PACKAGE_PREFIX)) {
						Assertions.assertTrue(
								method.instanceofTargets.contains(castTarget),
								mixinType.getSimpleName() + "." + method.name
										+ " performs unguarded checkcast to " + castTarget
						);
					}
				}
			}
		}

		var utilsInfo = ClassFileInfo.read(DamageSourceUtils.class);
		var getWeaponMethod = utilsInfo.methods.stream()
				.filter(method -> method.name.equals("getWeapon"))
				.findFirst()
				.orElseThrow();
		Assertions.assertTrue(
				getWeaponMethod.instanceofTargets.contains(DAMAGE_SOURCE_ACCESS_INTERNAL),
				"DamageSourceUtils.getWeapon must guard DamageSourceAccess with instanceof"
		);
	}

	private static class NonMixedCustomDamageSource extends DamageSource {
		private final ItemStack weapon;

		private NonMixedCustomDamageSource(Holder<DamageType> type, ItemStack weapon) {
			super(type);
			this.weapon = weapon;
		}

		@Override
		public ItemStack getWeaponItem() {
			return weapon;
		}
	}

	private static class MixedDamageSource extends NonMixedCustomDamageSource implements DamageSourceAccess {
		private final Optional<ItemStack> accessWeapon;

		private MixedDamageSource(Holder<DamageType> type, Optional<ItemStack> accessWeapon, ItemStack fallbackWeapon) {
			super(type, fallbackWeapon);
			this.accessWeapon = accessWeapon;
		}

		@Override
		public Optional<ItemStack> puffish_skills$getWeapon() {
			return accessWeapon;
		}
	}

	private static final class ClassFileInfo {
		private final Set<String> utf8Constants;
		private final Set<String> interfaces;
		private final List<MethodInfo> methods;

		private ClassFileInfo(Set<String> utf8Constants, Set<String> interfaces, List<MethodInfo> methods) {
			this.utf8Constants = utf8Constants;
			this.interfaces = interfaces;
			this.methods = methods;
		}

		private Set<String> methodAnnotations(String name) {
			return methods.stream()
					.filter(method -> method.name.equals(name))
					.findFirst()
					.map(method -> method.annotations)
					.orElse(Set.of());
		}

		private static ClassFileInfo read(Class<?> clazz) throws IOException {
			var resource = "/" + clazz.getName().replace('.', '/') + ".class";
			try (var stream = clazz.getResourceAsStream(resource)) {
				Assertions.assertNotNull(stream, "Class resource not found: " + resource);
				return parse(stream.readAllBytes());
			}
		}

		private static ClassFileInfo parse(byte[] bytes) throws IOException {
			var in = new DataInputStream(new ByteArrayInputStream(bytes));
			Assertions.assertEquals(0xCAFEBABE, in.readInt());
			in.readUnsignedShort(); // minor
			in.readUnsignedShort(); // major

			int cpCount = in.readUnsignedShort();
			var utf8 = new String[cpCount];
			var classNameIndex = new int[cpCount];
			var utf8Set = new HashSet<String>();
			for (int i = 1; i < cpCount; i++) {
				int tag = in.readUnsignedByte();
				switch (tag) {
					case 1 -> {
						String value = in.readUTF();
						utf8[i] = value;
						utf8Set.add(value);
					}
					case 3, 4 -> in.readInt();
					case 5, 6 -> {
						in.readLong();
						i++;
					}
					case 7 -> classNameIndex[i] = in.readUnsignedShort();
					case 8, 16, 19, 20 -> in.readUnsignedShort();
					case 9, 10, 11, 12, 17, 18 -> {
						in.readUnsignedShort();
						in.readUnsignedShort();
					}
					case 15 -> {
						in.readUnsignedByte();
						in.readUnsignedShort();
					}
					default -> throw new IOException("Unsupported constant pool tag: " + tag);
				}
			}

			in.readUnsignedShort(); // access_flags
			in.readUnsignedShort(); // this_class
			in.readUnsignedShort(); // super_class

			int interfacesCount = in.readUnsignedShort();
			var interfaces = new HashSet<String>();
			for (int i = 0; i < interfacesCount; i++) {
				int idx = in.readUnsignedShort();
				interfaces.add(utf8[classNameIndex[idx]]);
			}

			int fieldsCount = in.readUnsignedShort();
			for (int i = 0; i < fieldsCount; i++) {
				in.readUnsignedShort();
				in.readUnsignedShort();
				in.readUnsignedShort();
				skipAttributes(in);
			}

			int methodsCount = in.readUnsignedShort();
			var methods = new ArrayList<MethodInfo>(methodsCount);
			for (int i = 0; i < methodsCount; i++) {
				in.readUnsignedShort(); // access
				String name = utf8[in.readUnsignedShort()];
				in.readUnsignedShort(); // descriptor
				int attrsCount = in.readUnsignedShort();
				var checkcastTargets = new HashSet<String>();
				var instanceofTargets = new HashSet<String>();
				var annotations = new HashSet<String>();
				for (int a = 0; a < attrsCount; a++) {
					String attrName = utf8[in.readUnsignedShort()];
					int attrLen = in.readInt();
					byte[] attrBytes = in.readNBytes(attrLen);
					if ("Code".equals(attrName)) {
						scanCodeAttribute(attrBytes, utf8, classNameIndex, checkcastTargets, instanceofTargets);
					} else if ("RuntimeVisibleAnnotations".equals(attrName)
							|| "RuntimeInvisibleAnnotations".equals(attrName)) {
						scanAnnotationsAttribute(attrBytes, utf8, annotations);
					}
				}
				methods.add(new MethodInfo(name, checkcastTargets, instanceofTargets, annotations));
			}

			return new ClassFileInfo(utf8Set, interfaces, methods);
		}

		private static void skipAttributes(DataInputStream in) throws IOException {
			int count = in.readUnsignedShort();
			for (int i = 0; i < count; i++) {
				in.readUnsignedShort();
				int len = in.readInt();
				in.readNBytes(len);
			}
		}

		private static void scanAnnotationsAttribute(
				byte[] attrBytes,
				String[] utf8,
				Set<String> annotations
		) throws IOException {
			var in = new DataInputStream(new ByteArrayInputStream(attrBytes));
			int numAnnotations = in.readUnsignedShort();
			for (int i = 0; i < numAnnotations; i++) {
				String type = utf8[in.readUnsignedShort()];
				annotations.add(type);
				int numPairs = in.readUnsignedShort();
				for (int p = 0; p < numPairs; p++) {
					in.readUnsignedShort(); // element_name_index
					skipElementValue(in);
				}
			}
		}

		private static void skipElementValue(DataInputStream in) throws IOException {
			int tag = in.readUnsignedByte();
			switch (tag) {
				case 'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z', 's', 'c' -> in.readUnsignedShort();
				case 'e' -> {
					in.readUnsignedShort();
					in.readUnsignedShort();
				}
				case '@' -> {
					in.readUnsignedShort();
					int pairs = in.readUnsignedShort();
					for (int i = 0; i < pairs; i++) {
						in.readUnsignedShort();
						skipElementValue(in);
					}
				}
				case '[' -> {
					int numValues = in.readUnsignedShort();
					for (int i = 0; i < numValues; i++) {
						skipElementValue(in);
					}
				}
				default -> throw new IOException("Unsupported annotation element tag: " + (char) tag);
			}
		}

		private static void scanCodeAttribute(
				byte[] attrBytes,
				String[] utf8,
				int[] classNameIndex,
				Set<String> checkcastTargets,
				Set<String> instanceofTargets
		) throws IOException {
			var in = new DataInputStream(new ByteArrayInputStream(attrBytes));
			in.readUnsignedShort(); // max_stack
			in.readUnsignedShort(); // max_locals
			int codeLength = in.readInt();
			byte[] code = in.readNBytes(codeLength);

			int pc = 0;
			while (pc < code.length) {
				int op = code[pc] & 0xFF;
				if (op == 0xC0) { // checkcast
					int cpIdx = ((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF);
					checkcastTargets.add(utf8[classNameIndex[cpIdx]]);
					pc += 3;
				} else if (op == 0xC1) { // instanceof
					int cpIdx = ((code[pc + 1] & 0xFF) << 8) | (code[pc + 2] & 0xFF);
					instanceofTargets.add(utf8[classNameIndex[cpIdx]]);
					pc += 3;
				} else {
					pc += instructionLength(code, pc, op);
				}
			}
		}

		private static int instructionLength(byte[] code, int pc, int op) throws IOException {
			return switch (op) {
				case 0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F,
						0x1A, 0x1B, 0x1C, 0x1D, 0x1E, 0x1F, 0x20, 0x21, 0x22, 0x23, 0x24, 0x25, 0x26, 0x27, 0x28, 0x29,
						0x2A, 0x2B, 0x2C, 0x2D, 0x2E, 0x2F, 0x30, 0x31, 0x32, 0x33, 0x34, 0x35,
						0x3B, 0x3C, 0x3D, 0x3E, 0x3F, 0x40, 0x41, 0x42, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49, 0x4A,
						0x4B, 0x4C, 0x4D, 0x4E, 0x4F, 0x50, 0x51, 0x52, 0x53, 0x54, 0x55, 0x56,
						0x57, 0x58, 0x59, 0x5A, 0x5B, 0x5C, 0x5D, 0x5E, 0x5F,
						0x60, 0x61, 0x62, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68, 0x69, 0x6A, 0x6B, 0x6C, 0x6D, 0x6E, 0x6F,
						0x70, 0x71, 0x72, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7A, 0x7B, 0x7C, 0x7D, 0x7E, 0x7F,
						0x80, 0x81, 0x82, 0x83, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8A, 0x8B, 0x8C, 0x8D, 0x8E, 0x8F,
						0x90, 0x91, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98,
						0xAC, 0xAD, 0xAE, 0xAF, 0xB0, 0xB1, 0xBE, 0xBF, 0xC2, 0xC3 -> 1;
				case 0x10, 0x12, 0x15, 0x16, 0x17, 0x18, 0x19, 0x36, 0x37, 0x38, 0x39, 0x3A, 0xA9, 0xBC -> 2;
				case 0x11, 0x13, 0x14, 0x84,
						0x99, 0x9A, 0x9B, 0x9C, 0x9D, 0x9E, 0x9F, 0xA0, 0xA1, 0xA2, 0xA3, 0xA4, 0xA5, 0xA6, 0xA7, 0xA8,
						0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xBB, 0xBD, 0xC0, 0xC1, 0xC6, 0xC7 -> 3;
				case 0xC5 -> 4;
				case 0xB9, 0xBA, 0xC8, 0xC9 -> 5;
				case 0xC4 -> (code[pc + 1] & 0xFF) == 0x84 ? 6 : 4; // wide
				case 0xAA -> { // tableswitch
					int pad = (4 - ((pc + 1) & 3)) & 3;
					int base = pc + 1 + pad;
					int low = readInt(code, base + 4);
					int high = readInt(code, base + 8);
					yield (base - pc) + 12 + (high - low + 1) * 4;
				}
				case 0xAB -> { // lookupswitch
					int pad = (4 - ((pc + 1) & 3)) & 3;
					int base = pc + 1 + pad;
					int npairs = readInt(code, base + 4);
					yield (base - pc) + 8 + npairs * 8;
				}
				default -> throw new IOException("Unsupported opcode: 0x" + Integer.toHexString(op));
			};
		}

		private static int readInt(byte[] code, int offset) {
			return ((code[offset] & 0xFF) << 24)
					| ((code[offset + 1] & 0xFF) << 16)
					| ((code[offset + 2] & 0xFF) << 8)
					| (code[offset + 3] & 0xFF);
		}
	}

	private record MethodInfo(
			String name,
			Set<String> checkcastTargets,
			Set<String> instanceofTargets,
			Set<String> annotations
	) { }

}
