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

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.KeyLengthException;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jca.JCAContext;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.OctetKeyPair;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jose.util.JSONObjectUtils;
import com.nimbusds.jwt.JWTClaimsSet;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.edec.EdECObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.asn1.x9.ECNamedCurveTable;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class JsJwtHelpers {

    static final int MAX_TOKEN_CHARS = 100_000;
    static final int MAX_KEY_CHARS = 100_000;

    static final Set<JWSAlgorithm> SUPPORTED_ALGORITHMS = Set.of(
            JWSAlgorithm.HS256, JWSAlgorithm.HS384, JWSAlgorithm.HS512,
            JWSAlgorithm.RS256, JWSAlgorithm.RS384, JWSAlgorithm.RS512,
            JWSAlgorithm.ES256, JWSAlgorithm.ES384, JWSAlgorithm.ES512,
            JWSAlgorithm.EdDSA);

    private static final String SIGN = "safety.jwt.sign";
    private static final String VERIFY = "safety.jwt.verify";
    private static final String PEM_MARKER = "-----BEGIN";
    private static final JcaPEMKeyConverter PEM_CONVERTER = new JcaPEMKeyConverter();

    private JsJwtHelpers() {}

    static ProxyObject proxy() {
        Map<String, Object> jwt = new LinkedHashMap<>();
        jwt.put("sign", (ProxyExecutable) JsJwtHelpers::sign);
        jwt.put("verify", (ProxyExecutable) JsJwtHelpers::verify);
        return ProxyObject.fromMap(jwt);
    }

    static Object sign(Value[] args) {
        Value input = HostHelperSupport.requireArgument(args, 0, SIGN, "input");
        if (!input.hasMembers() || !input.hasMember("claims") || !input.getMember("claims").hasMembers()) {
            throw HostHelperSupport.invalid(SIGN, "missing-claims", "input.claims must be an object");
        }
        String keyText = HostHelperSupport.requireString(args, 1, SIGN, "key", MAX_KEY_CHARS);
        JWSAlgorithm algorithm = algorithm(HostHelperSupport.present(args, 2)
                ? HostHelperSupport.asText(args[2]) : "HS256", SIGN);
        JWK key = signingKey(keyText, algorithm);
        Map<String, Object> headerJson = new LinkedHashMap<>();
        headerJson.put("typ", "JWT");
        if (key.getKeyID() != null) headerJson.put("kid", key.getKeyID());
        Value headerValue = input.hasMember("header") ? input.getMember("header") : null;
        if (headerValue != null && !headerValue.isNull()) {
            headerJson.putAll(objectMap(headerValue, "input.header"));
        }
        headerJson.put("alg", algorithm.getName());
        try {
            JWSHeader header = JWSHeader.parse(headerJson);
            JWTClaimsSet claims = JWTClaimsSet.parse(objectMap(input.getMember("claims"), "input.claims"));
            JWSObject signedObject = new JWSObject(header, new Payload(claims.toJSONObject()));
            signedObject.sign(signer(key));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("token", signedObject.serialize());
            result.put("algorithm", algorithm.getName());
            result.put("header", signedObject.getHeader().toJSONObject());
            result.put("claims", claims.toJSONObject());
            return HostHelperSupport.toGuest(result);
        } catch (ParseException e) {
            throw HostHelperSupport.invalid(SIGN, "invalid-input",
                    "header or claims could not be used: " + e.getMessage());
        } catch (JOSEException | IllegalArgumentException e) {
            throw HostHelperSupport.invalid(SIGN, "sign-failed", "token could not be signed: " + e.getMessage());
        }
    }

    static Object verify(Value[] args) {
        String token = HostHelperSupport.requireString(args, 0, VERIFY, "token", MAX_TOKEN_CHARS).trim();
        String keyText = HostHelperSupport.requireString(args, 1, VERIFY, "key", MAX_KEY_CHARS);
        Value options = HostHelperSupport.options(args, 2);
        JWSObject signedObject;
        try {
            signedObject = JWSObject.parse(token);
        } catch (ParseException e) {
            throw HostHelperSupport.invalid(VERIFY, "invalid-token", "token is not a compact JWS: " + e.getMessage());
        }
        JWSAlgorithm algorithm = algorithm(signedObject.getHeader().getAlgorithm().getName(), VERIFY);
        List<JWK> candidates = verificationKeys(parseKeys(keyText, algorithm, VERIFY), algorithm,
                signedObject.getHeader().getKeyID());
        String verifiedKeyId = null;
        boolean signatureValid = false;
        for (JWK candidate : candidates) {
            if (verifies(signedObject, candidate)) {
                signatureValid = true;
                verifiedKeyId = candidate.getKeyID();
                break;
            }
        }
        return HostHelperSupport.toGuest(verification(signedObject, algorithm, signatureValid, verifiedKeyId, options));
    }

    private static Map<String, Object> verification(JWSObject signedObject, JWSAlgorithm algorithm,
                                                    boolean signatureValid, String keyId, Value options) {
        Map<String, Object> claims = signedObject.getPayload().toJSONObject();
        long now = optionNow(options);
        List<String> reasons = new ArrayList<>();
        if (!signatureValid) reasons.add("bad signature");
        if (claims != null && claims.get("exp") instanceof Number exp && now >= exp.longValue()) {
            reasons.add("token expired");
        }
        if (claims != null && claims.get("nbf") instanceof Number notBefore && now < notBefore.longValue()) {
            reasons.add("token not yet valid");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", reasons.isEmpty());
        result.put("signatureValid", signatureValid);
        result.put("algorithm", algorithm.getName());
        result.put("keyId", keyId);
        result.put("header", signedObject.getHeader().toJSONObject());
        result.put("payload", claims != null ? claims : signedObject.getPayload().toString());
        result.put("reasons", reasons);
        return result;
    }

    private static long optionNow(Value options) {
        Value now = HostHelperSupport.option(options, "now");
        if (now == null) return Instant.now().getEpochSecond();
        if (!now.isNumber()) {
            throw HostHelperSupport.invalid(VERIFY, "invalid-now", "options.now must be epoch seconds");
        }
        return (long) now.asDouble();
    }

    private static boolean verifies(JWSObject signedObject, JWK key) {
        try {
            return signedObject.verify(verifier(key));
        } catch (KeyLengthException e) {
            throw HostHelperSupport.invalid(VERIFY, "weak-key", "key is too short: " + e.getMessage());
        } catch (JOSEException | IllegalStateException | IllegalArgumentException e) {
            return false;
        }
    }

    private static JWSAlgorithm algorithm(String name, String helper) {
        JWSAlgorithm algorithm = JWSAlgorithm.parse(name);
        if (!SUPPORTED_ALGORITHMS.contains(algorithm)) {
            throw HostHelperSupport.invalid(helper, "unsupported-algorithm",
                    "algorithm must be one of HS256, HS384, HS512, RS256, RS384, RS512, ES256, ES384, ES512, EdDSA;"
                            + " got " + name);
        }
        return algorithm;
    }

    private static JWK signingKey(String keyText, JWSAlgorithm algorithm) {
        List<JWK> keys = parseKeys(keyText, algorithm, SIGN).stream()
                .filter(key -> matchesAlgorithm(key, algorithm))
                .filter(key -> key.getKeyUse() == null || KeyUse.SIGNATURE.equals(key.getKeyUse()))
                .filter(JsJwtHelpers::canSign)
                .toList();
        if (keys.size() != 1) {
            throw HostHelperSupport.invalid(SIGN, keys.isEmpty() ? "no-matching-key" : "ambiguous-key",
                    keys.isEmpty() ? "key holds no private or secret key usable with " + algorithm.getName()
                            : "key set holds several usable keys; pass a single JWK");
        }
        return keys.get(0);
    }

    private static boolean canSign(JWK key) {
        return key instanceof OctetSequenceKey || key.isPrivate();
    }

    private static List<JWK> verificationKeys(List<JWK> keys, JWSAlgorithm algorithm, String keyId) {
        List<JWK> usable = keys.stream()
                .filter(key -> matchesAlgorithm(key, algorithm))
                .filter(key -> key.getKeyUse() == null || KeyUse.SIGNATURE.equals(key.getKeyUse()))
                .toList();
        if (keyId != null) {
            List<JWK> byId = usable.stream().filter(key -> keyId.equals(key.getKeyID())).toList();
            usable = byId.isEmpty() ? usable.stream().filter(key -> key.getKeyID() == null).toList() : byId;
        }
        if (usable.isEmpty()) {
            throw HostHelperSupport.invalid(VERIFY, "no-matching-key", "no key matches alg " + algorithm.getName()
                    + (keyId == null ? "" : " and kid " + keyId));
        }
        return usable;
    }

    private static boolean matchesAlgorithm(JWK key, JWSAlgorithm algorithm) {
        if (key.getAlgorithm() != null && !key.getAlgorithm().getName().equals(algorithm.getName())) return false;
        if (JWSAlgorithm.Family.HMAC_SHA.contains(algorithm)) return key instanceof OctetSequenceKey;
        if (JWSAlgorithm.Family.RSA.contains(algorithm)) return key instanceof RSAKey;
        if (key instanceof ECKey ecKey) return Objects.equals(curveFor(algorithm), ecKey.getCurve());
        return JWSAlgorithm.EdDSA.equals(algorithm) && key instanceof OctetKeyPair octetKeyPair
                && Curve.Ed25519.equals(octetKeyPair.getCurve());
    }

    private static Curve curveFor(JWSAlgorithm algorithm) {
        if (JWSAlgorithm.ES256.equals(algorithm)) return Curve.P_256;
        if (JWSAlgorithm.ES384.equals(algorithm)) return Curve.P_384;
        if (JWSAlgorithm.ES512.equals(algorithm)) return Curve.P_521;
        return null;
    }

    private static JWSSigner signer(JWK key) throws JOSEException {
        if (key instanceof OctetSequenceKey secret) return new MACSigner(secret);
        if (key instanceof RSAKey rsaKey) return new RSASSASigner(rsaKey);
        if (key instanceof ECKey ecKey) return new ECDSASigner(ecKey);
        return new Ed25519JwsSigner(((OctetKeyPair) key).getDecodedD());
    }

    private static JWSVerifier verifier(JWK key) throws JOSEException {
        if (key instanceof OctetSequenceKey secret) return new MACVerifier(secret);
        if (key instanceof RSAKey rsaKey) return new RSASSAVerifier(rsaKey);
        if (key instanceof ECKey ecKey) return new ECDSAVerifier(ecKey);
        return new Ed25519JwsVerifier(((OctetKeyPair) key).getDecodedX());
    }

    private static List<JWK> parseKeys(String keyText, JWSAlgorithm algorithm, String helper) {
        String trimmed = keyText.trim();
        if (trimmed.isEmpty()) {
            throw HostHelperSupport.invalid(helper, "missing-key", "key is required");
        }
        if (trimmed.contains(PEM_MARKER)) return pemKeys(trimmed, helper);
        if (trimmed.startsWith("{")) return jsonKeys(trimmed, helper);
        if (!JWSAlgorithm.Family.HMAC_SHA.contains(algorithm)) {
            throw HostHelperSupport.invalid(helper, "invalid-key",
                    algorithm.getName() + " needs a JWK, JWKS or PEM key, not a plain secret");
        }
        return List.of(new OctetSequenceKey.Builder(keyText.getBytes(StandardCharsets.UTF_8)).build());
    }

    private static List<JWK> jsonKeys(String json, String helper) {
        try {
            Map<String, Object> object = JSONObjectUtils.parse(json);
            if (object.containsKey("keys")) return JWKSet.parse(object).getKeys();
            return List.of(JWK.parse(object));
        } catch (ParseException e) {
            throw HostHelperSupport.invalid(helper, "invalid-jwk", "key is not a valid JWK or JWKS: " + e.getMessage());
        }
    }

    private static List<JWK> pemKeys(String pem, String helper) {
        List<JWK> keys = new ArrayList<>();
        try (PEMParser parser = new PEMParser(new StringReader(pem))) {
            Object entry = parser.readObject();
            while (entry != null) {
                keys.add(pemEntryToJwk(entry, helper));
                entry = parser.readObject();
            }
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            throw HostHelperSupport.invalid(helper, "invalid-pem", "PEM key could not be read: " + e.getMessage());
        }
        if (keys.isEmpty()) {
            throw HostHelperSupport.invalid(helper, "invalid-pem", "PEM text holds no key");
        }
        return keys;
    }

    private static JWK pemEntryToJwk(Object entry, String helper) throws IOException, GeneralSecurityException {
        if (entry instanceof PEMEncryptedKeyPair || entry instanceof PKCS8EncryptedPrivateKeyInfo) {
            throw HostHelperSupport.invalid(helper, "encrypted-pem", "encrypted PEM keys are not supported");
        }
        if (entry instanceof X509CertificateHolder certificate) {
            return publicJwk(certificate.getSubjectPublicKeyInfo());
        }
        if (entry instanceof SubjectPublicKeyInfo publicKeyInfo) return publicJwk(publicKeyInfo);
        if (entry instanceof PEMKeyPair keyPair) {
            return privateJwk(keyPair.getPrivateKeyInfo());
        }
        if (entry instanceof PrivateKeyInfo privateKeyInfo) return privateJwk(privateKeyInfo);
        throw HostHelperSupport.invalid(helper, "invalid-pem",
                "unsupported PEM object " + entry.getClass().getSimpleName());
    }

    private static JWK publicJwk(SubjectPublicKeyInfo info) throws IOException {
        ASN1ObjectIdentifier algorithmId = info.getAlgorithm().getAlgorithm();
        if (EdECObjectIdentifiers.id_Ed25519.equals(algorithmId)) {
            return new OctetKeyPair.Builder(Curve.Ed25519,
                    Base64URL.encode(info.getPublicKeyData().getBytes())).build();
        }
        return jcaJwk(PEM_CONVERTER.getPublicKey(info), null);
    }

    private static JWK privateJwk(PrivateKeyInfo info) throws IOException, GeneralSecurityException {
        ASN1ObjectIdentifier algorithmId = info.getPrivateKeyAlgorithm().getAlgorithm();
        if (EdECObjectIdentifiers.id_Ed25519.equals(algorithmId)) {
            Ed25519PrivateKeyParameters privateKey = (Ed25519PrivateKeyParameters)
                    PrivateKeyFactory.createKey(info);
            return new OctetKeyPair.Builder(Curve.Ed25519,
                    Base64URL.encode(privateKey.generatePublicKey().getEncoded()))
                    .d(Base64URL.encode(privateKey.getEncoded()))
                    .build();
        }
        PrivateKey privateKey = PEM_CONVERTER.getPrivateKey(info);
        return jcaJwk(derivePublicKey(privateKey, info), privateKey);
    }

    private static PublicKey derivePublicKey(PrivateKey privateKey, PrivateKeyInfo info)
            throws GeneralSecurityException {
        if (privateKey instanceof RSAPrivateCrtKey rsaPrivateKey) {
            return KeyFactory.getInstance("RSA").generatePublic(
                    new RSAPublicKeySpec(rsaPrivateKey.getModulus(), rsaPrivateKey.getPublicExponent()));
        }
        if (privateKey instanceof ECPrivateKey ecPrivateKey) {
            ASN1ObjectIdentifier curveOid = ASN1ObjectIdentifier.getInstance(
                    info.getPrivateKeyAlgorithm().getParameters());
            X9ECParameters curve = ECNamedCurveTable.getByOID(curveOid);
            return KeyFactory.getInstance("EC").generatePublic(
                    new ECPublicKeySpec(publicPoint(curve, ecPrivateKey.getS()), ecPrivateKey.getParams()));
        }
        throw new GeneralSecurityException("unsupported private key type " + privateKey.getAlgorithm());
    }

    private static ECPoint publicPoint(X9ECParameters curve, BigInteger privateValue) {
        byte[] uncompressed = curve.getG().multiply(privateValue).getEncoded(false);
        int coordinateBytes = (uncompressed.length - 1) / 2;
        return new ECPoint(new BigInteger(1, Arrays.copyOfRange(uncompressed, 1, 1 + coordinateBytes)),
                new BigInteger(1, Arrays.copyOfRange(uncompressed, 1 + coordinateBytes, uncompressed.length)));
    }

    private static JWK jcaJwk(PublicKey publicKey, PrivateKey privateKey) throws IOException {
        if (publicKey instanceof RSAPublicKey rsaPublicKey) {
            RSAKey.Builder builder = new RSAKey.Builder(rsaPublicKey);
            if (privateKey != null) builder.privateKey(privateKey);
            return builder.build();
        }
        if (publicKey instanceof ECPublicKey ecPublicKey) {
            Curve curve = Curve.forECParameterSpec(ecPublicKey.getParams());
            if (curve == null) throw new IOException("unsupported EC curve");
            ECKey.Builder builder = new ECKey.Builder(curve, ecPublicKey);
            if (privateKey != null) builder.privateKey(privateKey);
            return builder.build();
        }
        throw new IOException("unsupported key type " + publicKey.getAlgorithm());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objectMap(Value value, String name) {
        Object converted = HostHelperSupport.toJava(value, SIGN);
        if (!(converted instanceof Map<?, ?>)) {
            throw HostHelperSupport.invalid(SIGN, HostHelperSupport.reasonCode("invalid", name),
                    name + " must be an object");
        }
        return (Map<String, Object>) converted;
    }

    private static final class Ed25519JwsSigner implements JWSSigner {

        private final Ed25519PrivateKeyParameters privateKey;
        private final JCAContext context = new JCAContext();

        Ed25519JwsSigner(byte[] privateKeyBytes) {
            this.privateKey = new Ed25519PrivateKeyParameters(privateKeyBytes, 0);
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) {
            Ed25519Signer signer = new Ed25519Signer();
            signer.init(true, this.privateKey);
            signer.update(signingInput, 0, signingInput.length);
            return Base64URL.encode(signer.generateSignature());
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.EdDSA);
        }

        @Override
        public JCAContext getJCAContext() {
            return this.context;
        }
    }

    private static final class Ed25519JwsVerifier implements JWSVerifier {

        private final Ed25519PublicKeyParameters publicKey;
        private final JCAContext context = new JCAContext();

        Ed25519JwsVerifier(byte[] publicKeyBytes) {
            this.publicKey = new Ed25519PublicKeyParameters(publicKeyBytes, 0);
        }

        @Override
        public boolean verify(JWSHeader header, byte[] signingInput, Base64URL signature) {
            Ed25519Signer verifier = new Ed25519Signer();
            verifier.init(false, this.publicKey);
            verifier.update(signingInput, 0, signingInput.length);
            return verifier.verifySignature(signature.decode());
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.EdDSA);
        }

        @Override
        public JCAContext getJCAContext() {
            return this.context;
        }
    }
}
