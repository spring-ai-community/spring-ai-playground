title: Security & Crypto
description: Default Tools - Security & Crypto reference. 17 tools - hashes, HMAC, JWT sign, verify and decode, TOTP codes, password generation, hashing, strength and breach checks, secure random values and ids, and PII and secret detection.

# Default Tools - Security & Crypto

The 17 tools on this page handle the security chores an agent should never improvise: hashing and signing, JSON Web Tokens, one-time codes, passwords, secure random values, and finding personal data or leaked secrets in text. In Tool Studio they carry the `CRYPTO` and `SECURITY` categories, except `checkPasswordBreached`, which carries `WEB` because it calls an API.

## Risk and approval { #risk-and-approval }

16 of the 17 rank **L0**: they compute in memory through `crypto.subtle` (backed by `java.security` and `javax.crypto`) and the `safety.crypto` and `safety.jwt` helpers, with no network, no filesystem and no API keys.

`checkPasswordBreached` ranks **L3**. It may only call `api.pwnedpasswords.com`, and it sends just the first 5 characters of the password's SHA-1 hash (the k-anonymity range API), never the password.

The tools refuse the classic mistakes: JWT signing and verification reject `alg: none`, and signing also rejects a PEM public key used as an HMAC secret and keys too short for the algorithm; bcrypt cost is limited to 4-15, argon2id memory to 64 MiB, and hash comparisons run in constant time.

## Hashes and signatures { #hashes-and-signatures }

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="hash" data-tool-id="hash" data-tool-title="hash" markdown>
<div class="tcg-name"><span class="tcg-name__text">hash</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-pound:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes the hash of UTF-8 text. Algorithms: SHA-256 (default), SHA-384, SHA-512, SHA3-256, SHA3-512, plus SHA-1 and MD5 for legacy checksums only. Returns lowercase hex.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `algorithm`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to hash |
| `algorithm` | `STRING` |  | SHA-256 \| SHA-384 \| SHA-512 \| SHA3-256 \| SHA3-512 \| SHA-1 \| MD5 |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes a hash of UTF-8 text and returns lowercase hex.
 *
 * Supported algorithms:  SHA-256 (default), SHA-384, SHA-512, SHA3-256, SHA3-512,
 * plus SHA-1 and MD5 for compatibility with existing checksums only (not for security).
 *
 * Uses the host-injected WebCrypto API (crypto.subtle.digest).
 */

if (text == null) throw new Error('text required');
const alg = algorithm || 'SHA-256';
const supported = [
  'SHA-256',
  'SHA-384',
  'SHA-512',
  'SHA3-256',
  'SHA3-512',
  'SHA-1',
  'MD5',
];
if (!supported.includes(alg))
  throw new Error('algorithm must be one of ' + supported.join(', '));

const bytes = new TextEncoder().encode(String(text));
const digest = await crypto.subtle.digest(alg, bytes);

const arr = Array.isArray(digest) ? digest : Array.from(digest);
return arr.map((b) => (b & 0xff).toString(16).padStart(2, '0')).join('');
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="hmac" data-tool-id="hmac" data-tool-title="hmac" markdown>
<div class="tcg-name"><span class="tcg-name__text">hmac</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-variant:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Computes an HMAC signature over UTF-8 text using a secret. Algorithms: SHA-256 (default), SHA-384, SHA-512. Returns lowercase hex.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `secret` · `text` · `algorithm`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `secret` | `STRING` | ✓ | Secret key (UTF-8 string) |
| `text` | `STRING` | ✓ | Text to sign |
| `algorithm` | `STRING` |  | SHA-256 \| SHA-384 \| SHA-512 |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Computes an HMAC over UTF-8 text using a shared secret. Returns lowercase hex.
 *
 * Supported HMAC hashes:  SHA-256 (default), SHA-384, SHA-512.
 *
 * Uses WebCrypto:  importKey('raw', ..., HMAC) → sign('HMAC', key, data).
 */

if (secret == null || secret === '') throw new Error('secret required');
if (text == null) throw new Error('text required');
const alg = algorithm || 'SHA-256';

const keyBytes = new TextEncoder().encode(String(secret));
const key = await crypto.subtle.importKey(
  'raw',
  keyBytes,
  { name: 'HMAC', hash: alg },
  false,
  ['sign']
);

const sig = await crypto.subtle.sign(
  'HMAC',
  key,
  new TextEncoder().encode(String(text))
);

const arr = Array.isArray(sig) ? sig : Array.from(sig);
return arr.map((b) => (b & 0xff).toString(16).padStart(2, '0')).join('');
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="jwtSign" data-tool-id="jwtSign" data-tool-title="jwtSign" markdown>
<div class="tcg-name"><span class="tcg-name__text">jwtSign</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-variant:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Creates a signed JWT. Algorithms: HS256/HS384/HS512 with a shared secret (at least 32/48/64 bytes), RS256/RS384/RS512 with an RSA private key (2048 bits or more), ES256/ES384/ES512 with a P-256/P-384/P-521 private key, and EdDSA with an Ed25519 private key.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `claims` · `key` · `algorithm` · `header` · `expiresInSeconds`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Private keys are given as JWK or PEM (PKCS#8, PKCS#1 or SEC1; encrypted PEM is not supported). The key passes through tool arguments and logs, so use test keys. The `typ` header is JWT, and a JWK `kid` is copied into the header unless `header` overrides it.

Returns: { token, algorithm, header, claims }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `claims` | `OBJECT` | ✓ | JWT claims object (sub, iss, aud, custom fields) |
| `key` | `STRING` | ✓ | HMAC secret, or private key as JWK JSON or PEM |
| `algorithm` | `STRING` |  | HS256 (default) \| HS384 \| HS512 \| RS256 \| RS384 \| RS512 \| ES256 \| ES384 \| ES512 \| EdDSA |
| `header` | `OBJECT` |  | Extra header fields such as kid (optional) |
| `expiresInSeconds` | `INTEGER` |  | Adds iat (now) and exp (now + seconds) when set |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Creates a signed JWT (compact JWS) with the host JOSE library.
 *
 * Algorithms: HS256/384/512 (shared secret), RS256/384/512 (RSA), ES256/384/512 (P-256/P-384/P-521),
 * EdDSA (Ed25519). key is the HMAC secret, or a private key as JWK or PEM.
 * expiresInSeconds adds iat (now) and exp (now + expiresInSeconds).
 */

if (claims == null || typeof claims !== 'object' || Array.isArray(claims)) {
  throw new Error('claims must be an object');
}
if (typeof key !== 'string' || key === '') throw new Error('key is required');

const payload = { ...claims };
if (expiresInSeconds != null) {
  if (!Number.isInteger(expiresInSeconds) || expiresInSeconds <= 0) {
    throw new Error('expiresInSeconds must be a positive integer');
  }
  const now = Math.floor(Date.now() / 1000);
  payload.iat = now;
  payload.exp = now + expiresInSeconds;
}

const signed = safety.jwt.sign(
  { header: header || {}, claims: payload },
  key,
  algorithm || 'HS256'
);
return {
  token: signed.token,
  algorithm: signed.algorithm,
  header: signed.header,
  claims: signed.claims,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="jwtVerify" data-tool-id="jwtVerify" data-tool-title="jwtVerify" markdown>
<div class="tcg-name"><span class="tcg-name__text">jwtVerify</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-check-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Verifies a JWT signature and returns the decoded payload on success: HS256/384/512 with a shared secret, RS256/384/512, ES256/384/512 and EdDSA with a public key (JWK, JWKS or PEM). The key type must match the token's alg, so a public key is refused for an HS token. Also checks exp and nbf claims when present.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `token` · `secret`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `token` | `STRING` | ✓ | JWT compact form |
| `secret` | `STRING` | ✓ | Shared HMAC secret for HS tokens, or the public key as JWK, JWKS or PEM for RS/ES/EdDSA tokens |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Verifies a JWT signature and returns the decoded payload, plus any structural validity issues.
 *
 * HS256/HS384/HS512 tokens are checked with the shared secret on the host WebCrypto API.
 * RS256/384/512, ES256/384/512 and EdDSA tokens are checked through safety.jwt.verify with a
 * public key given as JWK, JWKS (the token's kid selects the key) or PEM.
 * Key text (PEM, JWK or JWKS) always goes through safety.jwt.verify, whatever alg the token claims,
 * so a public key is never used as an HMAC secret.
 *
 * Return shape:
 *   { valid, algorithm, header, payload, reasons }   (plus keyId for asymmetric tokens)
 *
 * `reasons` is empty on success; otherwise it lists every failed check
 * (bad signature, token expired, token not yet valid).
 *
 * Constant-time-style equality (XOR-accumulate) for HMAC
 * so the verifier doesn't leak signature bytes via timing.
 */

if (token == null || token === '') throw new Error('token required');
if (secret == null || secret === '') throw new Error('secret required');

const parts = String(token).split('.');
if (parts.length !== 3) throw new Error('JWT must have 3 segments');

function b64urlDecode(s) {
  s = s.replace(/-/g, '+').replace(/_/g, '/');
  const pad = s.length % 4;
  if (pad) s += '='.repeat(4 - pad);
  return Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
}
function b64urlDecodeJson(s) {
  return JSON.parse(new TextDecoder().decode(b64urlDecode(s)));
}

const header = b64urlDecodeJson(parts[0]);
const alg = String(header.alg || '');
const ASYMMETRIC = [
  'RS256',
  'RS384',
  'RS512',
  'ES256',
  'ES384',
  'ES512',
  'EdDSA',
];

function isKeyText(text) {
  if (text.includes('-----BEGIN')) return true;
  try {
    const json = JSON.parse(text);
    return json != null && (json.kty != null || Array.isArray(json.keys));
  } catch {
    return false;
  }
}

if (ASYMMETRIC.includes(alg) || isKeyText(String(secret))) {
  const verified = safety.jwt.verify(String(token), String(secret));
  return {
    valid: verified.valid,
    algorithm: verified.algorithm,
    keyId: verified.keyId,
    header: verified.header,
    payload: verified.payload,
    reasons: Array.from(verified.reasons),
  };
}

const payload = b64urlDecodeJson(parts[1]);
const hashAlg = { HS256: 'SHA-256', HS384: 'SHA-384', HS512: 'SHA-512' }[
  alg.toUpperCase()
];
if (!hashAlg) throw new Error('unsupported alg: ' + alg);

const keyBytes = new TextEncoder().encode(String(secret));
const key = await crypto.subtle.importKey(
  'raw',
  keyBytes,
  { name: 'HMAC', hash: hashAlg },
  false,
  ['sign']
);

const signingInput = new TextEncoder().encode(parts[0] + '.' + parts[1]);
const expected = await crypto.subtle.sign('HMAC', key, signingInput);

// Constant-time compare expected vs provided signature.
const expectedBytes = Array.isArray(expected) ? expected : Array.from(expected);
const actualBytes = Array.from(b64urlDecode(parts[2]));
let acc = 0;
const len = Math.max(expectedBytes.length, actualBytes.length);
for (let idx = 0; idx < len; idx++) {
  acc |= (expectedBytes[idx] || 0) ^ (actualBytes[idx] || 0);
}
const sigOk = expectedBytes.length === actualBytes.length && acc === 0;

const now = Math.floor(Date.now() / 1000);
const reasons = [];
if (!sigOk) reasons.push('bad signature');
if (typeof payload.exp === 'number' && now >= payload.exp)
  reasons.push('token expired');
if (typeof payload.nbf === 'number' && now < payload.nbf)
  reasons.push('token not yet valid');

return {
  valid: reasons.length === 0,
  algorithm: alg.toUpperCase(),
  header,
  payload,
  reasons,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="jwtDecode" data-tool-id="jwtDecode" data-tool-title="jwtDecode" markdown>
<div class="tcg-name"><span class="tcg-name__text">jwtDecode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-key-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Decodes a JWT without verifying its signature. Returns the header and payload as JSON, plus signaturePresent.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `token`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `token` | `STRING` | ✓ | JWT compact form (header.payload.signature) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Decodes a JWT (header + payload) WITHOUT verifying the signature.
 *
 * Returns:  { header, payload, signaturePresent }
 *
 * Use this for inspection only. To validate authenticity, pass the token
 * through `jwtVerify` with the shared secret.
 *
 * Uses host-injected atob + standard TextDecoder.
 */

if (token == null || token === '') throw new Error('token required');
const parts = String(token).split('.');
if (parts.length < 2)
  throw new Error('not a JWT (expected at least 2 segments)');

function b64urlDecode(s) {
  s = s.replace(/-/g, '+').replace(/_/g, '/');
  const pad = s.length % 4;
  if (pad) s += '='.repeat(4 - pad);
  return new TextDecoder('utf-8', { fatal: false }).decode(
    Uint8Array.from(atob(s), (c) => c.charCodeAt(0))
  );
}

const header = JSON.parse(b64urlDecode(parts[0]));
const payload = JSON.parse(b64urlDecode(parts[1]));
return {
  header,
  payload,
  signaturePresent: parts.length >= 3 && parts[2].length > 0,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="totpCode" data-tool-id="totpCode" data-tool-title="totpCode" markdown>
<div class="tcg-name"><span class="tcg-name__text">totpCode</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-two-factor-authentication:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates an RFC 6238 time-based one-time password from a Base32 secret, the same code an authenticator app shows.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `secret` · `digits` · `period` · `algorithm` · `time`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Defaults follow the RFC and common apps: SHA-1, 6 digits, 30-second period. `time` overrides the current Unix time, for checking codes or tests. The secret passes through tool arguments and logs, so do not use secrets that protect real accounts.

Returns: { code, digits, period, algorithm, counter, validForSeconds }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `secret` | `STRING` | ✓ | Base32 shared secret (spaces and padding ignored) |
| `digits` | `INTEGER` |  | Code length 6 (default), 7 or 8 |
| `period` | `INTEGER` |  | Time step in seconds, 1-300 (default 30) |
| `algorithm` | `STRING` |  | SHA-1 (default) \| SHA-256 \| SHA-512 |
| `time` | `INTEGER` |  | Unix time in seconds to compute the code for (default now) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Generates an RFC 6238 time-based one-time password (TOTP), the code shown by authenticator apps.
 *
 * secret is the Base32 shared secret from the enrollment QR code (otpauth://...&secret=...).
 * HMAC runs on the host WebCrypto API; SHA-1 is the RFC default and what most apps use.
 */

const ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
const HASHES = { 'SHA-1': 'SHA-1', 'SHA-256': 'SHA-256', 'SHA-512': 'SHA-512' };

function decodeBase32(input) {
  const cleaned = String(input)
    .toUpperCase()
    .replace(/[\s=-]/g, '');
  if (cleaned === '') throw new Error('secret is required');
  const bytes = [];
  let buffer = 0;
  let bits = 0;
  for (const character of cleaned) {
    const value = ALPHABET.indexOf(character);
    if (value < 0) throw new Error('secret is not valid Base32: ' + character);
    buffer = (buffer << 5) | value;
    bits += 5;
    if (bits >= 8) {
      bits -= 8;
      bytes.push((buffer >>> bits) & 0xff);
    }
  }
  return new Uint8Array(bytes);
}

function counterBytes(counter) {
  const bytes = new Uint8Array(8);
  let remaining = counter;
  for (let index = 7; index >= 0; index--) {
    bytes[index] = remaining % 256;
    remaining = Math.floor(remaining / 256);
  }
  return bytes;
}

const hashName = HASHES[String(algorithm || 'SHA-1').toUpperCase()];
if (!hashName) throw new Error('algorithm must be SHA-1, SHA-256 or SHA-512');
const codeDigits = digits == null ? 6 : digits;
if (!Number.isInteger(codeDigits) || codeDigits < 6 || codeDigits > 8)
  throw new Error('digits must be 6, 7 or 8');
const stepSeconds = period == null ? 30 : period;
if (!Number.isInteger(stepSeconds) || stepSeconds < 1 || stepSeconds > 300) {
  throw new Error('period must be an integer between 1 and 300');
}
const unixSeconds = time == null ? Math.floor(Date.now() / 1000) : time;
if (!Number.isInteger(unixSeconds) || unixSeconds < 0)
  throw new Error('time must be a non-negative integer');

const counter = Math.floor(unixSeconds / stepSeconds);
const hmacKey = await crypto.subtle.importKey(
  'raw',
  decodeBase32(secret),
  { name: 'HMAC', hash: hashName },
  false,
  ['sign']
);
const mac = Array.from(
  await crypto.subtle.sign('HMAC', hmacKey, counterBytes(counter))
);
const offset = mac[mac.length - 1] & 0x0f;
const binary =
  (mac[offset] & 0x7f) * 2 ** 24 +
  (mac[offset + 1] << 16) +
  (mac[offset + 2] << 8) +
  mac[offset + 3];
const code = String(binary % 10 ** codeDigits).padStart(codeDigits, '0');

return {
  code,
  digits: codeDigits,
  period: stepSeconds,
  algorithm: hashName,
  counter,
  validForSeconds: stepSeconds - (unixSeconds % stepSeconds),
};
```

</details>

</div>
</div>

</div>

## Passwords { #passwords }

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="passwordGenerate" data-tool-id="passwordGenerate" data-tool-title="passwordGenerate" markdown>
<div class="tcg-name"><span class="tcg-name__text">passwordGenerate</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-form-textbox-password:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates a strong random password from selected character classes. Uses crypto.getRandomValues for unbiased selection.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `length` · `includeLowercase` · `includeUppercase` · `includeDigits` · `includeSymbols`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `length` | `INTEGER` |  | Password length (default 16, min 4, max 256) |
| `includeLowercase` | `BOOLEAN` |  | Include a-z |
| `includeUppercase` | `BOOLEAN` |  | Include A-Z |
| `includeDigits` | `BOOLEAN` |  | Include 0-9 |
| `includeSymbols` | `BOOLEAN` |  | Include ASCII punctuation |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Generates a strong random password from selected character classes.
 *
 * Guarantees one character from EACH enabled class, then fills the rest
 * uniformly from the union and shuffles cryptographically. Uses unbiased
 * rejection sampling - no modulo bias.
 *
 * Defaults: length 16, classes lower/upper/digits enabled, symbols off.
 * Uses host crypto.getRandomValues.
 */

const len = length == null ? 16 : Number(length);
if (!Number.isInteger(len) || len < 4 || len > 256)
  throw new Error('length must be 4..256');

const lo = 'abcdefghijklmnopqrstuvwxyz';
const up = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
const di = '0123456789';
const sy = '!@#$%^&*()-_=+[]{};:,.<>/?';

const useLo = includeLowercase !== false;
const useUp = includeUppercase !== false;
const useDi = includeDigits !== false;
const useSy = includeSymbols === true;

let pool = '';
if (useLo) pool += lo;
if (useUp) pool += up;
if (useDi) pool += di;
if (useSy) pool += sy;
if (pool.length === 0) throw new Error('at least one character class required');

const required = [];
if (useLo) required.push(lo);
if (useUp) required.push(up);
if (useDi) required.push(di);
if (useSy) required.push(sy);

// Unbiased pick via rejection sampling on the high-resolution random pool.
function pick(alphabet) {
  const buf = new Uint32Array(1);
  const max = Math.floor(0xffffffff / alphabet.length) * alphabet.length;
  do {
    crypto.getRandomValues(buf);
  } while (buf[0] >= max);
  return alphabet[buf[0] % alphabet.length];
}

const chars = required.map(pick);
while (chars.length < len) chars.push(pick(pool));

// Fisher-Yates shuffle, also with rejection-sampled randomness.
for (let i = chars.length - 1; i > 0; i--) {
  const buf = new Uint32Array(1);
  const max = Math.floor(0xffffffff / (i + 1)) * (i + 1);
  do {
    crypto.getRandomValues(buf);
  } while (buf[0] >= max);
  const j = buf[0] % (i + 1);
  [chars[i], chars[j]] = [chars[j], chars[i]];
}
return chars.join('');
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="passwordHash" data-tool-id="passwordHash" data-tool-title="passwordHash" markdown>
<div class="tcg-name"><span class="tcg-name__text">passwordHash</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-form-textbox-password:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Hashes a password for storage with bcrypt or Argon2id, or verifies a password against a stored hash.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `mode` · `password` · `algorithm` · `cost` · `hash`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

bcrypt cost is the log2 work factor (4-15, default 10), and bcrypt accepts passwords of at most 72 UTF-8 bytes; argon2id cost is the iteration count (1-10, default 2) with 19 MiB memory and parallelism 1. Verify mode accepts $2a$, $2b$, $2y$ bcrypt and $argon2id$ v=19 PHC strings with bcrypt cost 4-15 and argon2id memory up to 64 MiB. The password passes through tool arguments and logs, so use test passwords.

Returns: hash mode { mode, algorithm, hash }; verify mode { mode, match }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `mode` | `STRING` |  | hash (default) \| verify |
| `password` | `STRING` | ✓ | Password to hash or verify |
| `algorithm` | `STRING` |  | bcrypt (default) \| argon2id (hash mode) |
| `cost` | `INTEGER` |  | bcrypt work factor 4-15 or argon2id iterations 1-10 (hash mode) |
| `hash` | `STRING` |  | Stored bcrypt or argon2id hash (verify mode) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Hashes a password for storage, or checks a password against a stored hash,
 * with the host BouncyCastle bcrypt and Argon2id implementations.
 *
 * hash mode: bcrypt cost is the log2 work factor (4-15, default 10);
 *            argon2id cost is the iteration count (1-10, default 2) with 19 MiB memory.
 * verify mode: accepts $2a$/$2b$/$2y$ bcrypt and $argon2id$ v=19 PHC strings.
 */

const operation = mode || 'hash';
if (typeof password !== 'string' || password === '')
  throw new Error('password is required');

if (operation === 'verify') {
  if (typeof hash !== 'string' || hash === '')
    throw new Error('hash is required in verify mode');
  return {
    mode: 'verify',
    match: safety.crypto.passwordVerify(password, hash),
  };
}
if (operation !== 'hash') throw new Error('mode must be hash or verify');

const chosen = algorithm || 'bcrypt';
const options = { algorithm: chosen };
if (cost != null) options.cost = cost;
return {
  mode: 'hash',
  algorithm: chosen,
  hash: safety.crypto.passwordHash(password, options),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="passwordStrength" data-tool-id="passwordStrength" data-tool-title="passwordStrength" markdown>
<div class="tcg-name"><span class="tcg-name__text">passwordStrength</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-lock-check-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Estimates password strength from character-class entropy with penalties for common passwords (including leetspeak), repeated characters, sequences, keyboard runs, years and short length.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `password`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

An offline heuristic, not a breach check; the result never contains the password, but the password still passes through tool arguments and logs. Verdict by adjusted entropy: below 28 bits very weak, below 36 weak, below 60 fair, below 80 strong, otherwise very strong. Returns: { length, characterClasses: { lowercase, uppercase, digits, symbols, other }, poolSize, entropyBits, adjustedEntropyBits, penalties: [{ type, detail }], verdict, score (0-4), suggestions }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `password` | `STRING` | ✓ | Password to evaluate |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const COMMON = new Set(
  (
    'password passw0rd p@ssword 123456 1234567 12345678 123456789 1234567890 qwerty qwertyuiop ' +
    'abc123 111111 000000 letmein welcome monkey dragon master iloveyou sunshine princess football baseball ' +
    'shadow superman batman trustno1 admin administrator login secret starwars whatever freedom hello ' +
    'charlie donald michael jordan mustang access flower hunter killer computer internet samsung google ' +
    'qazwsx zxcvbnm asdfgh 1q2w3e4r 1qaz2wsx changeme default guest test root toor'
  ).split(' ')
);
const KEYBOARD_ROWS = [
  'qwertyuiop',
  'asdfghjkl',
  'zxcvbnm',
  '1qaz2wsx3edc4rfv',
  'qazwsxedcrfv',
];
const LEET = {
  0: 'o',
  1: 'l',
  3: 'e',
  4: 'a',
  5: 's',
  7: 't',
  '@': 'a',
  $: 's',
  '!': 'i',
};
const VERDICTS = [
  { below: 28, verdict: 'very weak', score: 0 },
  { below: 36, verdict: 'weak', score: 1 },
  { below: 60, verdict: 'fair', score: 2 },
  { below: 80, verdict: 'strong', score: 3 },
  { below: Infinity, verdict: 'very strong', score: 4 },
];

if (password == null || String(password) === '')
  throw new Error('password is required');
const secret = String(password);
const characters = [...secret];
if (characters.length > 256)
  throw new Error('password is limited to 256 characters');

const classes = {
  lowercase: characters.some((char) => /[a-z]/.test(char)),
  uppercase: characters.some((char) => /[A-Z]/.test(char)),
  digits: characters.some((char) => /\d/.test(char)),
  symbols: characters.some((char) =>
    /[\x20-\x2f\x3a-\x40\x5b-\x60\x7b-\x7e]/.test(char)
  ),
  other: characters.some((char) => !/[\x20-\x7e]/.test(char)),
};
const poolSize =
  (classes.lowercase ? 26 : 0) +
  (classes.uppercase ? 26 : 0) +
  (classes.digits ? 10 : 0) +
  (classes.symbols ? 33 : 0) +
  (classes.other ? 100 : 0);
const bitsPerChar = Math.log2(poolSize);
const naiveBits = characters.length * bitsPerChar;

const lower = secret.toLowerCase();
const unleet = [...lower].map((char) => LEET[char] ?? char).join('');
const penalties = [];
const weakChars = new Array(characters.length).fill(false);
const markWeak = (start, length) => {
  for (
    let index = start;
    index < start + length && index < weakChars.length;
    index++
  )
    weakChars[index] = true;
};

if (COMMON.has(lower) || COMMON.has(unleet)) {
  penalties.push({
    type: 'common-password',
    detail: 'appears in common password lists',
  });
  markWeak(0, characters.length);
}
for (const word of COMMON) {
  if (word.length < 4 || lower === word || unleet === word) continue;
  const position = lower.includes(word)
    ? lower.indexOf(word)
    : unleet.indexOf(word);
  if (position >= 0) {
    penalties.push({
      type: 'common-word',
      detail: `contains a common password fragment (${word.length} characters)`,
    });
    markWeak(position, word.length);
  }
}

for (let index = 0; index < characters.length;) {
  let end = index + 1;
  while (end < characters.length && characters[end] === characters[index])
    end++;
  if (end - index >= 3) {
    penalties.push({
      type: 'repeated',
      detail: `${end - index} repeated characters`,
    });
    markWeak(index + 1, end - index - 1);
  }
  index = end;
}

const codes = characters.map((char) => char.toLowerCase().codePointAt(0));
for (let index = 0; index < codes.length - 2;) {
  const step = codes[index + 1] - codes[index];
  let end = index + 1;
  if (Math.abs(step) === 1)
    while (end < codes.length && codes[end] - codes[end - 1] === step) end++;
  if (end - index >= 3) {
    penalties.push({
      type: 'sequence',
      detail: `${end - index}-character ${step > 0 ? 'ascending' : 'descending'} sequence`,
    });
    markWeak(index + 1, end - index - 1);
    index = end;
  } else {
    index++;
  }
}

for (const row of KEYBOARD_ROWS) {
  for (let length = Math.min(row.length, lower.length); length >= 4; length--) {
    const hit = [...Array(row.length - length + 1).keys()]
      .map((start) => row.slice(start, start + length))
      .find(
        (fragment) =>
          lower.includes(fragment) ||
          lower.includes([...fragment].reverse().join(''))
      );
    if (hit) {
      penalties.push({
        type: 'keyboard-pattern',
        detail: `${length}-key keyboard run`,
      });
      const position = lower.includes(hit)
        ? lower.indexOf(hit)
        : lower.indexOf([...hit].reverse().join(''));
      markWeak(position + 1, length - 1);
      break;
    }
  }
}

const yearMatch = /(19|20)\d{2}/.exec(secret);
if (yearMatch) {
  penalties.push({ type: 'year', detail: 'contains a year-like number' });
  markWeak(yearMatch.index + 1, 3);
}

const weakCount = weakChars.filter(Boolean).length;
const commonWhole = penalties.some(
  (penalty) => penalty.type === 'common-password'
);
const adjustedBits = commonWhole
  ? Math.log2(COMMON.size)
  : Math.max(0, naiveBits - weakCount * bitsPerChar + weakCount * 1.5);
if (characters.length < 8)
  penalties.push({ type: 'short', detail: 'fewer than 8 characters' });
const lengthCapped =
  characters.length < 8 ? Math.min(adjustedBits, 27.9) : adjustedBits;
const rating = VERDICTS.find((level) => lengthCapped < level.below);

const suggestions = [];
if (characters.length < 12)
  suggestions.push(
    'use at least 12 characters; a passphrase of several unrelated words works well'
  );
if (Object.values(classes).filter(Boolean).length < 3)
  suggestions.push('mix upper and lower case letters, digits and symbols');
if (penalties.some((penalty) => penalty.type !== 'short'))
  suggestions.push(
    'avoid common words, keyboard runs, repeats, sequences and years'
  );

return {
  length: characters.length,
  characterClasses: classes,
  poolSize,
  entropyBits: Number(naiveBits.toFixed(1)),
  adjustedEntropyBits: Number(lengthCapped.toFixed(1)),
  penalties,
  verdict: rating.verdict,
  score: rating.score,
  suggestions,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="checkPasswordBreached" data-tool-id="checkPasswordBreached" data-tool-title="checkPasswordBreached" markdown>
<div class="tcg-name"><span class="tcg-name__text">checkPasswordBreached</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-alert-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Checks whether a password appears in Have I Been Pwned's Pwned Passwords breach corpus.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `password`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Uses the k-anonymity range API: only the first 5 hex characters of the password's SHA-1 hash are sent to api.pwnedpasswords.com, padded responses are requested, and the match is done locally. No API key; free to use, and attribution to Have I Been Pwned is welcome. The password itself still passes through tool arguments and logs, so do not check passwords that protect real accounts.

Returns: { success, breached, count, hashPrefix, source }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `password` | `STRING` | ✓ | Password to check |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.pwnedpasswords.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Checks whether a password appears in the Have I Been Pwned "Pwned Passwords" corpus
 * using the k-anonymity range API.
 *
 * Only the first 5 hex characters of the password's SHA-1 hash are sent:
 *   GET https://api.pwnedpasswords.com/range/{prefix}
 * The response lists matching hash suffixes with counts; the comparison happens locally.
 * Add-Padding asks the API to pad the response so its size does not reveal the prefix.
 */

if (typeof password !== 'string' || password === '')
  throw new Error('password is required');

const digest = await crypto.subtle.digest(
  'SHA-1',
  new TextEncoder().encode(password)
);
const hex = Array.from(digest)
  .map((value) => (value & 0xff).toString(16).padStart(2, '0'))
  .join('')
  .toUpperCase();
const prefix = hex.slice(0, 5);
const suffix = hex.slice(5);

const resp = await fetch('https://api.pwnedpasswords.com/range/' + prefix, {
  headers: {
    'Add-Padding': 'true',
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 200_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: 'Pwned Passwords request failed',
  };

let count = 0;
for (const line of resp.text().split('\n')) {
  const [candidate, occurrences] = line.trim().split(':');
  if (candidate === suffix) {
    count = Number.parseInt(occurrences, 10) || 0;
    break;
  }
}

return {
  success: true,
  breached: count > 0,
  count,
  hashPrefix: prefix,
  source: 'Have I Been Pwned - Pwned Passwords',
};
```

</details>

</div>
</div>

</div>

## Random values and ids { #random-values-and-ids }

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="secureRandom" data-tool-id="secureRandom" data-tool-title="secureRandom" markdown>
<div class="tcg-name"><span class="tcg-name__text">secureRandom</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dice-6-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates cryptographically secure random bytes. `encoding` is 'hex' (default), 'base64', or 'base64url'.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `bytes` · `encoding`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `bytes` | `INTEGER` |  | Number of random bytes (default 16, max 4096) |
| `encoding` | `STRING` |  | hex \| base64 \| base64url |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Generates cryptographically secure random bytes.
 *
 * - `bytes`     - number of bytes (1..4096, default 16).
 * - `encoding`  - 'hex' (default), 'base64', or 'base64url'.
 *
 * Uses crypto.getRandomValues, which delegates to the OS CSPRNG.
 */

const n = bytes == null ? 16 : Number(bytes);
if (!Number.isInteger(n) || n < 1 || n > 4096)
  throw new Error('bytes must be 1..4096');

const buf = new Uint8Array(n);
crypto.getRandomValues(buf);

const enc = (encoding || 'hex').toLowerCase();
if (enc === 'hex') {
  let out = '';
  for (const b of buf) out += b.toString(16).padStart(2, '0');
  return out;
}

let bin = '';
for (const b of buf) bin += String.fromCharCode(b);
let b64 = btoa(bin);
if (enc === 'base64url')
  b64 = b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
return b64;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="uuid" data-tool-id="uuid" data-tool-title="uuid" markdown>
<div class="tcg-name"><span class="tcg-name__text">uuid</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-identifier:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates a cryptographically random UUID v4 string.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; -</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Generates a cryptographically random UUID v4.
 *
 * Uses the host-injected crypto.randomUUID() (no static seeding -
 * each call is unpredictable).
 */

return crypto.randomUUID();

```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="generateId" data-tool-id="generateId" data-tool-title="generateId" markdown>
<div class="tcg-name"><span class="tcg-name__text">generateId</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-identifier:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Generates identifiers: UUID v7 (time-ordered), ULID, nanoid, UUID v4, or a name-based UUID v5. Random parts come from crypto.getRandomValues; nanoid uses unbiased mask sampling over the alphabet.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `type` · `count` · `size` · `alphabet` · `namespace` · `name` · `timestamp`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

UUID v5 is deterministic (SHA-1 of namespace + name per RFC 9562) and needs both namespace and name. `timestamp` fixes the time part of UUID v7 and ULID (default now). ULIDs are not monotonic within the same millisecond. Returns: { type, ids: [string], timestamp? (v7/ulid), deterministic? (v5) }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `type` | `STRING` |  | 'uuidv7' (default), 'ulid', 'nanoid', 'uuidv4' or 'uuidv5' |
| `count` | `INTEGER` |  | How many IDs to generate, 1-100 (default 1; v5 always returns one) |
| `size` | `INTEGER` |  | nanoid length, 2-256 (default 21) |
| `alphabet` | `STRING` |  | nanoid alphabet of unique characters (default URL-safe A-Za-z0-9\_-) |
| `namespace` | `STRING` |  | UUID v5 namespace: 'dns', 'url', 'oid', 'x500' or a UUID |
| `name` | `STRING` |  | UUID v5 name, e.g. a domain or URL |
| `timestamp` | `STRING` |  | ISO 8601 time for the UUID v7 / ULID time part (default now) |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const TYPES = ['uuidv7', 'ulid', 'nanoid', 'uuidv4', 'uuidv5'];
const CROCKFORD = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
const NANOID_ALPHABET =
  'useandom-26T198340PX75pxJACKVERYMINDBUSHWOLF_GQZbfghjklqvwyzrict';
const NAMESPACES = {
  dns: '6ba7b810-9dad-11d1-80b4-00c04fd430c8',
  url: '6ba7b811-9dad-11d1-80b4-00c04fd430c8',
  oid: '6ba7b812-9dad-11d1-80b4-00c04fd430c8',
  x500: '6ba7b814-9dad-11d1-80b4-00c04fd430c8',
};

function randomBytes(length) {
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  return bytes;
}

function formatUuid(bytes) {
  const hex = Array.from(bytes, (byte) =>
    byte.toString(16).padStart(2, '0')
  ).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20, 32)}`;
}

function stamp(bytes, version) {
  bytes[6] = (bytes[6] & 0x0f) | (version << 4);
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  return bytes;
}

function writeTimestamp(bytes, millis) {
  let remaining = millis;
  for (let index = 5; index >= 0; index--) {
    bytes[index] = remaining % 256;
    remaining = Math.floor(remaining / 256);
  }
}

function uuidV7(millis) {
  const bytes = randomBytes(16);
  writeTimestamp(bytes, millis);
  return formatUuid(stamp(bytes, 7));
}

function ulid(millis) {
  let time = '';
  let remaining = millis;
  for (let index = 0; index < 10; index++) {
    time = CROCKFORD[remaining % 32] + time;
    remaining = Math.floor(remaining / 32);
  }
  const random = randomBytes(10);
  let bits = 0n;
  for (const byte of random) bits = (bits << 8n) | BigInt(byte);
  let tail = '';
  for (let index = 0; index < 16; index++) {
    tail = CROCKFORD[Number(bits & 31n)] + tail;
    bits >>= 5n;
  }
  return time + tail;
}

function nanoid(alphabet, length) {
  const mask = (2 << Math.floor(Math.log2(alphabet.length - 1))) - 1;
  const step = Math.ceil((1.6 * mask * length) / alphabet.length);
  let id = '';
  while (id.length < length) {
    for (const byte of randomBytes(step)) {
      const index = byte & mask;
      if (index < alphabet.length) {
        id += alphabet[index];
        if (id.length === length) break;
      }
    }
  }
  return id;
}

function sha1(bytes) {
  const words = [];
  const bitLength = bytes.length * 8;
  const padded = new Uint8Array(((bytes.length + 9 + 63) >> 6) << 6);
  padded.set(bytes);
  padded[bytes.length] = 0x80;
  const view = new DataView(padded.buffer);
  view.setUint32(padded.length - 8, Math.floor(bitLength / 2 ** 32));
  view.setUint32(padded.length - 4, bitLength >>> 0);
  const state = [0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476, 0xc3d2e1f0];
  const rotate = (value, shift) => (value << shift) | (value >>> (32 - shift));
  for (let offset = 0; offset < padded.length; offset += 64) {
    for (let index = 0; index < 80; index++) {
      words[index] =
        index < 16
          ? view.getUint32(offset + index * 4)
          : rotate(
              words[index - 3] ^
                words[index - 8] ^
                words[index - 14] ^
                words[index - 16],
              1
            );
    }
    let [first, second, third, fourth, fifth] = state;
    for (let index = 0; index < 80; index++) {
      let mixed;
      let constant;
      if (index < 20) {
        mixed = (second & third) | (~second & fourth);
        constant = 0x5a827999;
      } else if (index < 40) {
        mixed = second ^ third ^ fourth;
        constant = 0x6ed9eba1;
      } else if (index < 60) {
        mixed = (second & third) | (second & fourth) | (third & fourth);
        constant = 0x8f1bbcdc;
      } else {
        mixed = second ^ third ^ fourth;
        constant = 0xca62c1d6;
      }
      const next =
        (rotate(first, 5) + mixed + fifth + constant + words[index]) | 0;
      fifth = fourth;
      fourth = third;
      third = rotate(second, 30);
      second = first;
      first = next;
    }
    [first, second, third, fourth, fifth].forEach((word, index) => {
      state[index] = (state[index] + word) | 0;
    });
  }
  const out = new Uint8Array(20);
  const outView = new DataView(out.buffer);
  state.forEach((word, index) => outView.setUint32(index * 4, word >>> 0));
  return out;
}

function uuidV5(namespaceText, nameText) {
  const namespaceUuid =
    NAMESPACES[String(namespaceText).toLowerCase()] ??
    String(namespaceText).toLowerCase();
  if (
    !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(
      namespaceUuid
    )
  ) {
    throw new Error("namespace must be 'dns', 'url', 'oid', 'x500' or a UUID");
  }
  const namespaceBytes = Uint8Array.from(
    namespaceUuid.replace(/-/g, '').match(/../g),
    (pair) => parseInt(pair, 16)
  );
  const nameBytes = new TextEncoder().encode(nameText);
  const input = new Uint8Array(16 + nameBytes.length);
  input.set(namespaceBytes);
  input.set(nameBytes, 16);
  return formatUuid(stamp(sha1(input).slice(0, 16), 5));
}

const kind =
  type == null || type === '' ? 'uuidv7' : String(type).toLowerCase();
if (!TYPES.includes(kind))
  throw new Error(`type must be one of: ${TYPES.join(', ')}`);
const howMany = count == null ? 1 : Number(count);
if (!Number.isInteger(howMany) || howMany < 1 || howMany > 100)
  throw new Error('count must be 1..100');

let millis = Date.now();
if (timestamp != null && String(timestamp).trim() !== '') {
  millis = new Date(String(timestamp)).getTime();
  if (Number.isNaN(millis) || millis < 0 || millis > 281474976710655)
    throw new Error('timestamp must be an ISO 8601 date-time after 1970');
}

const generators = {
  uuidv7: () => uuidV7(millis),
  ulid: () => ulid(millis),
  uuidv4: () => formatUuid(stamp(randomBytes(16), 4)),
};
let generate = generators[kind];
if (kind === 'nanoid') {
  const characters =
    alphabet == null || alphabet === '' ? NANOID_ALPHABET : String(alphabet);
  if (
    new Set(characters).size !== characters.length ||
    characters.length < 2 ||
    characters.length > 256
  ) {
    throw new Error('alphabet must have 2 to 256 unique characters');
  }
  const length = size == null ? 21 : Number(size);
  if (!Number.isInteger(length) || length < 2 || length > 256)
    throw new Error('size must be 2..256');
  generate = () => nanoid(characters, length);
} else if (kind === 'uuidv5') {
  if (namespace == null || String(namespace).trim() === '')
    throw new Error(
      'uuidv5 requires namespace (dns, url, oid, x500 or a UUID)'
    );
  if (name == null || String(name) === '')
    throw new Error('uuidv5 requires name');
  const id = uuidV5(namespace, String(name));
  return { type: kind, ids: [id], deterministic: true };
}

const ids = Array.from({ length: howMany }, generate);
const result = { type: kind, ids };
if (kind === 'uuidv7' || kind === 'ulid')
  result.timestamp = new Date(millis).toISOString();
return result;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="randomPick" data-tool-id="randomPick" data-tool-title="randomPick" markdown>
<div class="tcg-name"><span class="tcg-name__text">randomPick</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dice-6-outline:</div>
<div class="tcg-type">crypto · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Picks random items from a list (with or without replacement), shuffles a list, or rolls dice in NdM+K notation such as 2d6+1 or d%.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `items` · `count` · `replacement` · `mode` · `dice`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Uses crypto.getRandomValues with rejection sampling, so every outcome is equally likely; not reproducible and not suitable for regulated draws that need an audit trail. Up to 10,000 items, 100 dice and 1,000 sides. Returns for pick: { mode, count, replacement, poolSize, picked }. For shuffle: { mode, shuffled }. For dice: { mode, notation, rolls, modifier, total, min, max }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `items` | `ARRAY` |  | Items to pick from or shuffle, e.g. ['alice', 'bob', 'carol'] |
| `count` | `INTEGER` |  | Number of items to pick (default 1) |
| `replacement` | `BOOLEAN` |  | Allow the same item more than once (default false) |
| `mode` | `STRING` |  | 'pick', 'shuffle' or 'dice' (default 'pick', or 'dice' when only dice is given) |
| `dice` | `STRING` |  | Dice notation for dice mode, e.g. '2d6', '1d20+5', '3d8-2', 'd%' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const MODES = ['pick', 'shuffle', 'dice'];
const TWO_POW_32 = 2 ** 32;

function randomInt(bound) {
  if (bound < 1 || bound > TWO_POW_32)
    throw new Error('random bound out of range');
  const limit = TWO_POW_32 - (TWO_POW_32 % bound);
  const bytes = new Uint8Array(4);
  while (true) {
    crypto.getRandomValues(bytes);
    const sample =
      ((bytes[0] << 24) | (bytes[1] << 16) | (bytes[2] << 8) | bytes[3]) >>> 0;
    if (sample < limit) return sample % bound;
  }
}

function shuffle(list) {
  const copy = list.slice();
  for (let index = copy.length - 1; index > 0; index--) {
    const swap = randomInt(index + 1);
    [copy[index], copy[swap]] = [copy[swap], copy[index]];
  }
  return copy;
}

function asArray(value) {
  let list = value;
  if (typeof list === 'string') {
    try {
      list = JSON.parse(list);
    } catch {
      list = list
        .split(',')
        .map((item) => item.trim())
        .filter(Boolean);
    }
  }
  if (list == null || typeof list !== 'object' || list.length === undefined)
    throw new Error('items must be an array');
  return Array.from(list);
}

function rollDice(notation) {
  const match = /^(\d*)d(\d+|%)([+-]\d+)?$/i.exec(
    String(notation).replace(/\s+/g, '')
  );
  if (!match)
    throw new Error(
      `invalid dice notation '${notation}' (expected NdM, NdM+K or NdM-K, e.g. 2d6+1)`
    );
  const diceCount = match[1] === '' ? 1 : Number(match[1]);
  const sides = match[2] === '%' ? 100 : Number(match[2]);
  const modifier = match[3] == null ? 0 : Number(match[3]);
  if (diceCount < 1 || diceCount > 100)
    throw new Error('dice count must be 1..100');
  if (sides < 2 || sides > 1000) throw new Error('dice sides must be 2..1000');
  const rolls = Array.from({ length: diceCount }, () => randomInt(sides) + 1);
  const sum = rolls.reduce((total, roll) => total + roll, 0);
  return {
    mode: 'dice',
    notation: `${diceCount}d${sides}${modifier > 0 ? '+' + modifier : modifier < 0 ? modifier : ''}`,
    rolls,
    modifier,
    total: sum + modifier,
    min: diceCount + modifier,
    max: diceCount * sides + modifier,
  };
}

const hasDice = dice != null && String(dice).trim() !== '';
const chosen =
  mode == null || mode === ''
    ? hasDice
      ? 'dice'
      : 'pick'
    : String(mode).toLowerCase();
if (!MODES.includes(chosen))
  throw new Error(`mode must be one of: ${MODES.join(', ')}`);
if (chosen === 'dice') {
  if (!hasDice) throw new Error('dice mode needs dice notation such as 2d6');
  return rollDice(dice);
}

if (items == null) throw new Error('items is required for pick and shuffle');
const list = asArray(items);
if (list.length === 0) throw new Error('items must not be empty');
if (list.length > 10_000) throw new Error('items is limited to 10,000 entries');
if (chosen === 'shuffle') return { mode: 'shuffle', shuffled: shuffle(list) };

const howMany = count == null ? 1 : Number(count);
const withReplacement = replacement == null ? false : Boolean(replacement);
if (!Number.isInteger(howMany) || howMany < 1 || howMany > 10_000)
  throw new Error('count must be 1..10000');
if (!withReplacement && howMany > list.length) {
  throw new Error(
    `cannot pick ${howMany} distinct items from ${list.length}; set replacement to true`
  );
}
const picked = withReplacement
  ? Array.from({ length: howMany }, () => list[randomInt(list.length)])
  : shuffle(list).slice(0, howMany);
return {
  mode: 'pick',
  count: howMany,
  replacement: withReplacement,
  poolSize: list.length,
  picked,
};
```

</details>

</div>
</div>

</div>

## Sensitive data { #sensitive-data }

Find personal data and credential patterns in text, and mask personal data before the text goes anywhere else.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="piiDetect" data-tool-id="piiDetect" data-tool-title="piiDetect" markdown>
<div class="tcg-name"><span class="tcg-name__text">piiDetect</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-account-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Scans text for personally identifiable information patterns (email, US SSN, US phone, credit card, IPv4). Returns an array of {type, masked, index}.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to scan |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Scans text for common PII patterns and returns each finding with its
 * masked value + character offset.
 *
 * Detected:
 *   email           (RFC-shaped, very permissive)
 *   us-phone        ((+1)? AAA-PPP-NNNN with delimiters)
 *   us-ssn          (AAA-GG-SSSS, valid area/group/serial blocks)
 *   ipv4            (0-255.0-255.0-255.0-255)
 *   credit-card     (13-19 digits + Luhn checksum)
 *
 * Each finding's value is masked so the raw PII never leaves the tool.
 * Pure ES2024.
 */

if (text == null || text === '') return [];
const s = String(text);

function luhn(num) {
  // Standard mod-10 check used by all major card brands.
  let sum = 0,
    even = false;
  for (let i = num.length - 1; i >= 0; i--) {
    let d = num.charCodeAt(i) - 48;
    if (d < 0 || d > 9) return false;
    if (even) {
      d *= 2;
      if (d > 9) d -= 9;
    }
    sum += d;
    even = !even;
  }
  return sum > 0 && sum % 10 === 0;
}

const mask = (v) =>
  v.length <= 6
    ? '*'.repeat(v.length)
    : v.slice(0, 2) + '*'.repeat(v.length - 4) + v.slice(-2);

const patterns = [
  { type: 'email', re: /\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b/g },
  {
    type: 'us-phone',
    re: /\b(?:\+?1[-. ]?)?\(?[2-9]\d{2}\)?[-. ]?\d{3}[-. ]?\d{4}\b/g,
  },
  {
    type: 'us-ssn',
    re: /\b(?!000|666|9\d{2})\d{3}[- ](?!00)\d{2}[- ](?!0000)\d{4}\b/g,
  },
  {
    type: 'ipv4',
    re: /\b(?:25[0-5]|2[0-4]\d|1?\d{1,2})(?:\.(?:25[0-5]|2[0-4]\d|1?\d{1,2})){3}\b/g,
  },
];

const out = [];
for (const { type, re } of patterns) {
  for (const m of s.matchAll(re)) {
    out.push({ type, masked: mask(m[0]), index: m.index });
  }
}

// Credit card detection - extract digit groups then validate Luhn.
const ccRe = /\b(?:\d[ -]?){13,19}\b/g;
for (const m of s.matchAll(ccRe)) {
  const digits = m[0].replace(/[ -]/g, '');
  if (digits.length >= 13 && digits.length <= 19 && luhn(digits)) {
    out.push({ type: 'credit-card', masked: mask(digits), index: m.index });
  }
}

out.sort((x, y) => x.index - y.index);
return out;
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="redactPii" data-tool-id="redactPii" data-tool-title="redactPii" markdown>
<div class="tcg-name"><span class="tcg-name__text">redactPii</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-incognito:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Masks personal data in text and returns the redacted text with counts by type: email addresses, phone numbers (international, Korean and North American formats), payment card numbers (13-19 digits passing Luhn), IPv4 addresses and Korean resident registration numbers.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text` · `types` · `mask`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

`mask` 'label' replaces each match with a tag such as [EMAIL]; 'partial' keeps a hint (j\*\*\*@example.com, \*\*\*-\*\*\*\*-5678, 900101-1\*\*\*\*\*\*). Pattern-based, so it can miss unusual formats and flag look-alike numbers; review before sharing sensitive text. Findings report positions only, never the original values. Returns: { redacted, counts: { email, krRrn, creditCard, ipv4, phone }, total, findings: [{ type, start, end }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to redact |
| `types` | `ARRAY` |  | Subset of types to redact: email, phone, creditCard, ipv4, krRrn (default all) |
| `mask` | `STRING` |  | 'label' (default) or 'partial' |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const DETECTORS = [
  {
    type: 'email',
    label: '[EMAIL]',
    pattern:
      /[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}/g,
    partial: (match) => match[0] + '***' + match.slice(match.indexOf('@')),
  },
  {
    type: 'krRrn',
    label: '[KR_RRN]',
    pattern:
      /(?<!\d)\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01])-?[1-8]\d{6}(?!\d)/g,
    partial: (match) => match.slice(0, match.length - 6) + '******',
  },
  {
    type: 'creditCard',
    label: '[CREDIT_CARD]',
    pattern: /(?<!\d)(?:\d[ -]?){12,18}\d(?!\d)/g,
    narrow: (match) => luhnSpan(match),
    partial: (match) => keepLastDigits(match, 4),
  },
  {
    type: 'ipv4',
    label: '[IPV4]',
    pattern:
      /(?<![\d.])(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(?:\.(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}(?!\.?\d)/g,
    partial: (match) => match.split('.').slice(0, 2).join('.') + '.*.*',
  },
  {
    type: 'phone',
    label: '[PHONE]',
    pattern: new RegExp(
      [
        String.raw`\+\d{1,3}[-.\s]?\(?\d{1,4}\)?(?:[-.\s]?\d{2,4}){2,3}`,
        String.raw`(?<!\d)01[016789][-.\s]?\d{3,4}[-.\s]?\d{4}(?!\d)`,
        String.raw`(?<!\d)0(?:2|[3-6][1-5])[-.\s]?\d{3,4}[-.\s]?\d{4}(?!\d)`,
        String.raw`(?<![\d-])\(?[2-9]\d{2}\)?[-.\s]?\d{3}[-.\s]\d{4}(?!\d)`,
      ].join('|'),
      'g'
    ),
    accept: (match) => match.replace(/\D/g, '').length >= 9,
    partial: (match) => keepLastDigits(match, 4),
  },
];

function luhn(digits) {
  if (digits.length < 13 || digits.length > 19) return false;
  let sum = 0;
  for (let index = 0; index < digits.length; index++) {
    let digit = Number(digits[digits.length - 1 - index]);
    if (index % 2 === 1) {
      digit *= 2;
      if (digit > 9) digit -= 9;
    }
    sum += digit;
  }
  return sum % 10 === 0;
}

function luhnSpan(candidate) {
  const isDigit = (index) =>
    index >= 0 && index < candidate.length && /\d/.test(candidate[index]);
  const starts = [];
  const ends = [];
  for (let index = 0; index < candidate.length; index++) {
    if (!isDigit(index)) continue;
    if (!isDigit(index - 1)) starts.push(index);
    if (!isDigit(index + 1)) ends.push(index + 1);
  }
  let longest = null;
  for (const start of starts) {
    for (const end of ends) {
      if (
        end <= start ||
        (longest && end - start <= longest.end - longest.start)
      )
        continue;
      if (luhn(candidate.slice(start, end).replace(/\D/g, '')))
        longest = { start, end };
    }
  }
  return longest;
}

function keepLastDigits(text, keep) {
  let seen = 0;
  const total = text.replace(/\D/g, '').length;
  return text.replace(/\d/g, (digit) => (++seen > total - keep ? digit : '*'));
}

if (text == null) throw new Error('text is required');
const source = String(text);
if (source.length > 1_000_000)
  throw new Error('text is limited to 1,000,000 characters');
const style = mask == null || mask === '' ? 'label' : String(mask);
if (style !== 'label' && style !== 'partial')
  throw new Error("mask must be 'label' or 'partial'");

let wanted = DETECTORS.map((detector) => detector.type);
if (types != null && types !== '') {
  const requested =
    typeof types === 'string'
      ? types.split(',').map((item) => item.trim())
      : Array.from(types, String);
  const unknown = requested.filter((type) => !wanted.includes(type));
  if (unknown.length)
    throw new Error(
      `unknown types: ${unknown.join(', ')} (allowed: ${wanted.join(', ')})`
    );
  if (requested.length) wanted = requested;
}

const claimed = [];
const overlaps = (start, end) =>
  claimed.some((span) => start < span.end && end > span.start);
for (const detector of DETECTORS) {
  if (!wanted.includes(detector.type)) continue;
  for (const found of source.matchAll(detector.pattern)) {
    const within = detector.narrow
      ? detector.narrow(found[0])
      : { start: 0, end: found[0].length };
    if (within == null) continue;
    const value = found[0].slice(within.start, within.end);
    const start = found.index + within.start;
    const end = found.index + within.end;
    if (detector.accept && !detector.accept(value)) continue;
    if (overlaps(start, end)) continue;
    claimed.push({ start, end, detector, value });
  }
}
claimed.sort((left, right) => left.start - right.start);

let redacted = '';
let cursor = 0;
const counts = Object.fromEntries(wanted.map((type) => [type, 0]));
for (const span of claimed) {
  redacted += source.slice(cursor, span.start);
  redacted +=
    style === 'label' ? span.detector.label : span.detector.partial(span.value);
  cursor = span.end;
  counts[span.detector.type]++;
}
redacted += source.slice(cursor);

return {
  redacted,
  counts,
  total: claimed.length,
  findings: claimed.map((span) => ({
    type: span.detector.type,
    start: span.start,
    end: span.end,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="secretPatternDetect" data-tool-id="secretPatternDetect" data-tool-title="secretPatternDetect" markdown>
<div class="tcg-name"><span class="tcg-name__text">secretPatternDetect</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-key-alert-outline:</div>
<div class="tcg-type">security · util <span class="risk risk-l0">L0</span></div>
<div class="tcg-body" markdown>
Scans text for well-known secret patterns (AWS keys, GitHub tokens, Slack tokens, OpenAI keys, Stripe keys, private keys). Returns an array of {type, masked, index}.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `text`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `text` | `STRING` | ✓ | Text to scan |

**Sandbox** - Runs at the sandbox **L0** baseline (Safest) - pure compute: no network, no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Scans text for high-confidence secret patterns and returns each finding
 * with its masked value + character offset.
 *
 * Detected formats:
 *   AWS access key id          (AKIA...)
 *   GitHub PAT / OAuth / app   (ghp_, gho_, ghu_, ghs_, ghr_)
 *   Slack token                (xox[abprs]-...)
 *   OpenAI API key             (sk-...)
 *   Stripe key                 (sk_/pk_/rk_test|live_...)
 *   PEM private key block      (-----BEGIN ... PRIVATE KEY-----)
 *   JWT compact form           (eyJ...eyJ.......)
 *
 * Each finding is masked to `XXXX****XXXX` form so the secret never leaks
 * into the result. Pure ES2024.
 */

if (text == null || text === '') return [];
const s = String(text);

const patterns = [
  { type: 'aws-access-key-id', re: /\bAKIA[0-9A-Z]{16}\b/g },
  { type: 'github-token', re: /\b(ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{36,}\b/g },
  { type: 'slack-token', re: /\bxox[abprs]-[A-Za-z0-9-]{10,}\b/g },
  { type: 'openai-api-key', re: /\bsk-(proj-)?[A-Za-z0-9_-]{20,}\b/g },
  { type: 'stripe-key', re: /\b(sk|pk|rk)_(test|live)_[A-Za-z0-9]{16,}\b/g },
  {
    type: 'private-key-block',
    re: /-----BEGIN (RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----/g,
  },
  {
    type: 'jwt',
    re: /\beyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b/g,
  },
];

const mask = (v) =>
  v.length <= 8
    ? '*'.repeat(v.length)
    : v.slice(0, 4) + '*'.repeat(v.length - 8) + v.slice(-4);

const out = [];
for (const { type, re } of patterns) {
  for (const m of s.matchAll(re)) {
    out.push({ type, masked: mask(m[0]), index: m.index });
  }
}
out.sort((x, y) => x.index - y.index);
return out;
```

</details>

</div>
</div>

</div>

## Composition patterns { #composition-patterns }

- **Scrub before sending** - `piiDetect(text)` + `secretPatternDetect(text)` over a transcript, then `redactPii(text)` to mask personal data, and stop (or ask the user) if `secretPatternDetect` found a secret, before the text is passed to `sendSlackMessage` or any other outbound tool.
- **Sign and verify** - `jwtSign(claims, key, algorithm)` issues a token, `jwtVerify(token, secret)` checks it, and `jwtDecode(token)` shows the header and claims without trusting them.
- **New account** - `passwordGenerate(length)` → `passwordStrength(password)` → `passwordHash(password, algorithm='argon2id')` for storage, and `checkPasswordBreached(password)` for a user-chosen one.
- **Webhook signature** - `hmac(secret, text, algorithm='SHA-256')` → compare with the signature header the sender attached.

## Keys & secrets

**None.** Secrets you hash or sign with are tool arguments, not configuration. Keep them out of shared chats: tool arguments are visible in the chat's tool-call trace and, by default, in the traces that Observability records.

→ [Tool Studio: Built-in JavaScript Helpers](../tool-studio/index.md#built-in-javascript-helpers) - `crypto.subtle` and the `safety.crypto` helpers.
