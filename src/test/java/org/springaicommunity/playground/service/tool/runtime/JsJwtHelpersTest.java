/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springaicommunity.playground.service.tool.runtime;

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.sec.ECPrivateKey;
import org.bouncycastle.asn1.sec.SECObjectIdentifiers;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPrivateKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsJwtHelpersTest {

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final String HS_SECRET = "0123456789abcdef0123456789abcdef";
    private static final String CLAIMS = "{\"sub\":\"1234567890\",\"name\":\"John Doe\",\"admin\":true,\"iat\":1516239022}";

    private static KeyPair rsaKeys;
    private static KeyPair otherRsaKeys;
    private static KeyPair ecKeys;

    private JsHelperTestContext js;

    @BeforeAll
    static void generateKeys() throws GeneralSecurityException {
        KeyPairGenerator rsaGenerator = KeyPairGenerator.getInstance("RSA");
        rsaGenerator.initialize(2048);
        rsaKeys = rsaGenerator.generateKeyPair();
        otherRsaKeys = rsaGenerator.generateKeyPair();
        KeyPairGenerator ecGenerator = KeyPairGenerator.getInstance("EC");
        ecGenerator.initialize(new ECGenParameterSpec("secp256r1"));
        ecKeys = ecGenerator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        js = new JsHelperTestContext();
    }

    @AfterEach
    void tearDown() {
        js.close();
    }

    @Test
    void verifiesIndependentlySignedRs256WithPemJwkAndJwks() throws GeneralSecurityException {
        String token = rs256Token(rsaKeys, "{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"k2\"}", CLAIMS);
        js.bind("token", token);
        js.bind("pem", pem("PUBLIC KEY", rsaKeys.getPublic().getEncoded()));
        js.bind("jwk", rsaJwk((RSAPublicKey) rsaKeys.getPublic(), null));
        js.bind("jwks", "{\"keys\":[" + rsaJwk((RSAPublicKey) otherRsaKeys.getPublic(), "k1") + ","
                + rsaJwk((RSAPublicKey) rsaKeys.getPublic(), "k2") + "]}");

        Map<?, ?> viaPem = (Map<?, ?>) js.eval("safety.jwt.verify(token, pem)");
        assertThat(viaPem.get("valid")).isEqualTo(true);
        assertThat(viaPem.get("algorithm")).isEqualTo("RS256");
        assertThat(((Map<?, ?>) viaPem.get("payload")).get("name")).isEqualTo("John Doe");
        assertThat(js.eval("safety.jwt.verify(token, jwk).valid")).isEqualTo(true);
        Map<?, ?> viaJwks = (Map<?, ?>) js.eval("safety.jwt.verify(token, jwks)");
        assertThat(viaJwks.get("valid")).isEqualTo(true);
        assertThat(viaJwks.get("keyId")).isEqualTo("k2");
    }

    @Test
    void rejectsTamperedTokenAndWrongKey() throws GeneralSecurityException {
        String token = rs256Token(rsaKeys, "{\"alg\":\"RS256\"}", CLAIMS);
        String[] parts = token.split("\\.");
        js.bind("tampered", parts[0] + "." + URL_ENCODER.encodeToString("{\"sub\":\"evil\"}".getBytes(StandardCharsets.UTF_8))
                + "." + parts[2]);
        js.bind("token", token);
        js.bind("pem", pem("PUBLIC KEY", rsaKeys.getPublic().getEncoded()));
        js.bind("otherPem", pem("PUBLIC KEY", otherRsaKeys.getPublic().getEncoded()));
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.jwt.verify(tampered, pem)");
        assertThat(result.get("valid")).isEqualTo(false);
        assertThat(result.get("reasons")).isEqualTo(List.of("bad signature"));
        assertThat(js.eval("safety.jwt.verify(token, otherPem).valid")).isEqualTo(false);
    }

    @Test
    void refusesAlgorithmConfusionAndUnsignedTokens() throws GeneralSecurityException {
        String publicPem = pem("PUBLIC KEY", rsaKeys.getPublic().getEncoded());
        String header = URL_ENCODER.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8));
        String payload = URL_ENCODER.encodeToString(CLAIMS.getBytes(StandardCharsets.UTF_8));
        String forged = header + "." + payload + "." + URL_ENCODER.encodeToString(
                hmac("HmacSHA256", publicPem, header + "." + payload));
        js.bind("forged", forged);
        js.bind("pem", publicPem);
        assertThat(js.error("safety.jwt.verify(forged, pem)")).contains("no key matches alg HS256");
        assertThat(js.error("safety.jwt.verify('eyJhbGciOiJub25lIn0.eyJzdWIiOiJ4In0.', 'secret')"))
                .contains("safety.jwt.verify");
        assertThat(js.error("safety.jwt.verify('abc', 'secret')")).contains("token is not a compact JWS");
    }

    @Test
    void verifiesRfc8037Ed25519Example() {
        js.bind("jwk", "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"x\":\"11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo\"}");
        Map<?, ?> result = (Map<?, ?>) js.eval("safety.jwt.verify('eyJhbGciOiJFZERTQSJ9.RXhhbXBsZSBvZiBFZDI1NTE5IHNpZ25pbmc"
                + ".hgyY0il_MGCjP0JzlnLWG1PPOt7-09PGcvMg3AIbQR6dWbhijcNR4ki4iylGjg5BhVsPt9g7sVvpAr_MuM0KAg', jwk)");
        assertThat(result.get("valid")).isEqualTo(true);
        assertThat(result.get("payload")).isEqualTo("Example of Ed25519 signing");
    }

    @Test
    void signsEd25519DeterministicallyAndVerifiesRoundTrip() {
        js.bind("jwk", "{\"kty\":\"OKP\",\"crv\":\"Ed25519\",\"d\":\"nWGxne_9WmC6hEr0kuwsxERJxWl7MmkZcDusAxyuf2A\","
                + "\"x\":\"11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo\"}");
        Object first = js.eval("safety.jwt.sign({ claims: { sub: 'a' } }, jwk, 'EdDSA').token");
        Object second = js.eval("safety.jwt.sign({ claims: { sub: 'a' } }, jwk, 'EdDSA').token");
        assertThat(first).isEqualTo(second);
        js.bind("token", first);
        assertThat(js.eval("safety.jwt.verify(token, jwk).valid")).isEqualTo(true);
    }

    @Test
    void signsHs256ThatMatchesAnIndependentHmac() throws GeneralSecurityException {
        js.bind("secret", HS_SECRET);
        Map<?, ?> signed = (Map<?, ?>) js.eval("safety.jwt.sign({ header: { kid: 'h1' }, claims: { sub: 'x', iat: 1 } },"
                + " secret, 'HS256')");
        String token = (String) signed.get("token");
        String[] parts = token.split("\\.");
        assertThat(parts[2]).isEqualTo(URL_ENCODER.encodeToString(hmac("HmacSHA256", HS_SECRET, parts[0] + "." + parts[1])));
        assertThat(((Map<?, ?>) signed.get("header")).get("kid")).isEqualTo("h1");
        assertThat(((Map<?, ?>) signed.get("header")).get("alg")).isEqualTo("HS256");
        js.bind("token", token);
        assertThat(js.eval("safety.jwt.verify(token, secret).valid")).isEqualTo(true);
    }

    @Test
    void rejectsShortHmacSecrets() {
        assertThat(js.error("safety.jwt.sign({ claims: { sub: 'x' } }, 'short', 'HS256')")).contains("256 bits");
        assertThat(js.error("safety.jwt.verify('eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6"
                + "IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c',"
                + " 'your-256-bit-secret')")).contains("256 bits");
    }

    @Test
    void signsEs256AndRs512WithPkcs8PemThatJdkVerifies() throws GeneralSecurityException {
        js.bind("ecPem", pem("PRIVATE KEY", ecKeys.getPrivate().getEncoded()));
        js.bind("rsaPem", pem("PRIVATE KEY", rsaKeys.getPrivate().getEncoded()));
        String es256 = (String) js.eval("safety.jwt.sign({ claims: { sub: 'ec' } }, ecPem, 'ES256').token");
        String rs512 = (String) js.eval("safety.jwt.sign({ claims: { sub: 'rsa' } }, rsaPem, 'RS512').token");
        assertThat(jdkVerifies("SHA256withECDSAinP1363Format", ecKeys, es256)).isTrue();
        assertThat(jdkVerifies("SHA512withRSA", rsaKeys, rs512)).isTrue();
        js.bind("ecPublic", pem("PUBLIC KEY", ecKeys.getPublic().getEncoded()));
        js.bind("es256", es256);
        assertThat(js.eval("safety.jwt.verify(es256, ecPublic).valid")).isEqualTo(true);
    }

    @Test
    void signRefusesPublicKeysAndMismatchedAlgorithms() {
        js.bind("publicPem", pem("PUBLIC KEY", rsaKeys.getPublic().getEncoded()));
        js.bind("ecPem", pem("PRIVATE KEY", ecKeys.getPrivate().getEncoded()));
        assertThat(js.error("safety.jwt.sign({ claims: {} }, publicPem, 'RS256')"))
                .contains("no private or secret key usable with RS256");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, ecPem, 'ES384')"))
                .contains("no private or secret key usable with ES384");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, 'x', 'PS256')")).contains("algorithm must be one of");
        assertThat(js.error("safety.jwt.sign({}, 'x', 'HS256')")).contains("input.claims must be an object");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, 'plain', 'RS256')"))
                .contains("RS256 needs a JWK, JWKS or PEM key");
    }

    @Test
    void verifyChecksExpiryAndNotBeforeAgainstNow() {
        js.bind("secret", HS_SECRET);
        js.bind("token", js.eval("safety.jwt.sign({ claims: { sub: 'x', nbf: 100, exp: 200 } }, secret, 'HS256').token"));
        assertThat(js.eval("safety.jwt.verify(token, secret, { now: 150 }).valid")).isEqualTo(true);
        assertThat(js.eval("safety.jwt.verify(token, secret, { now: 200 }).reasons")).isEqualTo(List.of("token expired"));
        assertThat(js.eval("safety.jwt.verify(token, secret, { now: 50 }).reasons"))
                .isEqualTo(List.of("token not yet valid"));
    }

    @Test
    void signsAndVerifiesEveryHmacRsaAndEcdsaStrength() throws GeneralSecurityException {
        js.bind("secret", HS_SECRET.repeat(2));
        js.bind("rsaPem", pem("PRIVATE KEY", rsaKeys.getPrivate().getEncoded()));
        js.bind("rsaPublic", pem("PUBLIC KEY", rsaKeys.getPublic().getEncoded()));
        for (String algorithm : List.of("HS384", "HS512")) {
            assertThat(js.eval("safety.jwt.verify(safety.jwt.sign({ claims: { sub: 'x' } }, secret, '" + algorithm
                    + "').token, secret)")).extracting("valid", "algorithm").containsExactly(true, algorithm);
        }
        assertThat(js.eval("safety.jwt.verify(safety.jwt.sign({ claims: { sub: 'x' } }, rsaPem, 'RS384').token,"
                + " rsaPublic)")).extracting("valid", "algorithm").containsExactly(true, "RS384");
        for (Map.Entry<String, String> curve : Map.of("ES384", "secp384r1", "ES512", "secp521r1").entrySet()) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec(curve.getValue()));
            KeyPair keys = generator.generateKeyPair();
            js.bind("curvePem", pem("PRIVATE KEY", keys.getPrivate().getEncoded()));
            js.bind("curvePublic", pem("PUBLIC KEY", keys.getPublic().getEncoded()));
            assertThat(js.eval("safety.jwt.verify(safety.jwt.sign({ claims: { sub: 'x' } }, curvePem, '"
                    + curve.getKey() + "').token, curvePublic)")).extracting("valid", "algorithm")
                    .containsExactly(true, curve.getKey());
            assertThat(js.eval("safety.jwt.verify(safety.jwt.sign({ claims: { sub: 'x' } }, curvePem, '"
                    + curve.getKey() + "').token, curvePem).valid")).isEqualTo(true);
        }
    }

    @Test
    void readsTraditionalRsaAndEcPemKeys() throws GeneralSecurityException, IOException {
        byte[] traditionalRsa = PrivateKeyInfo.getInstance(rsaKeys.getPrivate().getEncoded()).parsePrivateKey()
                .toASN1Primitive().getEncoded();
        BigInteger ecSecret = KeyFactory.getInstance("EC").getKeySpec(ecKeys.getPrivate(), ECPrivateKeySpec.class)
                .getS();
        byte[] traditionalEc = new ECPrivateKey(256, ecSecret, SECObjectIdentifiers.secp256r1).getEncoded();
        js.bind("rsaPem", pem("RSA PRIVATE KEY", traditionalRsa));
        js.bind("ecPem", pem("EC PRIVATE KEY", traditionalEc));
        String rs256 = (String) js.eval("safety.jwt.sign({ claims: { sub: 'rsa' } }, rsaPem, 'RS256').token");
        String es256 = (String) js.eval("safety.jwt.sign({ claims: { sub: 'ec' } }, ecPem, 'ES256').token");
        assertThat(jdkVerifies("SHA256withRSA", rsaKeys, rs256)).isTrue();
        assertThat(jdkVerifies("SHA256withECDSAinP1363Format", ecKeys, es256)).isTrue();
    }

    @Test
    void readsEd25519PemKeysAndX509Certificates() throws GeneralSecurityException, IOException,
            OperatorCreationException {
        KeyPair edKeys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        js.bind("edPem", pem("PRIVATE KEY", edKeys.getPrivate().getEncoded()));
        js.bind("edPublic", pem("PUBLIC KEY", edKeys.getPublic().getEncoded()));
        String edToken = (String) js.eval("safety.jwt.sign({ claims: { sub: 'ed' } }, edPem, 'EdDSA').token");
        assertThat(jdkVerifies("Ed25519", edKeys, edToken)).isTrue();
        js.bind("edToken", edToken);
        assertThat(js.eval("safety.jwt.verify(edToken, edPublic).valid")).isEqualTo(true);

        X500Name subject = new X500Name("CN=jwt-test");
        X509CertificateHolder certificate = new X509v3CertificateBuilder(subject, BigInteger.ONE, new Date(0),
                new Date(4_102_444_800_000L), subject,
                SubjectPublicKeyInfo.getInstance(rsaKeys.getPublic().getEncoded()))
                .build(new JcaContentSignerBuilder("SHA256withRSA").build(rsaKeys.getPrivate()));
        js.bind("certificate", pem("CERTIFICATE", certificate.getEncoded()));
        js.bind("token", rs256Token(rsaKeys, "{\"alg\":\"RS256\"}", CLAIMS));
        assertThat(js.eval("safety.jwt.verify(token, certificate).valid")).isEqualTo(true);
        assertThat(js.error("safety.jwt.sign({ claims: {} }, certificate, 'RS256')"))
                .contains("no private or secret key usable with RS256");
    }

    @Test
    void rejectsEncryptedAndUnreadablePemKeys() {
        js.bind("encrypted", "-----BEGIN RSA PRIVATE KEY-----\nProc-Type: 4,ENCRYPTED\n"
                + "DEK-Info: AES-128-CBC,0123456789ABCDEF0123456789ABCDEF\n\n"
                + Base64.getEncoder().encodeToString(new byte[48]) + "\n-----END RSA PRIVATE KEY-----\n");
        js.bind("garbled", pem("PUBLIC KEY", new byte[] {1, 2, 3, 4}));
        js.bind("unfinished", "-----BEGIN PUBLIC KEY-----");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, encrypted, 'RS256')"))
                .contains("encrypted PEM keys are not supported");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, garbled, 'RS256')"))
                .contains("PEM key could not be read");
        assertThat(js.error("safety.jwt.sign({ claims: {} }, unfinished, 'RS256')")).contains("safety.jwt.sign: PEM");
    }

    @Test
    void verifyPicksKeysByKeyIdAlgorithmAndUse() throws GeneralSecurityException {
        RSAPublicKey publicKey = (RSAPublicKey) rsaKeys.getPublic();
        js.bind("token", rs256Token(rsaKeys, "{\"alg\":\"RS256\",\"kid\":\"k9\"}", CLAIMS));
        js.bind("unnamed", "{\"keys\":[" + rsaJwk((RSAPublicKey) otherRsaKeys.getPublic(), "k1") + ","
                + rsaJwk(publicKey, null) + "]}");
        js.bind("otherIdOnly", "{\"keys\":[" + rsaJwk(publicKey, "k1") + "]}");
        js.bind("otherAlgorithm", rsaJwk(publicKey, "k9").replace("{", "{\"alg\":\"RS512\","));
        js.bind("encryptionOnly", rsaJwk(publicKey, "k9").replace("{", "{\"use\":\"enc\","));
        js.bind("wrongKey", rsaJwk((RSAPublicKey) otherRsaKeys.getPublic(), "k9"));
        Map<?, ?> viaUnnamed = (Map<?, ?>) js.eval("safety.jwt.verify(token, unnamed)");
        assertThat(viaUnnamed.get("valid")).isEqualTo(true);
        assertThat(viaUnnamed.get("keyId")).isNull();
        assertThat(js.error("safety.jwt.verify(token, otherIdOnly)")).contains("no key matches alg RS256 and kid k9");
        assertThat(js.error("safety.jwt.verify(token, otherAlgorithm)")).contains("no key matches alg RS256");
        assertThat(js.error("safety.jwt.verify(token, encryptionOnly)")).contains("no key matches alg RS256");
        Map<?, ?> viaWrongKey = (Map<?, ?>) js.eval("safety.jwt.verify(token, wrongKey)");
        assertThat(viaWrongKey.get("valid")).isEqualTo(false);
        assertThat(viaWrongKey.get("signatureValid")).isEqualTo(false);
        assertThat(viaWrongKey.get("reasons")).isEqualTo(List.of("bad signature"));
    }

    @Test
    void rejectsMalformedTokensKeysAndOptions() {
        js.bind("secret", HS_SECRET);
        js.bind("token", js.eval("safety.jwt.sign({ claims: { sub: 'x' } }, secret).token"));
        js.bind("twoSecrets", "{\"keys\":[{\"kty\":\"oct\",\"k\":\"" + URL_ENCODER.encodeToString(
                HS_SECRET.getBytes(StandardCharsets.UTF_8)) + "\"},{\"kty\":\"oct\",\"k\":\""
                + URL_ENCODER.encodeToString(HS_SECRET.toUpperCase().getBytes(StandardCharsets.UTF_8)) + "\"}]}");
        js.bind("unsigned", URL_ENCODER.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + URL_ENCODER.encodeToString(CLAIMS.getBytes(StandardCharsets.UTF_8)) + ".");
        js.bind("pss", URL_ENCODER.encodeToString("{\"alg\":\"PS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + URL_ENCODER.encodeToString(CLAIMS.getBytes(StandardCharsets.UTF_8)) + ".c2lnbmF0dXJl");
        assertThat(js.error("safety.jwt.verify(token, secret, { now: 'soon' })"))
                .contains("options.now must be epoch seconds");
        assertThat(js.error("safety.jwt.verify('not-a-token', secret)")).contains("token is not a compact JWS");
        assertThat(js.error("safety.jwt.verify(unsigned, secret)")).contains("token is not a compact JWS");
        assertThat(js.error("safety.jwt.verify(pss, secret)")).contains("algorithm must be one of").contains("PS256");
        assertThat(js.error("safety.jwt.verify(token, '   ')")).contains("key is required");
        assertThat(js.error("safety.jwt.verify(token)")).contains("key is required");
        assertThat(js.error("safety.jwt.verify(token, '{\"kty\":\"RSA\"}')"))
                .contains("key is not a valid JWK or JWKS");
        assertThat(js.error("safety.jwt.verify('a'.repeat(" + (JsJwtHelpers.MAX_TOKEN_CHARS + 1) + "), secret)"))
                .contains("safety.jwt.verify: token");
        assertThat(js.error("safety.jwt.sign({ claims: { sub: 'x' } }, twoSecrets, 'HS256')"))
                .contains("key set holds several usable keys; pass a single JWK");
        assertThat(js.error("safety.jwt.sign({ header: 'kid', claims: { sub: 'x' } }, secret)"))
                .contains("input.header must be an object");
        assertThat(js.error("safety.jwt.sign({ claims: 'sub' }, secret)")).contains("input.claims must be an object");
        assertThat(js.error("safety.jwt.sign({ claims: { exp: 'tomorrow' } }, secret)"))
                .contains("header or claims could not be used");
        assertThat(js.eval("safety.jwt.sign({ claims: { sub: 'x' } }, secret).algorithm")).isEqualTo("HS256");
    }

    private static String rs256Token(KeyPair keys, String header, String claims) throws GeneralSecurityException {
        String signingInput = URL_ENCODER.encodeToString(header.getBytes(StandardCharsets.UTF_8)) + "."
                + URL_ENCODER.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.getPrivate());
        signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return signingInput + "." + URL_ENCODER.encodeToString(signature.sign());
    }

    private static boolean jdkVerifies(String algorithm, KeyPair keys, String token) throws GeneralSecurityException {
        String[] parts = token.split("\\.");
        Signature signature = Signature.getInstance(algorithm);
        signature.initVerify(keys.getPublic());
        signature.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        return signature.verify(Base64.getUrlDecoder().decode(parts[2]));
    }

    private static byte[] hmac(String algorithm, String secret, String data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(algorithm);
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm));
        return mac.doFinal(data.getBytes(StandardCharsets.US_ASCII));
    }

    private static String rsaJwk(RSAPublicKey key, String keyId) {
        return "{\"kty\":\"RSA\"" + (keyId == null ? "" : ",\"kid\":\"" + keyId + "\"")
                + ",\"n\":\"" + URL_ENCODER.encodeToString(unsigned(key.getModulus())) + "\""
                + ",\"e\":\"" + URL_ENCODER.encodeToString(unsigned(key.getPublicExponent())) + "\"}";
    }

    private static byte[] unsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        return bytes[0] == 0 ? Arrays.copyOfRange(bytes, 1, bytes.length) : bytes;
    }

    private static String pem(String type, byte[] encodedKey) {
        return "-----BEGIN " + type + "-----\n" + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(encodedKey) + "\n-----END " + type + "-----\n";
    }
}
