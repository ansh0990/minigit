import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class HashUtil {

    public static String sha1Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hashBytes = digest.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-1 algorithm not available", e);
        }
    }

    public static String sha1Hex(String data) {
        return sha1Hex(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public static String shorten(String fullHash) {
        return fullHash.length() > 10 ? fullHash.substring(0, 10) : fullHash;
    }
}