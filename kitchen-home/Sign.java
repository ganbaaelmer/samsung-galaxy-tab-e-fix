import com.android.apksig.ApkSigner;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;

/** Signs an APK for Android 6: java -cp apksig.jar Sign.java in.apk out.apk key.p12 password alias */
public class Sign {
    public static void main(String[] args) throws Exception {
        char[] password = args[3].toCharArray();
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(args[2])) {
            store.load(in, password);
        }
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder("KEY",
                (PrivateKey) store.getKey(args[4], password),
                Collections.singletonList((X509Certificate) store.getCertificate(args[4]))).build();
        new ApkSigner.Builder(Collections.singletonList(signer))
                .setInputApk(new File(args[0]))
                .setOutputApk(new File(args[1]))
                .setMinSdkVersion(23)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(false)
                .build().sign();
    }
}
