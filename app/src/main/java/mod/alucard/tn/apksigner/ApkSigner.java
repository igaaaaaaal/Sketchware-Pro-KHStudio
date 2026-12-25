package mod.alucard.tn.apksigner;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.apksig.ApkSigner.SignerConfig;
import com.android.apksig.KeyConfig;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyStore;
import kellinwood.security.zipsigner.optional.KeyStoreFileManager;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import mod.jbk.build.BuiltInLibraries;

public class ApkSigner {

    private static final File EXTRACTED_TESTKEY_FILES_DIRECTORY =
            new File(BuiltInLibraries.EXTRACTED_COMPILE_ASSETS_PATH, "testkey");

    public void signWithTestKey(@NonNull String inputPath, @NonNull String outputPath,
                                @Nullable LogCallback callback) {
        LogCallback.errorCount.set(0);
        try (LogWriter logger = new LogWriter(callback)) {
            long startMs = System.currentTimeMillis();
            logger.write("Signing APK with testkey using direct ApkSigner API...\n");

            File keyFile = new File(EXTRACTED_TESTKEY_FILES_DIRECTORY, "testkey.pk8");
            File certFile = new File(EXTRACTED_TESTKEY_FILES_DIRECTORY, "testkey.x509.pem");

            PrivateKey privateKey = readPrivateKey(keyFile);
            X509Certificate certificate = readCertificate(certFile);

            signInternal(
                    inputPath,
                    outputPath,
                    "CERT",
                    privateKey,
                    Collections.singletonList(certificate),
                    logger
            );

            logger.write("Signing APK took " + (System.currentTimeMillis() - startMs) + " ms\n");
        } catch (Exception e) {
            LogCallback.errorCount.incrementAndGet();
            if (callback != null) {
                callback.onNewLineLogged("Failed to sign APK with testkey: " + Log.getStackTraceString(e));
            }
        }
    }

    public void signWithKeyStore(@NonNull String inputFilePath, @NonNull String outputFilePath,
                                 @NonNull String keyStorePath, @NonNull String keyStorePassword,
                                 @NonNull String keyStoreKeyAlias, @NonNull String keyPassword,
                                 @Nullable LogCallback callback) {
        LogCallback.errorCount.set(0);
        try (LogWriter logger = new LogWriter(callback)) {
            long startMs = System.currentTimeMillis();
            logger.write("Signing APK with Keystore using direct ApkSigner API...\n");

            char[] storePass = keyStorePassword.toCharArray();
            char[] keyPass = keyPassword.toCharArray();

            KeyStore keyStore = loadKeyStoreWithFallback(new File(keyStorePath), storePass);

            Key key = keyStore.getKey(keyStoreKeyAlias, keyPass);
            if (!(key instanceof PrivateKey)) {
                throw new IllegalStateException("Key for alias '" + keyStoreKeyAlias + "' is not a PrivateKey");
            }
            PrivateKey privateKey = (PrivateKey) key;

            Certificate[] certChain = keyStore.getCertificateChain(keyStoreKeyAlias);
            List<X509Certificate> certificates = new ArrayList<>();
            if (certChain != null) {
                for (Certificate cert : certChain) {
                    if (cert instanceof X509Certificate) {
                        certificates.add((X509Certificate) cert);
                    }
                }
            }
            if (certificates.isEmpty()) {
                throw new IllegalStateException("Certificate chain is empty for alias '" + keyStoreKeyAlias + "'");
            }

            signInternal(
                    inputFilePath,
                    outputFilePath,
                    keyStoreKeyAlias,
                    privateKey,
                    certificates,
                    logger
            );

            logger.write("Signing APK took " + (System.currentTimeMillis() - startMs) + " ms\n");
        } catch (Exception e) {
            LogCallback.errorCount.incrementAndGet();
            if (callback != null) {
                callback.onNewLineLogged("Failed to sign APK with Keystore: " + Log.getStackTraceString(e));
            }
        }
    }

    private void signInternal(String inputPath, String outputPath, String signerName,
                              PrivateKey privateKey, List<X509Certificate> certificates,
                              LogWriter logger) throws Exception {
        File inputFile = new File(inputPath);
        File outputFile = new File(outputPath);

        if (!inputFile.exists()) {
            throw new IllegalArgumentException("Input APK does not exist: " + inputPath);
        }
        File parentDir = outputFile.getParentFile();
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            logger.write("Warning: could not create output directory " + parentDir.getAbsolutePath() + "\n");
        }
        if (outputFile.exists() && !outputFile.delete()) {
            logger.write("Warning: could not delete existing output APK before signing\n");
        }

        KeyConfig keyConfig = new KeyConfig.Jca(privateKey);
        SignerConfig signerConfig = new SignerConfig.Builder(
                signerName, keyConfig, certificates
        ).build();

        com.android.apksig.ApkSigner signer = new com.android.apksig.ApkSigner.Builder(
                Collections.singletonList(signerConfig)
        )
                .setInputApk(inputFile)
                .setOutputApk(outputFile)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .build();

        signer.sign();
    }

    private KeyStore loadKeyStoreWithFallback(File keyStoreFile, char[] password) throws Exception {
        Exception lastError = null;

        // 1. Coba loader bawaan ZipSigner (JksKeyStore asli + BKS SpongyCastle)
        try {
            return KeyStoreFileManager.loadKeyStore(keyStoreFile.getAbsolutePath(), password);
        } catch (Exception e) {
            lastError = e;
        }

        // 2. Fallback ke KeyStore standar Android (PKCS12, BKS, default)
        String[] types = new String[]{"PKCS12", "BKS", KeyStore.getDefaultType(), "JKS"};
        for (String type : types) {
            try {
                KeyStore ks = KeyStore.getInstance(type);
                try (InputStream is = new FileInputStream(keyStoreFile)) {
                    ks.load(is, password);
                }
                return ks;
            } catch (Exception e) {
                lastError = e;
            }
        }
        throw lastError != null ? lastError : new IOException("Unable to load keystore");
    }

    private PrivateKey readPrivateKey(File keyFile) throws Exception {
        byte[] keyBytes = Files.readAllBytes(keyFile.toPath());
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }

    private X509Certificate readCertificate(File certFile) throws Exception {
        try (InputStream is = new FileInputStream(certFile)) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(is);
        }
    }

    public interface LogCallback {
        AtomicInteger errorCount = new AtomicInteger(0);

        void onNewLineLogged(String line);
    }

    private static class LogWriter extends OutputStream {

        private final LogCallback mCallback;
        private final StringBuilder mCache = new StringBuilder();

        private LogWriter(LogCallback callback) {
            mCallback = callback;
        }

        @Override
        public void write(int b) {
            if (isLoggingDisabled()) return;

            char c = (char) b;
            mCache.append(c);
            if (c == '\n') {
                mCallback.onNewLineLogged(mCache.toString());
                mCache.setLength(0);
            }
        }

        private void write(String s) {
            if (isLoggingDisabled() || s == null) return;

            byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
            for (byte b : bytes) {
                write(b);
            }
        }

        @Override
        public void flush() {
            if (!isLoggingDisabled() && mCache.length() > 0) {
                mCallback.onNewLineLogged(mCache.toString());
                mCache.setLength(0);
            }
        }

        @Override
        public void close() {
            flush();
        }

        private boolean isLoggingDisabled() {
            return mCallback == null;
        }
    }
}
