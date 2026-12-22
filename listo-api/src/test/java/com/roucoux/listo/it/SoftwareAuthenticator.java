package com.roucoux.listo.it;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;
import java.util.Base64;

final class SoftwareAuthenticator {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom random = new SecureRandom();
    private final byte[] credentialId = new byte[32];
    private KeyPair keys;
    private String userHandle;
    private int counter;

    SoftwareAuthenticator() {
        random.nextBytes(credentialId);
    }

    String credentialId() {
        return ENCODER.encodeToString(credentialId);
    }

    String register(String creationOptions) throws GeneralSecurityException {
        String challenge = JsonPath.read(creationOptions, "$.challenge");
        String rpId = JsonPath.read(creationOptions, "$.rp.id");
        userHandle = JsonPath.read(creationOptions, "$.user.id");
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        keys = generator.generateKeyPair();

        ByteArrayOutputStream authData = header(rpId, 0x45);
        authData.writeBytes(new byte[16]);
        authData.write(0);
        authData.write(credentialId.length);
        authData.writeBytes(credentialId);
        authData.writeBytes(coseKey((ECPublicKey) keys.getPublic()));

        ByteArrayOutputStream attestation = new ByteArrayOutputStream();
        attestation.write(0xA3);
        text(attestation, "fmt");
        text(attestation, "none");
        text(attestation, "attStmt");
        attestation.write(0xA0);
        text(attestation, "authData");
        attestation.write(0x58);
        attestation.write(authData.size());
        attestation.writeBytes(authData.toByteArray());

        return """
                {"publicKey":{"label":"iPhone de Alex","credential":{"id":"%1$s","rawId":"%1$s","type":"public-key",\
                "authenticatorAttachment":"platform","clientExtensionResults":{},\
                "response":{"attestationObject":"%2$s","clientDataJSON":"%3$s","transports":["internal"]}}}}""".formatted(
                        credentialId(),
                        ENCODER.encodeToString(attestation.toByteArray()),
                        ENCODER.encodeToString(clientData("webauthn.create", challenge)));
    }

    String sign(String requestOptions) throws GeneralSecurityException {
        String challenge = JsonPath.read(requestOptions, "$.challenge");
        String rpId = JsonPath.read(requestOptions, "$.rpId");
        byte[] authData = header(rpId, 0x05).toByteArray();
        byte[] client = clientData("webauthn.get", challenge);
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(keys.getPrivate());
        signature.update(authData);
        signature.update(sha256(client));
        return """
                {"id":"%1$s","rawId":"%1$s","type":"public-key","authenticatorAttachment":"platform",\
                "clientExtensionResults":{},"response":{"authenticatorData":"%2$s","clientDataJSON":"%3$s",\
                "signature":"%4$s","userHandle":"%5$s"}}""".formatted(
                        credentialId(),
                        ENCODER.encodeToString(authData),
                        ENCODER.encodeToString(client),
                        ENCODER.encodeToString(signature.sign()),
                        userHandle);
    }

    private ByteArrayOutputStream header(String rpId, int flags) throws GeneralSecurityException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(sha256(rpId.getBytes(StandardCharsets.UTF_8)));
        out.write(flags);
        out.writeBytes(ByteBuffer.allocate(4).putInt(++counter).array());
        return out;
    }

    private static byte[] clientData(String type, String challenge) {
        return """
                {"type":"%s","challenge":"%s","origin":"http://localhost:4200","crossOrigin":false}""".formatted(type, challenge).getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] coseKey(ECPublicKey key) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {(byte) 0xA5, 0x01, 0x02, 0x03, 0x26, 0x20, 0x01, 0x21, 0x58, 0x20});
        out.writeBytes(coordinate(key.getW().getAffineX()));
        out.writeBytes(new byte[] {0x22, 0x58, 0x20});
        out.writeBytes(coordinate(key.getW().getAffineY()));
        return out.toByteArray();
    }

    private static byte[] coordinate(BigInteger value) {
        byte[] bytes = value.toByteArray();
        byte[] fixed = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, fixed, 32 - length, length);
        return Arrays.copyOf(fixed, 32);
    }

    private static byte[] sha256(byte[] value) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(value);
    }

    private static void text(ByteArrayOutputStream out, String value) {
        out.write(0x60 + value.length());
        out.writeBytes(value.getBytes(StandardCharsets.UTF_8));
    }
}
