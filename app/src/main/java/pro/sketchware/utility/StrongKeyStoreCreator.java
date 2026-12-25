package pro.sketchware.utility;

import org.spongycastle.jce.X509Principal;
import org.spongycastle.x509.X509V3CertificateGenerator;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Date;

import kellinwood.security.zipsigner.optional.KeyStoreFileManager;

public final class StrongKeyStoreCreator {

    public static final int KEY_SIZE_BITS = 2048;
    public static final String CERT_SIGNATURE_ALGORITHM = "SHA256withRSA";
    public static final int DEFAULT_VALIDITY_YEARS = 25;
    public static final String DEFAULT_DN = "CN=Android, OU=Dev, O=Sketchware, L=Jakarta, ST=JK, C=ID";

    private static final long MILLIS_PER_DAY = 1000L * 60L * 60L * 24L;
    private static final long MILLIS_PER_YEAR = MILLIS_PER_DAY * 365L;

    private StrongKeyStoreCreator() {
    }

    public static byte[] createKeystore(String distinguishedName, int validityYears,
                                        String alias, char[] password) throws Exception {
        return createKeystore(distinguishedName, validityYears, alias, password, "release_key.jks");
    }

    public static byte[] createKeystore(String distinguishedName, int validityYears,
                                        String alias, char[] password, String fileName) throws Exception {
        String cleanAlias = alias == null ? "" : alias.trim();
        if (cleanAlias.isEmpty() || !cleanAlias.matches("[A-Za-z0-9._-]{2,64}")) {
            throw new IllegalArgumentException("Alias must be 2-64 chars (letters, numbers, ., _, -)");
        }
        if (password == null || password.length < 8) {
            throw new IllegalArgumentException("Keystore password must be at least 8 characters");
        }

        int years = Math.max(validityYears, DEFAULT_VALIDITY_YEARS);
        String dn = (distinguishedName == null || distinguishedName.trim().isEmpty())
                ? DEFAULT_DN
                : distinguishedName.trim();

        KeyPair keyPair = generateKeyPair();
        X509Certificate certificate = generateCertificate(dn, years, keyPair);

        String targetName = (fileName == null || fileName.trim().isEmpty()) ? "release_key.jks" : fileName.trim();
        KeyStore keyStore = KeyStoreFileManager.createKeyStore(targetName, password);
        keyStore.setKeyEntry(cleanAlias, keyPair.getPrivate(), password, new Certificate[]{certificate});

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        keyStore.store(output, password);
        return output.toByteArray();
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(KEY_SIZE_BITS, new SecureRandom());
        return generator.generateKeyPair();
    }

    private static X509Certificate generateCertificate(String distinguishedName, int validityYears,
                                                       KeyPair keyPair) throws Exception {
        X509V3CertificateGenerator generator = new X509V3CertificateGenerator();

        SecureRandom random = new SecureRandom();
        BigInteger serialNumber = new BigInteger(64, random).abs();
        if (serialNumber.signum() == 0) {
            serialNumber = BigInteger.ONE;
        }
        generator.setSerialNumber(serialNumber);

        X509Principal principal = new X509Principal(distinguishedName);
        generator.setIssuerDN(principal);
        generator.setSubjectDN(principal);

        long now = System.currentTimeMillis();
        long validityMillis = MILLIS_PER_YEAR * (long) validityYears;
        generator.setNotBefore(new Date(now - MILLIS_PER_DAY));
        generator.setNotAfter(new Date(now + validityMillis));

        generator.setPublicKey(keyPair.getPublic());
        generator.setSignatureAlgorithm(CERT_SIGNATURE_ALGORITHM);

        return generator.generate(keyPair.getPrivate());
    }
}
