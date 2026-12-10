import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** Run with: java tools/oneios-approval/ApprovalTool.java generate|sign ... */
class ApprovalTool {
    private static final String VERSION = "oneios-approval-v1";
    private static final String ACCESS_VERSION = "oneios-access-v1";

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("generate")) {
            Path secret = Path.of(args[1]);
            if (Files.exists(secret)) throw new IllegalArgumentException("Approval key already exists");
            KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            Files.createDirectories(secret.getParent());
            Files.write(secret, pair.getPrivate().getEncoded());
            System.out.println("Public key: " + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
            System.out.println("Private key saved to " + secret.toAbsolutePath());
            return;
        }
        if (args.length == 4 && args[0].equals("sign")) {
            String code = args[2].toLowerCase();
            if (!code.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Expected a 64-character request code");
            PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(Path.of(args[1]))));
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(key);
            signer.update((VERSION + "\n" + code + "\n").getBytes(StandardCharsets.US_ASCII));
            String token = VERSION + "\n" + code + "\n" + Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign()) + "\n";
            Path output = Path.of(args[3]);
            if (Files.exists(output)) throw new IllegalArgumentException("Output already exists");
            Files.writeString(output, token, StandardCharsets.US_ASCII);
            System.out.println("Approval file saved to " + output.toAbsolutePath());
            return;
        }
        if (args.length == 3 && args[0].equals("access")) {
            PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(Path.of(args[1]))));
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(key);
            signer.update((ACCESS_VERSION + "\n").getBytes(StandardCharsets.US_ASCII));
            String token = ACCESS_VERSION + "\n" + Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign()) + "\n";
            Path output = Path.of(args[2]);
            if (Files.exists(output)) throw new IllegalArgumentException("Output already exists");
            Files.writeString(output, token, StandardCharsets.US_ASCII);
            System.out.println("Reusable access file saved to " + output.toAbsolutePath());
            return;
        }
        throw new IllegalArgumentException("Usage: generate <private-key-file> | sign <private-key-file> <request-code> <output-file> | access <private-key-file> <output-file>");
    }
}
