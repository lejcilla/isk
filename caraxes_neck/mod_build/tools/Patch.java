import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Bytecode patches for Titans of the Wild: long-neck Caraxes + Caraxes sounds. */
public class Patch implements Opcodes {
   static final String ENT = "com/bloodwyrm/caraxes/entity/CaraxesEntity";
   static final String SND = "com/bloodwyrm/caraxes/CaraxesSounds";
   static final String SE = "net/minecraft/sounds/SoundEvent";
   static int changes;

   public static void main(String[] a) throws Exception {
      Path in = Paths.get(a[0]), out = Paths.get(a[1]);
      patch(in, out, "com/bloodwyrm/caraxes/client/anim/CaraxesAnimator", Patch::animator);
      patch(in, out, ENT, Patch::entity);
      patch(in, out, "com/bloodwyrm/caraxes/entity/FireBreath", Patch::fireBreath);
      patch(in, out, "com/bloodwyrm/caraxes/client/DragonProfile", cn -> {
         MethodNode m = method(cn, "<clinit>", null);
         ldcFirst(m, -114.0F, -158.83F);
         ldcFirst(m, -119.5F, -164.33F);
      });
      patch(in, out, "com/bloodwyrm/caraxes/entity/DragonBody", cn -> ldcFirst(method(cn, "<clinit>", null), -119.5F, -164.33F));
      patch(in, out, "com/bloodwyrm/caraxes/DragonSizes", cn -> ldcFirst(method(cn, "mouthForward", "(Ljava/lang/String;)D"), 1.2D, 1.6D));
      System.out.println("patch sites changed: " + changes);
   }

   interface P { void run(ClassNode cn) throws Exception; }

   static void patch(Path in, Path out, String name, P p) throws Exception {
      ClassNode cn = new ClassNode();
      new ClassReader(Files.readAllBytes(in.resolve(name + ".class"))).accept(cn, 0);
      p.run(cn);
      ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
      cn.accept(cw);
      Path dst = out.resolve(name + ".class");
      Files.createDirectories(dst.getParent());
      Files.write(dst, cw.toByteArray());
      System.out.println("patched " + name);
   }

   static MethodNode method(ClassNode cn, String name, String desc) {
      for (MethodNode m : cn.methods)
         if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) return m;
      throw new IllegalStateException("no method " + name + desc + " in " + cn.name);
   }

   static void ldcFirst(MethodNode m, Object from, Object to) {
      for (AbstractInsnNode i : m.instructions)
         if (i instanceof LdcInsnNode l && l.cst.equals(from)) { l.cst = to; changes++; return; }
      throw new IllegalStateException("constant " + from + " not found in " + m.name);
   }

   // CaraxesAnimator.animate(entity, model, partialTicks): run the neck chain after every other layer.
   static void animator(ClassNode cn) {
      MethodNode m = method(cn, "animate", "(L" + ENT + ";Lcom/bloodwyrm/caraxes/client/model/BedrockModel;F)V");
      int n = 0;
      for (AbstractInsnNode i : m.instructions.toArray()) {
         if (i.getOpcode() == RETURN) {
            InsnList l = new InsnList();
            l.add(new VarInsnNode(ALOAD, 1));
            l.add(new VarInsnNode(ALOAD, 2));
            l.add(new VarInsnNode(ALOAD, 0));
            l.add(new FieldInsnNode(GETFIELD, cn.name, "input", "Lcom/bloodwyrm/caraxes/client/anim/AnimInput;"));
            l.add(new MethodInsnNode(INVOKESTATIC, "com/bloodwyrm/caraxes/client/anim/NeckChain", "apply",
               "(L" + ENT + ";Lcom/bloodwyrm/caraxes/client/model/BedrockModel;Lcom/bloodwyrm/caraxes/client/anim/AnimInput;)V", false));
            m.instructions.insertBefore(i, l);
            n++;
         }
      }
      if (n == 0) throw new IllegalStateException("no return in animate");
      changes += n;
   }

   static void entity(ClassNode cn) {
      // playSound(sound, volume, pitch): swap the vanilla stand-ins for Caraxes's voice
      MethodNode ps = method(cn, "m_5496_", "(L" + SE + ";FF)V");
      InsnList l = new InsnList();
      l.add(new VarInsnNode(ALOAD, 0));
      l.add(new VarInsnNode(ALOAD, 1));
      l.add(new VarInsnNode(FLOAD, 3));
      l.add(new MethodInsnNode(INVOKESTATIC, SND, "pitch", "(L" + ENT + ";L" + SE + ";F)F", false));
      l.add(new VarInsnNode(FSTORE, 3));
      l.add(new VarInsnNode(ALOAD, 0));
      l.add(new VarInsnNode(ALOAD, 1));
      l.add(new MethodInsnNode(INVOKESTATIC, SND, "remap", "(L" + ENT + ";L" + SE + ";)L" + SE + ";", false));
      l.add(new VarInsnNode(ASTORE, 1));
      ps.instructions.insert(l);
      changes++;
      for (MethodNode m : cn.methods)
         for (String s : new String[]{"m_7515_", "m_7975_", "m_5592_", "m_6121_", "m_8100_"})
            if (m.name.equals(s)) throw new IllegalStateException(s + " already exists");
      String sup = cn.superName;
      // getAmbientSound
      MethodNode m = new MethodNode(ACC_PUBLIC, "m_7515_", "()L" + SE + ";", null, null);
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new MethodInsnNode(INVOKESTATIC, SND, "ambient", "(L" + ENT + ";)L" + SE + ";", false));
      m.instructions.add(new InsnNode(ARETURN));
      cn.methods.add(m);
      // getHurtSound(DamageSource)
      m = new MethodNode(ACC_PUBLIC, "m_7975_", "(Lnet/minecraft/world/damagesource/DamageSource;)L" + SE + ";", null, null);
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new VarInsnNode(ALOAD, 1));
      m.instructions.add(new MethodInsnNode(INVOKESPECIAL, sup, "m_7975_", "(Lnet/minecraft/world/damagesource/DamageSource;)L" + SE + ";", false));
      m.instructions.add(new MethodInsnNode(INVOKESTATIC, SND, "hurt", "(L" + ENT + ";L" + SE + ";)L" + SE + ";", false));
      m.instructions.add(new InsnNode(ARETURN));
      cn.methods.add(m);
      // getDeathSound
      m = new MethodNode(ACC_PUBLIC, "m_5592_", "()L" + SE + ";", null, null);
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new MethodInsnNode(INVOKESPECIAL, sup, "m_5592_", "()L" + SE + ";", false));
      m.instructions.add(new MethodInsnNode(INVOKESTATIC, SND, "death", "(L" + ENT + ";L" + SE + ";)L" + SE + ";", false));
      m.instructions.add(new InsnNode(ARETURN));
      cn.methods.add(m);
      // getSoundVolume
      m = new MethodNode(ACC_PUBLIC, "m_6121_", "()F", null, null);
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new MethodInsnNode(INVOKESPECIAL, sup, "m_6121_", "()F", false));
      m.instructions.add(new MethodInsnNode(INVOKESTATIC, SND, "volume", "(L" + ENT + ";F)F", false));
      m.instructions.add(new InsnNode(FRETURN));
      cn.methods.add(m);
      // getAmbientSoundInterval
      m = new MethodNode(ACC_PUBLIC, "m_8100_", "()I", null, null);
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new VarInsnNode(ALOAD, 0));
      m.instructions.add(new MethodInsnNode(INVOKESPECIAL, sup, "m_8100_", "()I", false));
      m.instructions.add(new MethodInsnNode(INVOKESTATIC, SND, "interval", "(L" + ENT + ";I)I", false));
      m.instructions.add(new InsnNode(IRETURN));
      cn.methods.add(m);
      changes += 5;
   }

   // FireBreath: the ENDER_DRAGON_GROWL that opens a breath becomes Caraxes's fire rumble.
   static void fireBreath(ClassNode cn) {
      int n = 0;
      for (MethodNode m : cn.methods) {
         for (AbstractInsnNode i : m.instructions.toArray()) {
            if (i instanceof FieldInsnNode f && f.getOpcode() == GETSTATIC && f.owner.equals("net/minecraft/sounds/SoundEvents") && f.name.equals("f_11894_")) {
               if ((m.access & ACC_STATIC) == 0 || !m.desc.startsWith("(L" + ENT + ";"))
                  throw new IllegalStateException("unexpected growl site in " + m.name + m.desc);
               InsnList l = new InsnList();
               l.add(new VarInsnNode(ALOAD, 0));
               l.add(new InsnNode(SWAP));
               l.add(new MethodInsnNode(INVOKESTATIC, SND, "breath", "(L" + ENT + ";L" + SE + ";)L" + SE + ";", false));
               m.instructions.insert(i, l);
               n++;
            }
         }
      }
      if (n != 1) throw new IllegalStateException("growl sites in FireBreath: " + n);
      changes += n;
   }
}
