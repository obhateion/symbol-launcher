package dev.simvol;

import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.security.interfaces.RSAPublicKey;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.*;
import javax.net.ssl.*;

/** Talks to this phone's own wireless debugging: pairs with the six digits, then runs the setup commands. The key lives only in memory, for one setup. */
final class Adb implements Setup.Exec {
    private static final int CNXN = 0x4e584e43, STLS = 0x534c5453, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43, AUTH = 0x48545541;
    final KeyPair pair; final X509Certificate cert; private final SSLContext tls; private Socket s; private DataInputStream in; private OutputStream out; private int id;

    Adb() throws GeneralSecurityException, IOException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); pair = g.generateKeyPair(); cert = cert(pair); X509Certificate[] chain = {cert};
        X509ExtendedKeyManager k = new X509ExtendedKeyManager() {
            public String[] getClientAliases(String t, Principal[] i) { return new String[]{"a"}; } public String chooseClientAlias(String[] t, Principal[] i, Socket s) { return "a"; } public String chooseEngineClientAlias(String[] t, Principal[] i, SSLEngine e) { return "a"; }
            public String[] getServerAliases(String t, Principal[] i) { return null; } public String chooseServerAlias(String t, Principal[] i, Socket s) { return null; }
            public X509Certificate[] getCertificateChain(String a) { return chain; } public PrivateKey getPrivateKey(String a) { return pair.getPrivate(); }
        };
        // The phone's certificate says nothing about who it is; the shared code does that, and only this phone's own address is ever used.
        X509ExtendedTrustManager t = new X509ExtendedTrustManager() {
            public void checkClientTrusted(X509Certificate[] c, String a) {} public void checkServerTrusted(X509Certificate[] c, String a) {} public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            public void checkClientTrusted(X509Certificate[] c, String a, Socket s) {} public void checkServerTrusted(X509Certificate[] c, String a, Socket s) {} public void checkClientTrusted(X509Certificate[] c, String a, SSLEngine e) {} public void checkServerTrusted(X509Certificate[] c, String a, SSLEngine e) {}
        };
        tls = SSLContext.getInstance("TLSv1.3", org.conscrypt.Conscrypt.newProvider()); tls.init(new KeyManager[]{k}, new TrustManager[]{t}, new SecureRandom());
    }
    static final class WrongCode extends IOException { WrongCode() { super("wrong code"); } }

    /** The six digits plus a secret only both ends of this connection know make the password. */
    void pair(InetAddress host, int port, String code) throws IOException, GeneralSecurityException {
        try (Socket raw = new Socket()) {
            raw.connect(new InetSocketAddress(host, port), 5000); raw.setSoTimeout(10000); SSLSocket z = wrap(raw, host, port); byte[] own = org.conscrypt.Conscrypt.exportKeyingMaterial(z, "adb-label\0", null, 64), pw = cat(code.getBytes(StandardCharsets.US_ASCII), own);
            Spake k = new Spake(true, "adb pair client\0".getBytes(StandardCharsets.US_ASCII), "adb pair server\0".getBytes(StandardCharsets.US_ASCII), pw, new SecureRandom());
            DataInputStream i = new DataInputStream(z.getInputStream()); OutputStream o = z.getOutputStream(); packet(o, 0, k.message()); byte[] key = hkdf(k.finish(packet(i, 0)), "adb pairing_auth aes-128-gcm key");
            byte[] info = new byte[8192]; byte[] pub = publicKey((RSAPublicKey) pair.getPublic()); System.arraycopy(pub, 0, info, 1, pub.length); packet(o, 1, gcm(Cipher.ENCRYPT_MODE, key, info));
            byte[] back; try { back = packet(i, 1); } catch (EOFException | SocketException | SSLException e) { throw new WrongCode(); }
            try { gcm(Cipher.DECRYPT_MODE, key, back); } catch (GeneralSecurityException e) { throw new WrongCode(); }
        }
    }
    private SSLSocket wrap(Socket raw, InetAddress host, int port) throws IOException { SSLSocket z = (SSLSocket) tls.getSocketFactory().createSocket(raw, host.getHostAddress(), port, true); z.setUseClientMode(true); z.setEnabledProtocols(new String[]{"TLSv1.3"}); z.startHandshake(); return z; }
    private static void packet(OutputStream o, int type, byte[] b) throws IOException { o.write(ByteBuffer.allocate(6 + b.length).put((byte) 1).put((byte) type).putInt(b.length).put(b).array()); o.flush(); }
    private static byte[] packet(DataInputStream i, int type) throws IOException { int v = i.readUnsignedByte(), t = i.readUnsignedByte(), n = i.readInt(); if (v != 1 || t != type || n <= 0 || n > 16384) throw new IOException("unexpected pairing packet"); byte[] b = new byte[n]; i.readFully(b); return b; }
    static byte[] hkdf(byte[] secret, String info) throws GeneralSecurityException { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(new byte[32], "HmacSHA256")); byte[] prk = m.doFinal(secret); m.init(new SecretKeySpec(prk, "HmacSHA256")); m.update(info.getBytes(StandardCharsets.US_ASCII)); return Arrays.copyOf(m.doFinal(new byte[]{1}), 16); }
    /** Each side sends one sealed message, so the counter in the nonce is always zero. */
    private static byte[] gcm(int mode, byte[] key, byte[] b) throws GeneralSecurityException { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, new byte[12])); return c.doFinal(b); }

    void connect(InetAddress host, int port) throws IOException {
        close(); s = new Socket(); s.connect(new InetSocketAddress(host, port), 5000); s.setSoTimeout(60000); in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = s.getOutputStream();
        send(CNXN, 0x01000001, 262144, "host::features=cmd\0".getBytes(StandardCharsets.US_ASCII)); Msg m = read(); if (m.cmd != STLS) throw new IOException("no secure connection offered");
        send(STLS, 0x01000000, 0, new byte[0]); SSLSocket z = wrap(s, host, port); s = z; in = new DataInputStream(new BufferedInputStream(z.getInputStream())); out = z.getOutputStream(); m = read(); if (m.cmd != CNXN) throw new IOException("the phone refused the connection");
    }
    @Override public boolean root() { return false; }
    @Override public String run(String cmd) throws IOException {
        int me = ++id, peer = 0; ByteArrayOutputStream b = new ByteArrayOutputStream(); send(OPEN, me, 0, ("shell:" + cmd + "\0").getBytes(StandardCharsets.UTF_8));
        while (true) {
            Msg m = read(); if (m.b != me) continue; if (m.cmd == OKAY) peer = m.a; else if (m.cmd == WRTE) { peer = m.a; if (b.size() < 1 << 20) b.write(m.data); send(OKAY, me, peer, new byte[0]); }
            else if (m.cmd == CLSE) { if (peer != 0) send(CLSE, me, peer, new byte[0]); return b.toString("UTF-8").replace("\r", "").trim(); }
        }
    }
    @Override public void close() { try { if (s != null) s.close(); } catch (IOException ignored) {} s = null; }
    private static final class Msg { int cmd, a, b; byte[] data; }
    private void send(int cmd, int a, int b, byte[] d) throws IOException { int sum = 0; for (byte x : d) sum += x & 0xFF; out.write(ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN).putInt(cmd).putInt(a).putInt(b).putInt(d.length).putInt(sum).putInt(~cmd).put(d).array()); out.flush(); }
    private Msg read() throws IOException { byte[] h = new byte[24]; in.readFully(h); ByteBuffer q = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN); Msg m = new Msg(); m.cmd = q.getInt(); m.a = q.getInt(); m.b = q.getInt(); int n = q.getInt(); q.getInt(); if (q.getInt() != ~m.cmd || n < 0 || n > 1 << 20) throw new IOException("broken message"); m.data = new byte[n]; in.readFully(m.data); if (m.cmd == AUTH) throw new IOException("not paired"); return m; }

    /** Android's own layout for a public key: sizes and little-endian numbers, then Base64 and a name. */
    static byte[] publicKey(RSAPublicKey k) {
        BigInteger n = k.getModulus(), w = BigInteger.ONE.shiftLeft(32); ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN); b.putInt(64).putInt(w.subtract(n.modInverse(w)).intValue()); little(b, n); little(b, BigInteger.ONE.shiftLeft(4096).mod(n)); b.putInt(k.getPublicExponent().intValue());
        return (Base64.getEncoder().encodeToString(b.array()) + " Symbol\0").getBytes(StandardCharsets.US_ASCII);
    }
    private static void little(ByteBuffer b, BigInteger v) { byte[] a = v.toByteArray(); for (int i = 0; i < 256; i++) b.put(i < a.length ? a[a.length - 1 - i] : 0); }

    /** The smallest self-signed certificate that TLS accepts. */
    static X509Certificate cert(KeyPair k) throws GeneralSecurityException {
        byte[] alg = tlv(0x30, tlv(0x06, Spake.hex("2a864886f70d01010b")), tlv(0x05)), name = tlv(0x30, tlv(0x31, tlv(0x30, tlv(0x06, Spake.hex("550403")), tlv(0x0C, "Symbol".getBytes(StandardCharsets.US_ASCII)))));
        byte[] body = tlv(0x30, tlv(0xA0, tlv(0x02, new byte[]{2})), tlv(0x02, new byte[]{1}), alg, name, tlv(0x30, tlv(0x17, "200101000000Z".getBytes(StandardCharsets.US_ASCII)), tlv(0x17, "490101000000Z".getBytes(StandardCharsets.US_ASCII))), name, k.getPublic().getEncoded());
        Signature g = Signature.getInstance("SHA256withRSA"); g.initSign(k.getPrivate()); g.update(body);
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(tlv(0x30, body, alg, tlv(0x03, cat(new byte[]{0}, g.sign())))));
    }
    private static byte[] tlv(int tag, byte[]... in) { byte[] b = cat(in); int n = b.length; byte[] h = n < 128 ? new byte[]{(byte) tag, (byte) n} : n < 256 ? new byte[]{(byte) tag, (byte) 0x81, (byte) n} : new byte[]{(byte) tag, (byte) 0x82, (byte) (n >> 8), (byte) n}; return cat(h, b); }
    private static byte[] cat(byte[]... in) { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] b : in) o.write(b, 0, b.length); return o.toByteArray(); }
}
