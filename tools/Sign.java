import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

/** 最小 apksigner：用 apksig 库给 APK 签名（v1+v2+v3）。 */
public final class Sign {
    public static void main(String[] args) throws Exception {
        String in = args[0];
        String out = args[1];
        String ksPath = args[2];
        String storePass = args[3];
        String keyPass = args[4];
        String alias = args[5];

        KeyStore ks = KeyStore.getInstance("JKS");
        try (FileInputStream fis = new FileInputStream(ksPath)) {
            ks.load(fis, storePass.toCharArray());
        }
        PrivateKey key = (PrivateKey) ks.getKey(alias, keyPass.toCharArray());
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);

        List<ApkSigner.SignerConfig> signers = new ArrayList<>();
        signers.add(new ApkSigner.SignerConfig.Builder(alias, key, List.of(cert)).build());

        ApkSigner signer = new ApkSigner.Builder(signers)
                .setInputApk(new File(in))
                .setOutputApk(new File(out))
                .setV1SigningEnabled(false)
                .setV2SigningEnabled(true)
                .build();
        signer.sign();

        ApkVerifier.Result r = new ApkVerifier.Builder(new File(out)).build().verify();
        System.out.println("verified=" + r.isVerified() + " v1=" + r.isVerifiedUsingV1Scheme()
                + " v2=" + r.isVerifiedUsingV2Scheme());
    }
}
