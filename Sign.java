import com.android.apksig.*;
import java.io.*; import java.security.*; import java.security.cert.X509Certificate; import java.util.*;
public class Sign {
  public static void main(String[] a) throws Exception {
    Properties p = new Properties(); try (var r = new FileReader("signing.properties")) { p.load(r); }
    char[] pw = p.getProperty("password").toCharArray();
    KeyStore k = KeyStore.getInstance("PKCS12"); try (var in = new FileInputStream("tally.keystore")) { k.load(in, pw); }
    var s = new ApkSigner.SignerConfig.Builder("tally", (PrivateKey) k.getKey("tally", pw), List.of((X509Certificate) k.getCertificate("tally"))).build();
    new ApkSigner.Builder(List.of(s)).setInputApk(new File(a[0])).setOutputApk(new File(a[1])).setMinSdkVersion(26)
      .setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).build().sign();
    var v = new ApkVerifier.Builder(new File(a[1])).build().verify();
    System.out.println("verified=" + v.isVerified() + " v2=" + v.isVerifiedUsingV2Scheme() + " v3=" + v.isVerifiedUsingV3Scheme() + " errors=" + v.getErrors() + " warnings=" + v.getWarnings());
    if (!v.isVerified()) System.exit(1);
  }
}
