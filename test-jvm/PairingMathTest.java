package dev.simvol;
import java.math.BigInteger; import java.nio.*; import java.security.*; import java.security.interfaces.*; import java.util.*; import java.util.zip.*; import java.io.*; import java.nio.file.*;
public class PairingMathTest { static void ok(String n, boolean b) { System.out.println((b ? "ok   " : "FAIL ") + n); }
 static String gen(String seed) throws Exception { byte[] v = MessageDigest.getInstance("SHA-256").digest(seed.getBytes()); while (true) { BigInteger[] p = Spake.decode(v); if (p != null) return HexFormat.of().formatHex(Spake.encode(p)); v = MessageDigest.getInstance("SHA-256").digest(v); } }
 public static void main(String[] a) throws Exception {
  ok("point M comes from BoringSSL's seed", gen("edwards25519 point generation seed (M)").equals(Spake.M)); ok("point N comes from BoringSSL's seed", gen("edwards25519 point generation seed (N)").equals(Spake.N));
  SecureRandom r = new SecureRandom(); byte[] c = "adb pair client\0".getBytes(), s = "adb pair server\0".getBytes(); boolean all = true, diff = true;
  for (int i = 0; i < 20; i++) { byte[] pw = new byte[70]; r.nextBytes(pw); Spake x = new Spake(true, c, s, pw, r), y = new Spake(false, s, c, pw, r); all &= Arrays.equals(x.finish(y.message()), y.finish(x.message())); pw[0]++; Spake z = new Spake(false, s, c, pw, r); diff &= !Arrays.equals(x.finish(z.message()), z.finish(x.message())); }
  ok("same code gives the same key, 20 times", all); ok("a wrong code gives another key", diff);
  KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair k = g.generateKeyPair(); Files.write(Paths.get("c.der"), Adb.cert(k).getEncoded()); Adb.cert(k).verify(k.getPublic()); ok("certificate verifies itself", true);
  String pub = new String(Adb.publicKey((RSAPublicKey) k.getPublic())); ok("key text", pub.endsWith(" Symbol\0")); ByteBuffer b = ByteBuffer.wrap(Base64.getDecoder().decode(pub.split(" ")[0])).order(ByteOrder.LITTLE_ENDIAN); int w = b.getInt(), n0 = b.getInt(), m0 = b.getInt(8); ok("key layout", w == 64 && n0 * m0 == -1 && b.getInt(520) == 65537);
  byte[] h = Adb.hkdf(HexFormat.of().parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b"), ""); ok("HKDF standard vector", HexFormat.of().formatHex(h).equals("8da4e775a563c18f715f802a063c5a31"));
  for (String rec : new String[]{"", "com.android.launcher3"}) for (boolean boot : new boolean[]{true, false}) { String n = "m" + rec.length() + boot + ".zip"; try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(n))) { Setup.module(z, rec, 0, boot); } }
 } }
