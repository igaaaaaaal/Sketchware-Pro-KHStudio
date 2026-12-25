package pro.sketchware.utility.apk;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.File;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Formatter;

public class ApkUtils {

    private static String apkPath;
    private static Context appContext;

    public static void setApkPath(String path) {
        apkPath = path;
    }

    public static void setContext(Context context) {
        appContext = context != null ? context.getApplicationContext() : null;
    }

    public static String getSHA1() {
        return getSignature("SHA-1");
    }

    public static String getSHA256() {
        return getSignature("SHA-256");
    }

    @SuppressWarnings("deprecation")
    public static String getSignature(String algorithm) {
        if (apkPath == null || apkPath.isEmpty()) {
            return "APK path belum diset.";
        }
        File apkFile = new File(apkPath);
        if (!apkFile.exists() || apkFile.length() == 0) {
            return "File APK tidak ditemukan: " + apkPath;
        }
        if (appContext == null) {
            return "Context belum diset.";
        }

        try {
            PackageManager pm = appContext.getPackageManager();
            Signature[] signatures = null;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo info = pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES);
                if (info != null && info.signingInfo != null) {
                    signatures = info.signingInfo.hasMultipleSigners()
                            ? info.signingInfo.getApkContentsSigners()
                            : info.signingInfo.getSigningCertificateHistory();
                }
            }

            // Fallback ke GET_SIGNATURES (penting untuk APK yang hanya ditandatangani v1 / JAR)
            if (signatures == null || signatures.length == 0) {
                PackageInfo legacyInfo = pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES);
                if (legacyInfo != null) {
                    signatures = legacyInfo.signatures;
                }
            }

            if (signatures == null || signatures.length == 0) {
                return null;
            }
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            digest.update(signatures[0].toByteArray());
            return byteArrayToHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String byteArrayToHex(byte[] hashBytes) {
        try (Formatter formatter = new Formatter()) {
            for (byte b : hashBytes) {
                formatter.format("%02X:", b);
            }
            String result = formatter.toString();
            return result.substring(0, result.length() - 1);
        }
    }
}
