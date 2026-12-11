package dev.simvol;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.*;
import java.util.Arrays;

/** SPAKE2 over edwards25519, the client's side, exactly as Android's pairing expects it (BoringSSL's variant). Proves both sides know the code without sending it. */
final class Spake {
    private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19)), L = BigInteger.ONE.shiftLeft(252).add(new BigInteger("27742317777372353535851937790883648493"));
    private static final BigInteger D = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P), I = BigInteger.TWO.modPow(P.subtract(BigInteger.ONE).shiftRight(2), P);
    static final String M = "5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e", N = "10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778";
    private static final BigInteger[] ZERO = {BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO}, B = decode(le(BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)));

    private final boolean first; private final byte[] me, them, hash, mine; private final BigInteger key, pass;

    /** first is the side that asks for the pairing; the other one exists for tests. */
    Spake(boolean first, byte[] me, byte[] them, byte[] password, SecureRandom r) throws GeneralSecurityException {
        this.first = first; this.me = me; this.them = them; byte[] x = new byte[64]; r.nextBytes(x); key = num(x).mod(L).shiftLeft(3);
        hash = MessageDigest.getInstance("SHA-512").digest(password); BigInteger w = num(hash).mod(L);
        // BoringSSL keeps its first release compatible by adding multiples of the order until the scalar is divisible by 8.
        for (int i = 0; i < 3; i++) if (w.testBit(i)) w = w.add(L.shiftLeft(i));
        pass = w; mine = encode(add(mul(B, key), mul(decode(hex(first ? M : N)), pass)));
    }
    byte[] message() { return mine.clone(); }
    byte[] finish(byte[] theirs) throws GeneralSecurityException {
        BigInteger[] q = decode(theirs); if (q == null) throw new GeneralSecurityException("bad point"); BigInteger[] m = mul(decode(hex(first ? N : M)), pass);
        byte[] shared = encode(mul(add(q, new BigInteger[]{P.subtract(m[0]).mod(P), m[1], m[2], P.subtract(m[3]).mod(P)}), key)); MessageDigest h = MessageDigest.getInstance("SHA-512");
        for (byte[] b : first ? new byte[][]{me, them, mine, theirs, shared, hash} : new byte[][]{them, me, theirs, mine, shared, hash}) { h.update(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(b.length).array()); h.update(b); }
        return h.digest();
    }
    private static BigInteger[] add(BigInteger[] p, BigInteger[] q) {
        BigInteger a = p[1].subtract(p[0]).multiply(q[1].subtract(q[0])).mod(P), b = p[1].add(p[0]).multiply(q[1].add(q[0])).mod(P), c = p[3].multiply(q[3]).mod(P).multiply(D).shiftLeft(1).mod(P), d = p[2].multiply(q[2]).shiftLeft(1).mod(P);
        BigInteger e = b.subtract(a), f = d.subtract(c), g = d.add(c), h = b.add(a); return new BigInteger[]{e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P)};
    }
    private static BigInteger[] mul(BigInteger[] p, BigInteger n) { BigInteger[] r = ZERO; for (int i = n.bitLength() - 1; i >= 0; i--) { r = add(r, r); if (n.testBit(i)) r = add(r, p); } return r; }
    static byte[] encode(BigInteger[] p) { BigInteger z = p[2].modInverse(P), x = p[0].multiply(z).mod(P); byte[] b = le(p[1].multiply(z).mod(P)); if (x.testBit(0)) b[31] |= (byte) 0x80; return b; }
    static BigInteger[] decode(byte[] b) {
        if (b.length != 32) return null; byte[] c = b.clone(); boolean odd = c[31] < 0; c[31] &= 0x7F; BigInteger y = num(c); if (y.compareTo(P) >= 0) return null;
        BigInteger yy = y.multiply(y).mod(P), xx = yy.subtract(BigInteger.ONE).multiply(D.multiply(yy).add(BigInteger.ONE).modInverse(P)).mod(P), x = xx.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P);
        if (!x.multiply(x).subtract(xx).mod(P).equals(BigInteger.ZERO)) x = x.multiply(I).mod(P); if (!x.multiply(x).subtract(xx).mod(P).equals(BigInteger.ZERO)) return null;
        if (x.testBit(0) != odd) x = P.subtract(x).mod(P); return new BigInteger[]{x, y, BigInteger.ONE, x.multiply(y).mod(P)};
    }
    private static BigInteger num(byte[] b) { byte[] r = new byte[b.length]; for (int i = 0; i < b.length; i++) r[i] = b[b.length - 1 - i]; return new BigInteger(1, r); }
    private static byte[] le(BigInteger v) { byte[] b = v.toByteArray(), r = new byte[32]; for (int i = 0; i < b.length && i < 32; i++) r[i] = b[b.length - 1 - i]; return r; }
    static byte[] hex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }
}
