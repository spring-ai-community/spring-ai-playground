title: Developer
description: Default Tools - Developer reference. 28 tools - package vulnerabilities and versions, CVEs, end-of-life dates, Docker tags, GitHub repositories, issues, releases, commits, pull requests and advisories, Stack Overflow and Hacker News, DNS, RDAP, security headers, robots.txt, sitemaps and Wayback snapshots.

# Default Tools - Developer

The 28 tools on this page answer the questions that come up while maintaining software: is this package version vulnerable, what versions exist, when does a runtime reach end of life, which Docker tags exist, what is happening in a GitHub repository, what did people say about this error, and how is this domain or site set up. They carry the `WEB` category in Tool Studio and need no key.

## Risk and approval { #risk-and-approval }

All 28 rank **L3**. Of these, 24 call only the provider hosts they declare (OSV, deps.dev, the package registries, NVD, endoflife.date, Docker Hub, GitHub, Stack Exchange, Hacker News, DNS over HTTPS, the Wayback Machine), so every request is checked against that host allowlist. Four use `strict` egress because the host is not known in advance, and their requests go through [the SSRF four-layer guard](../tool-studio/index.md#ssrf-four-layer-guard):

- `scanSecurityHeaders`, `readSitemap` and `checkRobotsTxt` fetch whatever site the model names, so they ask for [human-in-the-loop approval](../human-in-the-loop.md) (chip `L3 → L2`).
- `whoisLookup` needs no approval: it accepts only a domain, an IP address or an AS number, and the registry it queries comes from the IANA bootstrap files, not from the caller.

## Packages and vulnerabilities { #packages-and-vulnerabilities }

Known advisories for a package version, package metadata and versions on npm, PyPI, Maven Central, crates.io, Go, NuGet and RubyGems, CVE details, end-of-life dates and Docker Hub tags.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="checkPackageVulns" data-tool-id="checkPackageVulns" data-tool-title="checkPackageVulns" markdown>
<div class="tcg-name"><span class="tcg-name__text">checkPackageVulns</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-bug-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Checks open source packages for known vulnerabilities in the OSV database (api.osv.dev, no key, no published rate limit).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `version` · `packages`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Single mode queries one package (ecosystem + name, optional version) and returns full summaries; batch mode takes `packages` (up to 100) and returns only vulnerability ids per package. Omitting the version lists vulnerabilities in any version.

Returns (single): { mode, ecosystem, name, version, count, vulns: [{ id, summary, aliases, severity, cvss, published, modified, fixedVersions, url }], nextPageToken }. Returns (batch): { mode, vulnerablePackages, results: [{ ecosystem, name, version, vulnerabilityIds, hasMore }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ecosystem` | `STRING` |  | OSV ecosystem name, case-sensitive: npm, PyPI, Maven, Go, crates.io, NuGet, RubyGems, Packagist, Pub, Hex, Hackage, CRAN, SwiftURL, GitHub Actions, ConanCenter, Bioconductor. Ignored when packages is given. |
| `name` | `STRING` |  | Package name as the ecosystem spells it, e.g. 'lodash', 'jinja2' or 'org.apache.logging.log4j:log4j-core' |
| `version` | `STRING` |  | Exact version to check, e.g. '4.17.15'. Omit to list vulnerabilities affecting any version. |
| `packages` | `ARRAY` |  | Batch mode: array of { ecosystem, name, version } objects (1-100). When set, ecosystem/name/version are ignored. |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.osv.dev`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const ECOSYSTEMS = [
  'npm',
  'PyPI',
  'Maven',
  'Go',
  'crates.io',
  'NuGet',
  'RubyGems',
  'Packagist',
  'Pub',
  'Hex',
  'Hackage',
  'CRAN',
  'SwiftURL',
  'GitHub Actions',
  'ConanCenter',
  'Bioconductor',
];

const requireEcosystem = (value, label) => {
  if (!ECOSYSTEMS.includes(value)) {
    throw new Error(
      label + ' must be one of (case-sensitive): ' + ECOSYSTEMS.join(', ')
    );
  }
  return value;
};

const requireText = (value, label) => {
  if (value == null || String(value).trim() === '')
    throw new Error(label + ' is required');
  return String(value).trim();
};

const failure = (resp) => ({
  success: false,
  status: resp.status,
  message: String(resp.text()).slice(0, 500),
});

const fixedVersionsFor = (vuln, packageName) => {
  const fixed = new Set();
  for (const affected of vuln.affected || []) {
    const affectedName = affected.package && affected.package.name;
    if (
      affectedName &&
      affectedName.toLowerCase() !== packageName.toLowerCase()
    )
      continue;
    for (const range of affected.ranges || []) {
      for (const event of range.events || []) {
        if (event.fixed) fixed.add(event.fixed);
      }
    }
  }
  return [...fixed];
};

const summarize = (vuln, packageName) => ({
  id: vuln.id,
  summary: vuln.summary || null,
  aliases: vuln.aliases || [],
  severity: (vuln.database_specific && vuln.database_specific.severity) || null,
  cvss:
    vuln.severity && vuln.severity.length > 0 ? vuln.severity[0].score : null,
  published: vuln.published || null,
  modified: vuln.modified || null,
  fixedVersions: fixedVersionsFor(vuln, packageName),
  url: 'https://osv.dev/vulnerability/' + vuln.id,
});

const headers = {
  'Content-Type': 'application/json',
  Accept: 'application/json',
};

const packageList = packages == null ? [] : Array.from(packages);
if (packageList.length > 0) {
  if (packageList.length > 100)
    throw new Error('packages accepts at most 100 entries');
  const queries = packageList.map((entry, index) => {
    if (entry == null || typeof entry !== 'object')
      throw new Error('packages[' + index + '] must be an object');
    const query = {
      package: {
        ecosystem: requireEcosystem(
          entry.ecosystem,
          'packages[' + index + '].ecosystem'
        ),
        name: requireText(entry.name, 'packages[' + index + '].name'),
      },
    };
    if (entry.version != null && String(entry.version).trim() !== '')
      query.version = String(entry.version).trim();
    return query;
  });
  const resp = await fetch('https://api.osv.dev/v1/querybatch', {
    method: 'POST',
    headers,
    body: JSON.stringify({ queries }),
    maxLength: 10_000_000,
  });
  if (!resp.ok) return failure(resp);
  const data = JSON.parse(resp.text());
  const results = (data.results || []).map((result, index) => ({
    ecosystem: queries[index].package.ecosystem,
    name: queries[index].package.name,
    version: queries[index].version || null,
    vulnerabilityIds: (result.vulns || []).map((vuln) => vuln.id),
    hasMore: Boolean(result.next_page_token),
  }));
  return {
    mode: 'batch',
    vulnerablePackages: results.filter(
      (result) => result.vulnerabilityIds.length > 0
    ).length,
    results,
  };
}

const packageName = requireText(name, 'name');
const query = {
  package: {
    ecosystem: requireEcosystem(ecosystem, 'ecosystem'),
    name: packageName,
  },
};
if (version != null && String(version).trim() !== '')
  query.version = String(version).trim();

const resp = await fetch('https://api.osv.dev/v1/query', {
  method: 'POST',
  headers,
  body: JSON.stringify(query),
  maxLength: 10_000_000,
});
if (!resp.ok) return failure(resp);
const data = JSON.parse(resp.text());
const vulns = (data.vulns || []).map((vuln) => summarize(vuln, packageName));
return {
  mode: 'single',
  ecosystem: query.package.ecosystem,
  name: packageName,
  version: query.version || null,
  count: vulns.length,
  vulns,
  nextPageToken: data.next_page_token || null,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getPackageInfo" data-tool-id="getPackageInfo" data-tool-title="getPackageInfo" markdown>
<div class="tcg-name"><span class="tcg-name__text">getPackageInfo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-package-variant:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up an open source package version on deps.dev (api.deps.dev, no key, subject to the Google APIs Terms of Service): licenses, security advisories, deprecation, links and recent versions.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `version`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Without a version it describes the registry's default (usually latest) version.

Returns: { ecosystem, name, version, publishedAt, isDefault, isDeprecated, deprecatedReason, licenses, advisories: [{ id, url }], links: { HOMEPAGE, SOURCE\_REPO, ... }, relatedProjects, versionCount, defaultVersion, recentVersions: [{ version, publishedAt }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ecosystem` | `STRING` | ✓ | npm \| pypi \| maven \| cargo \| go \| nuget \| rubygems |
| `name` | `STRING` | ✓ | Package name, e.g. 'react', 'requests', 'org.springframework:spring-core' (Maven uses groupId:artifactId), 'github.com/gin-gonic/gin' |
| `version` | `STRING` |  | Exact version. Omit for the default version. |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.deps.dev`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const SYSTEMS = {
  npm: 'NPM',
  pypi: 'PYPI',
  maven: 'MAVEN',
  cargo: 'CARGO',
  go: 'GO',
  nuget: 'NUGET',
  rubygems: 'RUBYGEMS',
};

if (!Object.hasOwn(SYSTEMS, ecosystem ?? '')) {
  throw new Error(
    'ecosystem must be one of: ' + Object.keys(SYSTEMS).join(', ')
  );
}
if (name == null || String(name).trim() === '')
  throw new Error('name is required');

const canonicalName = (system, raw) => {
  const trimmed = String(raw).trim();
  if (system === 'pypi') return trimmed.toLowerCase().replace(/[-_.]+/g, '-');
  if (system === 'nuget') return trimmed.toLowerCase();
  return trimmed;
};

const system = SYSTEMS[ecosystem];
const packageName = canonicalName(ecosystem, name);
const base =
  'https://api.deps.dev/v3/systems/' +
  system +
  '/packages/' +
  encodeURIComponent(packageName);
const headers = { Accept: 'application/json' };
const failure = (resp) => ({
  success: false,
  status: resp.status,
  message: String(resp.text()).slice(0, 500),
});

const packageResp = await fetch(base, { headers, maxLength: 10_000_000 });
if (!packageResp.ok) return failure(packageResp);
const packageData = JSON.parse(packageResp.text());

const versions = (packageData.versions || [])
  .map((entry) => ({
    version: entry.versionKey.version,
    publishedAt: entry.publishedAt || null,
    isDefault: Boolean(entry.isDefault),
  }))
  .sort((left, right) =>
    String(right.publishedAt ?? '').localeCompare(
      String(left.publishedAt ?? '')
    )
  );
const defaultEntry =
  versions.find((entry) => entry.isDefault) || versions[0] || null;

const requested =
  version == null || String(version).trim() === ''
    ? null
    : String(version).trim();
const selected = requested ?? (defaultEntry && defaultEntry.version);
if (selected == null)
  return {
    success: false,
    status: 404,
    message: 'package has no published versions',
  };

const versionResp = await fetch(
  base + '/versions/' + encodeURIComponent(selected),
  { headers, maxLength: 5_000_000 }
);
if (!versionResp.ok) return failure(versionResp);
const detail = JSON.parse(versionResp.text());

const links = {};
for (const link of detail.links || []) links[link.label] = link.url;

return {
  ecosystem,
  name: packageName,
  version: selected,
  publishedAt: detail.publishedAt || null,
  isDefault: Boolean(detail.isDefault),
  isDeprecated: Boolean(detail.isDeprecated),
  deprecatedReason: detail.deprecatedReason || null,
  licenses: detail.licenses || [],
  advisories: (detail.advisoryKeys || []).map((key) => ({
    id: key.id,
    url: 'https://osv.dev/vulnerability/' + key.id,
  })),
  links,
  relatedProjects: [
    ...new Set(
      (detail.relatedProjects || []).map((project) => project.projectKey.id)
    ),
  ],
  versionCount: versions.length,
  defaultVersion: defaultEntry && defaultEntry.version,
  recentVersions: versions.slice(0, 10).map((entry) => ({
    version: entry.version,
    publishedAt: entry.publishedAt,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getPackageVersions" data-tool-id="getPackageVersions" data-tool-title="getPackageVersions" markdown>
<div class="tcg-name"><span class="tcg-name__text">getPackageVersions</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-tag-multiple-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the published versions of a package straight from its registry: npm (registry.npmjs.org), PyPI (pypi.org), Maven Central (repo1.maven.org), crates.io, Go module proxy (proxy.golang.org), NuGet (api.nuget.org) or RubyGems (rubygems.org).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ecosystem` · `name` · `limit` · `stableOnly`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key. Versions are sorted newest first by version number; publish dates are included where the registry provides them (PyPI, crates.io, RubyGems). Very large npm packages can exceed the 10 MB response limit.

Returns: { ecosystem, name, latest, versionCount, versions: [{ version, publishedAt, prerelease, yanked? }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ecosystem` | `STRING` | ✓ | npm \| pypi \| maven \| cargo \| go \| nuget \| rubygems |
| `name` | `STRING` | ✓ | Package name; Maven uses 'groupId:artifactId', Go uses the module path such as 'github.com/gin-gonic/gin' |
| `limit` | `INTEGER` |  | Maximum versions to return (1-200, default 20) |
| `stableOnly` | `BOOLEAN` |  | true to drop pre-release versions (alpha, beta, rc, milestones) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `registry.npmjs.org`, `pypi.org`, `repo1.maven.org`, `crates.io`, `proxy.golang.org`, `api.nuget.org`, `rubygems.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const ECOSYSTEMS = ['npm', 'pypi', 'maven', 'cargo', 'go', 'nuget', 'rubygems'];
const USER_AGENT =
  'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)';

if (!ECOSYSTEMS.includes(ecosystem ?? ''))
  throw new Error('ecosystem must be one of: ' + ECOSYSTEMS.join(', '));
if (name == null || String(name).trim() === '')
  throw new Error('name is required');
const packageName = String(name).trim();
const max = limit == null ? 20 : Number(limit);
if (!Number.isInteger(max) || max < 1 || max > 200)
  throw new Error('limit must be an integer between 1 and 200');

const RELEASE_SUFFIX = /^[.-]?(release|final|ga)$/i;
const splitVersion = (text) => {
  const match = /^v?(\d+(?:\.\d+)*)(.*)$/.exec(text);
  if (!match) return { core: [], rest: text };
  return { core: match[1].split('.').map(Number), rest: match[2] };
};
const QUALIFIER_ECOSYSTEMS = ['maven', 'pypi'];
const PRERELEASE_QUALIFIER =
  /(^|[._-])(alpha|beta|milestone|snapshot|preview|pre|rc|cr|ea|dev|a|b|c|m)[._-]?\d*($|[._+-])/i;
const isPrerelease = (text) => {
  const rest = splitVersion(text).rest;
  if (rest === '' || rest.startsWith('+')) return false;
  if (QUALIFIER_ECOSYSTEMS.includes(ecosystem))
    return PRERELEASE_QUALIFIER.test(rest);
  return !RELEASE_SUFFIX.test(rest);
};
const compareVersions = (left, right) => {
  const leftParts = splitVersion(left);
  const rightParts = splitVersion(right);
  for (
    let i = 0;
    i < Math.max(leftParts.core.length, rightParts.core.length);
    i++
  ) {
    const diff = (leftParts.core[i] ?? 0) - (rightParts.core[i] ?? 0);
    if (diff !== 0) return diff;
  }
  const leftRelease = !isPrerelease(left);
  const rightRelease = !isPrerelease(right);
  if (leftRelease !== rightRelease) return leftRelease ? 1 : -1;
  return leftParts.rest.localeCompare(rightParts.rest, 'en', { numeric: true });
};

const get = async (url, accept) =>
  fetch(url, {
    headers: { Accept: accept ?? 'application/json', 'User-Agent': USER_AGENT },
    maxLength: 10_000_000,
  });
const failure = (resp) => ({
  success: false,
  status: resp.status,
  message: String(resp.text()).slice(0, 500),
});
const entry = (version, publishedAt, extra) => ({
  version,
  publishedAt: publishedAt ?? null,
  prerelease: isPrerelease(version),
  ...extra,
});

let registryLatest = null;
let entries = [];

if (ecosystem === 'npm') {
  const path = packageName.startsWith('@')
    ? '@' + encodeURIComponent(packageName.slice(1))
    : encodeURIComponent(packageName);
  const resp = await get(
    'https://registry.npmjs.org/' + path,
    'application/vnd.npm.install-v1+json'
  );
  if (!resp.ok) return failure(resp);
  const data = JSON.parse(resp.text());
  registryLatest = (data['dist-tags'] && data['dist-tags'].latest) || null;
  entries = Object.keys(data.versions || {}).map((version) =>
    entry(version, null, {})
  );
} else if (ecosystem === 'pypi') {
  const resp = await get(
    'https://pypi.org/pypi/' + encodeURIComponent(packageName) + '/json'
  );
  if (!resp.ok) return failure(resp);
  const data = JSON.parse(resp.text());
  registryLatest = (data.info && data.info.version) || null;
  entries = Object.entries(data.releases || {}).map(([version, files]) =>
    entry(version, files.length > 0 ? files[0].upload_time_iso_8601 : null, {
      yanked: files.length > 0 && files.every((file) => file.yanked),
    })
  );
} else if (ecosystem === 'maven') {
  const parts = packageName.split(':');
  if (
    parts.length !== 2 ||
    parts.some((part) => !/^[A-Za-z0-9_.-]+$/.test(part))
  ) {
    throw new Error("maven name must be 'groupId:artifactId'");
  }
  const resp = await get(
    'https://repo1.maven.org/maven2/' +
      parts[0].split('.').join('/') +
      '/' +
      parts[1] +
      '/maven-metadata.xml',
    'application/xml'
  );
  if (!resp.ok) return failure(resp);
  const root = safety.parser.xml(resp.text());
  const child = (node, tag) =>
    (node
      ? [...(node.children || [])].find((item) => item.tag === tag)
      : null) || null;
  const versioning = child(root, 'versioning');
  const release = child(versioning, 'release') || child(versioning, 'latest');
  registryLatest = release ? release.text : null;
  const list = child(versioning, 'versions');
  entries = [...((list && list.children) || [])]
    .filter((item) => item.tag === 'version')
    .map((item) => entry(item.text, null, {}));
} else if (ecosystem === 'cargo') {
  const resp = await get(
    'https://crates.io/api/v1/crates/' + encodeURIComponent(packageName)
  );
  if (!resp.ok) return failure(resp);
  const data = JSON.parse(resp.text());
  registryLatest =
    (data.crate && (data.crate.max_stable_version || data.crate.max_version)) ||
    null;
  entries = (data.versions || []).map((item) =>
    entry(item.num, item.created_at, { yanked: Boolean(item.yanked) })
  );
} else if (ecosystem === 'go') {
  const escaped = packageName.replace(
    /[A-Z]/g,
    (letter) => '!' + letter.toLowerCase()
  );
  const resp = await get(
    'https://proxy.golang.org/' +
      escaped.split('/').map(encodeURIComponent).join('/') +
      '/@v/list',
    'text/plain'
  );
  if (!resp.ok) return failure(resp);
  entries = String(resp.text())
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean)
    .map((version) => entry(version, null, {}));
} else if (ecosystem === 'nuget') {
  const resp = await get(
    'https://api.nuget.org/v3-flatcontainer/' +
      encodeURIComponent(packageName.toLowerCase()) +
      '/index.json'
  );
  if (!resp.ok) return failure(resp);
  entries = (JSON.parse(resp.text()).versions || []).map((version) =>
    entry(version, null, {})
  );
} else {
  const resp = await get(
    'https://rubygems.org/api/v1/versions/' +
      encodeURIComponent(packageName) +
      '.json'
  );
  if (!resp.ok) return failure(resp);
  entries = JSON.parse(resp.text()).map((item) => ({
    version: item.number,
    publishedAt: item.created_at ?? null,
    prerelease: Boolean(item.prerelease),
  }));
}

entries.sort((left, right) => compareVersions(right.version, left.version));
const computedLatest =
  (entries.find((item) => !item.prerelease && !item.yanked) || entries[0] || {})
    .version ?? null;
const filtered =
  stableOnly === true ? entries.filter((item) => !item.prerelease) : entries;

return {
  ecosystem,
  name: packageName,
  latest: registryLatest ?? computedLatest,
  versionCount: entries.length,
  versions: filtered.slice(0, max),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getCve" data-tool-id="getCve" data-tool-title="getCve" markdown>
<div class="tcg-name"><span class="tcg-name__text">getCve</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-bug-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches CVE records from the NIST National Vulnerability Database (CVE API 2.0, services.nvd.nist.gov). Look up one CVE by id or search descriptions by keyword.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `cveId` · `keyword` · `exactMatch` · `resultsPerPage` · `startIndex`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

No key: NVD allows about 5 requests per 30 seconds without one.

Returns: { totalResults, startIndex, resultsPerPage, cves: [{ id, published, lastModified, status, description, cvssV40, cvssV31 (each { score, severity, vector } or null), cwes, knownExploited: { dateAdded, dueDate, name } or null, references, url }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `cveId` | `STRING` |  | CVE id such as 'CVE-2021-44228'. Provide this or keyword. |
| `keyword` | `STRING` |  | Words to search in CVE descriptions, e.g. 'log4j jndi'. Provide this or cveId. |
| `exactMatch` | `BOOLEAN` |  | With keyword: true to match the keyword phrase exactly |
| `resultsPerPage` | `INTEGER` |  | Keyword search page size (1-50, default 10) |
| `startIndex` | `INTEGER` |  | Keyword search offset (default 0) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `services.nvd.nist.gov`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const hasId = cveId != null && String(cveId).trim() !== '';
const hasKeyword = keyword != null && String(keyword).trim() !== '';
if (hasId === hasKeyword)
  throw new Error('provide exactly one of cveId or keyword');

const perPage = resultsPerPage == null ? 10 : Number(resultsPerPage);
if (!Number.isInteger(perPage) || perPage < 1 || perPage > 50)
  throw new Error('resultsPerPage must be an integer between 1 and 50');
const offset = startIndex == null ? 0 : Number(startIndex);
if (!Number.isInteger(offset) || offset < 0)
  throw new Error('startIndex must be a non-negative integer');

let query;
if (hasId) {
  const id = String(cveId).trim().toUpperCase();
  if (!/^CVE-\d{4}-\d{4,}$/.test(id))
    throw new Error("cveId must look like 'CVE-2021-44228'");
  query = 'cveId=' + encodeURIComponent(id);
} else {
  query =
    'keywordSearch=' +
    encodeURIComponent(String(keyword).trim()) +
    (exactMatch === true ? '&keywordExactMatch' : '') +
    '&resultsPerPage=' +
    perPage +
    '&startIndex=' +
    offset;
}

const resp = await fetch(
  'https://services.nvd.nist.gov/rest/json/cves/2.0?' + query,
  {
    headers: {
      Accept: 'application/json',
      'User-Agent':
        'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
    },
    maxLength: 10_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };
const data = JSON.parse(resp.text());

const pickMetric = (list) => {
  if (!list || list.length === 0) return null;
  const chosen = list.find((metric) => metric.type === 'Primary') || list[0];
  const cvss = chosen.cvssData || {};
  return {
    score: cvss.baseScore ?? null,
    severity: cvss.baseSeverity ?? chosen.baseSeverity ?? null,
    vector: cvss.vectorString ?? null,
  };
};

const cves = (data.vulnerabilities || []).map((item) => {
  const cve = item.cve || {};
  const metrics = cve.metrics || {};
  const english = (cve.descriptions || []).find((entry) => entry.lang === 'en');
  const cwes = new Set();
  for (const weakness of cve.weaknesses || []) {
    for (const entry of weakness.description || []) {
      if (/^CWE-\d+$/.test(entry.value)) cwes.add(entry.value);
    }
  }
  return {
    id: cve.id,
    published: cve.published || null,
    lastModified: cve.lastModified || null,
    status: cve.vulnStatus || null,
    description: english ? english.value : null,
    cvssV40: pickMetric(metrics.cvssMetricV40),
    cvssV31: pickMetric(metrics.cvssMetricV31),
    cwes: [...cwes],
    knownExploited: cve.cisaExploitAdd
      ? {
          dateAdded: cve.cisaExploitAdd,
          dueDate: cve.cisaActionDue || null,
          name: cve.cisaVulnerabilityName || null,
        }
      : null,
    references: (cve.references || [])
      .slice(0, 10)
      .map((reference) => reference.url),
    url: 'https://nvd.nist.gov/vuln/detail/' + cve.id,
  };
});

return {
  totalResults: data.totalResults ?? cves.length,
  startIndex: data.startIndex ?? offset,
  resultsPerPage: data.resultsPerPage ?? cves.length,
  cves,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getProductEol" data-tool-id="getProductEol" data-tool-title="getProductEol" markdown>
<div class="tcg-name"><span class="tcg-name__text">getProductEol</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-calendar-remove-outline:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Gets release cycles and end-of-life dates for a product (language, runtime, framework, OS, database) from endoflife.date (API v1, no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `product` · `release` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Pass a release cycle to get just that cycle.

Returns: { product, label, category, link, releasePolicy, releaseCount, maintainedCount, releases: [{ name, label, codename, releaseDate, isLts, isMaintained, isEol, eolFrom, isEoas, eoasFrom, latest, latestDate }] } or, with release, { product, release }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `product` | `STRING` | ✓ | endoflife.date product id, e.g. 'python', 'nodejs', 'spring-boot', 'postgresql', 'ubuntu' |
| `release` | `STRING` |  | Release cycle name, e.g. '3.12'. Omit to list all cycles. |
| `limit` | `INTEGER` |  | Maximum cycles to return, newest first (1-200, default 20) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `endoflife.date`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (
  product == null ||
  !/^[a-z0-9][a-z0-9._+-]*$/.test(String(product).trim())
) {
  throw new Error(
    "product must be an endoflife.date product id such as 'python', 'nodejs' or 'spring-boot'"
  );
}
const productId = String(product).trim();
const cycle =
  release == null || String(release).trim() === ''
    ? null
    : String(release).trim();
const max = limit == null ? 20 : Number(limit);
if (!Number.isInteger(max) || max < 1 || max > 200)
  throw new Error('limit must be an integer between 1 and 200');

const base =
  'https://endoflife.date/api/v1/products/' + encodeURIComponent(productId);
const url =
  cycle == null ? base : base + '/releases/' + encodeURIComponent(cycle);
const resp = await fetch(url, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };
const result = JSON.parse(resp.text()).result || {};

const toRelease = (entry) => ({
  name: entry.name,
  label: entry.label ?? entry.name,
  codename: entry.codename ?? null,
  releaseDate: entry.releaseDate ?? null,
  isLts: Boolean(entry.isLts),
  isMaintained: Boolean(entry.isMaintained),
  isEol: Boolean(entry.isEol),
  eolFrom: entry.eolFrom ?? null,
  isEoas: entry.isEoas ?? null,
  eoasFrom: entry.eoasFrom ?? null,
  latest: entry.latest ? entry.latest.name : null,
  latestDate: entry.latest ? (entry.latest.date ?? null) : null,
});

if (cycle != null) return { product: productId, release: toRelease(result) };

const releases = (result.releases || []).map(toRelease);
return {
  product: result.name ?? productId,
  label: result.label ?? productId,
  category: result.category ?? null,
  link:
    (result.links && result.links.html) ||
    'https://endoflife.date/' + productId,
  releasePolicy: (result.links && result.links.releasePolicy) || null,
  releaseCount: releases.length,
  maintainedCount: releases.filter((entry) => entry.isMaintained).length,
  releases: releases.slice(0, max),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="listImageTags" data-tool-id="listImageTags" data-tool-title="listImageTags" markdown>
<div class="tcg-name"><span class="tcg-name__text">listImageTags</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-docker:</div>
<div class="tcg-type">web · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists tags of a public Docker Hub image repository (hub.docker.com API v2), newest first. Official images such as 'nginx' map to the 'library' namespace.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `image` · `pageSize` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Anonymous requests are rate limited by Docker Hub.

Returns: { image, count, page, hasNext, tags: [{ name, lastUpdated, fullSize, digest, platforms }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `image` | `STRING` | ✓ | Docker Hub repository: 'nginx' or 'namespace/repository' such as 'bitnami/redis' (no tag, no registry host) |
| `pageSize` | `INTEGER` |  | Tags per page (1-100, default 25) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `hub.docker.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const NAME_PART = /^[a-z0-9]+(?:(?:[._]|__|-+)[a-z0-9]+)*$/;

if (image == null || String(image).trim() === '')
  throw new Error('image is required');
const parts = String(image).trim().split('/');
if (parts.length > 2 || parts.some((part) => !NAME_PART.test(part))) {
  throw new Error(
    "image must be a Docker Hub repository such as 'nginx' or 'bitnami/redis' (no registry host or tag)"
  );
}
const [namespace, repository] =
  parts.length === 1 ? ['library', parts[0]] : parts;

const size = pageSize == null ? 25 : Number(pageSize);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('pageSize must be an integer between 1 and 100');
const pageNumber = page == null ? 1 : Number(page);
if (!Number.isInteger(pageNumber) || pageNumber < 1)
  throw new Error('page must be a positive integer');

const url =
  'https://hub.docker.com/v2/namespaces/' +
  namespace +
  '/repositories/' +
  repository +
  '/tags?page=' +
  pageNumber +
  '&page_size=' +
  size;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/json',
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };
const data = JSON.parse(resp.text());

const platformOf = (item) =>
  [item.os, item.architecture, item.variant].filter(Boolean).join('/');
return {
  image: namespace + '/' + repository,
  count: data.count ?? null,
  page: pageNumber,
  hasNext: Boolean(data.next),
  tags: (data.results || []).map((tag) => ({
    name: tag.name,
    lastUpdated: tag.last_updated ?? null,
    fullSize: tag.full_size ?? null,
    digest: tag.digest ?? null,
    platforms: [...new Set((tag.images || []).map(platformOf).filter(Boolean))],
  })),
};
```

</details>

</div>
</div>

</div>

## GitHub { #github }

Repositories, users and contributors, issues and issue search, releases, file contents, commits, pull requests with their changed files, and security advisories.

<div class="tcg-grid" markdown>

<div class="tcg-card t-github tcg-card--clickable" id="getGithubRepo" data-tool-id="getGithubRepo" data-tool-title="getGithubRepo" markdown>
<div class="tcg-name"><span class="tcg-name__text">getGithubRepo</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches public metadata for a GitHub repository (no authentication needed; subject to GitHub's anonymous quota of 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { fullName, description, stars, forks, openIssues, language, license, defaultBranch, lastPush, topics, homepage, htmlUrl }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | GitHub user or org login (e.g. 'spring-projects') |
| `repo` | `STRING` | ✓ | Repository name (e.g. 'spring-ai') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches public metadata for a GitHub repository.
 *
 * No authentication needed; GitHub allows 60 requests per hour from
 * an anonymous client (rate-limit headers are returned in the response).
 *
 * On 404, returns { found: false, owner, repo } instead of throwing.
 */

const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo);

const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 1_000_000,
});

if (resp.status === 404) return { found: false, owner, repo };
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const data = resp.json();
return {
  fullName: data.full_name,
  description: data.description,
  stars: data.stargazers_count,
  forks: data.forks_count,
  openIssues: data.open_issues_count,
  language: data.language,
  license: data.license && data.license.spdx_id,
  defaultBranch: data.default_branch,
  lastPush: data.pushed_at,
  topics: data.topics || [],
  homepage: data.homepage,
  htmlUrl: data.html_url,
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="searchGithubRepos" data-tool-id="searchGithubRepos" data-tool-title="searchGithubRepos" markdown>
<div class="tcg-name"><span class="tcg-name__text">searchGithubRepos</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches public GitHub repositories by query (no auth, anonymous quota 10 requests per minute).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `sort` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `perPage` results: [{ fullName, description, stars, forks, language, htmlUrl, updatedAt }].

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | GitHub search query (e.g. 'spring-ai language:java') |
| `sort` | `STRING` |  | stars \| forks \| updated \| best-match (default) |
| `perPage` | `INTEGER` |  | Max results (1-30, default 5) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches public GitHub repositories.
 * Endpoint: GET https://api.github.com/search/repositories?q=...&sort=...&per_page=...
 *
 * Anonymous rate limit: 10 requests / minute / IP.
 */

if (query == null || query === '') throw new Error('query required');
const n =
  Number.isInteger(perPage) && perPage > 0 && perPage <= 30 ? perPage : 5;
const sortValid = sort === 'stars' || sort === 'forks' || sort === 'updated';
const sortQs = sortValid ? '&sort=' + sort + '&order=desc' : '';

const url =
  'https://api.github.com/search/repositories?q=' +
  encodeURIComponent(query) +
  '&per_page=' +
  n +
  sortQs;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const data = resp.json();
return (data.items || []).map((r) => ({
  fullName: r.full_name,
  description: r.description,
  stars: r.stargazers_count,
  forks: r.forks_count,
  language: r.language,
  htmlUrl: r.html_url,
  updatedAt: r.updated_at,
}));
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="getGithubUser" data-tool-id="getGithubUser" data-tool-title="getGithubUser" markdown>
<div class="tcg-name"><span class="tcg-name__text">getGithubUser</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches public profile information for a GitHub user or organization (no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `login`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { login, type, name, company, blog, location, bio, publicRepos, publicGists, followers, following, createdAt, htmlUrl, avatarUrl }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `login` | `STRING` | ✓ | GitHub user or org login |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches GitHub public user / organisation profile.
 * Endpoint: GET https://api.github.com/users/{login}
 */

if (login == null || login === '') throw new Error('login required');
const resp = await fetch(
  'https://api.github.com/users/' + encodeURIComponent(login),
  {
    headers: {
      Accept: 'application/vnd.github+json',
      'User-Agent': 'spring-ai-playground',
    },
    maxLength: 1_000_000,
  }
);
if (resp.status === 404) return { found: false, login };
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const d = resp.json();
return {
  login: d.login,
  type: d.type,
  name: d.name,
  company: d.company,
  blog: d.blog,
  location: d.location,
  bio: d.bio,
  publicRepos: d.public_repos,
  publicGists: d.public_gists,
  followers: d.followers,
  following: d.following,
  createdAt: d.created_at,
  htmlUrl: d.html_url,
  avatarUrl: d.avatar_url,
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubRepoContributors" data-tool-id="listGithubRepoContributors" data-tool-title="listGithubRepoContributors" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoContributors</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists top contributors to a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: [{ login, contributions, htmlUrl, avatarUrl }] sorted by commit count in descending order.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repo owner |
| `repo` | `STRING` | ✓ | Repo name |
| `perPage` | `INTEGER` |  | Max contributors (1-100, default 10) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Lists top contributors to a public GitHub repository.
 * Endpoint: GET https://api.github.com/repos/{owner}/{repo}/contributors
 */

if (owner == null || owner === '') throw new Error('owner required');
if (repo == null || repo === '') throw new Error('repo required');
const n =
  Number.isInteger(perPage) && perPage > 0 && perPage <= 100 ? perPage : 10;

const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo) +
  '/contributors?per_page=' +
  n;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 2_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return (resp.json() || []).map((c) => ({
  login: c.login,
  contributions: c.contributions,
  htmlUrl: c.html_url,
  avatarUrl: c.avatar_url,
}));
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubRepoIssues" data-tool-id="listGithubRepoIssues" data-tool-title="listGithubRepoIssues" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoIssues</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists issues on a public GitHub repository (no auth). Pull requests are left out. Anonymous quota 60 requests per hour.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `state` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `perPage` issues (fewer when the page also held pull requests), each as: { number, title, state, author, labels, commentCount, createdAt, updatedAt, htmlUrl }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repo owner |
| `repo` | `STRING` | ✓ | Repo name |
| `state` | `STRING` |  | open \| closed \| all |
| `perPage` | `INTEGER` |  | Max issues per page (1-100, default 10) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Lists issues on a public GitHub repository.
 * Endpoint: GET https://api.github.com/repos/{owner}/{repo}/issues
 *
 * Pull requests are filtered out client-side (the API includes them in /issues
 * by default and they're indistinguishable except for the `pull_request` key).
 */

if (owner == null || owner === '') throw new Error('owner required');
if (repo == null || repo === '') throw new Error('repo required');
const n =
  Number.isInteger(perPage) && perPage > 0 && perPage <= 100 ? perPage : 10;
const pg = Number.isInteger(page) && page > 0 ? page : 1;
const st = state === 'closed' || state === 'all' ? state : 'open';

const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo) +
  '/issues?state=' +
  st +
  '&per_page=' +
  n +
  '&page=' +
  pg;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const issues = resp.json();
return (issues || [])
  .filter((i) => !i.pull_request)
  .map((i) => ({
    number: i.number,
    title: i.title,
    state: i.state,
    author: i.user && i.user.login,
    labels: (i.labels || []).map((l) => (typeof l === 'string' ? l : l.name)),
    commentCount: i.comments,
    createdAt: i.created_at,
    updatedAt: i.updated_at,
    htmlUrl: i.html_url,
  }));
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="searchGithubIssues" data-tool-id="searchGithubIssues" data-tool-title="searchGithubIssues" markdown>
<div class="tcg-name"><span class="tcg-name__text">searchGithubIssues</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches issues and pull requests across public GitHub repositories (GET /search/issues, no auth). Supports GitHub search qualifiers in the query such as repo:, label:, state:, author:.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `type` · `sort` · `order` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Anonymous search is limited to 10 requests per minute.

Returns: { totalCount, incompleteResults, items: [{ number, title, state, isPullRequest, repository, author, labels, commentCount, createdAt, updatedAt, closedAt, htmlUrl }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search text with optional qualifiers, e.g. 'repo:spring-projects/spring-ai is:open memory' |
| `type` | `STRING` |  | any \| issue \| pr (default any) |
| `sort` | `STRING` |  | comments \| reactions \| interactions \| created \| updated (default best match) |
| `order` | `STRING` |  | asc \| desc (default desc, used with sort) |
| `perPage` | `INTEGER` |  | Results per page (1-100, default 10) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
if (query == null || String(query).trim() === '')
  throw new Error('query is required');
const kinds = { any: '', issue: ' is:issue', pr: ' is:pr' };
const kind = type == null || type === '' ? 'any' : type;
if (!Object.hasOwn(kinds, kind))
  throw new Error('type must be one of: any, issue, pr');
const sorts = ['comments', 'reactions', 'interactions', 'created', 'updated'];
if (sort != null && sort !== '' && !sorts.includes(sort))
  throw new Error('sort must be one of: ' + sorts.join(', '));
if (order != null && order !== '' && order !== 'asc' && order !== 'desc')
  throw new Error('order must be asc or desc');
const size = perPage == null ? 10 : Number(perPage);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('perPage must be an integer between 1 and 100');
const pageNumber = page == null ? 1 : Number(page);
if (!Number.isInteger(pageNumber) || pageNumber < 1)
  throw new Error('page must be a positive integer');

let url =
  'https://api.github.com/search/issues?q=' +
  encodeURIComponent(String(query).trim() + kinds[kind]) +
  '&per_page=' +
  size +
  '&page=' +
  pageNumber;
if (sort) url += '&sort=' + sort + '&order=' + (order || 'desc');

const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };
const data = JSON.parse(resp.text());

return {
  totalCount: data.total_count ?? 0,
  incompleteResults: Boolean(data.incomplete_results),
  items: (data.items || []).map((item) => ({
    number: item.number,
    title: item.title,
    state: item.state,
    isPullRequest: Boolean(item.pull_request),
    repository: String(item.repository_url || '').replace(
      'https://api.github.com/repos/',
      ''
    ),
    author: item.user ? item.user.login : null,
    labels: (item.labels || []).map((label) =>
      typeof label === 'string' ? label : label.name
    ),
    commentCount: item.comments ?? 0,
    createdAt: item.created_at,
    updatedAt: item.updated_at,
    closedAt: item.closed_at ?? null,
    htmlUrl: item.html_url,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubRepoReleases" data-tool-id="listGithubRepoReleases" data-tool-title="listGithubRepoReleases" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubRepoReleases</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists releases on a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: [{ tag, name, draft, prerelease, publishedAt, htmlUrl, body }]. Each `body` is clipped to 2,000 characters.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repo owner |
| `repo` | `STRING` | ✓ | Repo name |
| `perPage` | `INTEGER` |  | Max releases (1-30, default 5) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Lists releases on a public GitHub repository.
 * Endpoint: GET https://api.github.com/repos/{owner}/{repo}/releases
 *
 * Release bodies are full changelogs (often 10k+ chars each); clipping them keeps a page of
 * releases at a few hundred tokens instead of flooding the chat context.
 */

if (owner == null || owner === '') throw new Error('owner required');
if (repo == null || repo === '') throw new Error('repo required');
const n =
  Number.isInteger(perPage) && perPage > 0 && perPage <= 30 ? perPage : 5;

const clip = (text, max) => {
  const s = String(text == null ? '' : text);
  return s.length <= max
    ? s
    : s.slice(0, max) +
        '\n...[truncated ' +
        (s.length - max) +
        ' of ' +
        s.length +
        ' chars]';
};

const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo) +
  '/releases?per_page=' +
  n;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
return (resp.json() || []).map((r) => ({
  tag: r.tag_name,
  name: r.name,
  draft: r.draft,
  prerelease: r.prerelease,
  publishedAt: r.published_at,
  htmlUrl: r.html_url,
  body: clip(r.body, 2000),
}));
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="getGithubLatestRelease" data-tool-id="getGithubLatestRelease" data-tool-title="getGithubLatestRelease" markdown>
<div class="tcg-name"><span class="tcg-name__text">getGithubLatestRelease</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the latest non-draft, non-prerelease release of a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: { tag, name, publishedAt, htmlUrl, body, assets: [{ name, downloadUrl, size }] }. 404 → { found: false, owner, repo }. The `body` is clipped to 4,000 characters.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repo owner |
| `repo` | `STRING` | ✓ | Repo name |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches the latest stable release of a public GitHub repository.
 * Endpoint: GET https://api.github.com/repos/{owner}/{repo}/releases/latest
 */

if (owner == null || owner === '') throw new Error('owner required');
if (repo == null || repo === '') throw new Error('repo required');

const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo) +
  '/releases/latest';
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 2_000_000,
});
if (resp.status === 404) return { found: false, owner, repo };
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const r = resp.json();
// Release bodies can be book-length changelogs; clip so one lookup stays around a thousand tokens.
const clip = (text, max) => {
  const s = String(text == null ? '' : text);
  return s.length <= max
    ? s
    : s.slice(0, max) +
        '\n...[truncated ' +
        (s.length - max) +
        ' of ' +
        s.length +
        ' chars]';
};
return {
  tag: r.tag_name,
  name: r.name,
  publishedAt: r.published_at,
  htmlUrl: r.html_url,
  body: clip(r.body, 4000),
  assets: (r.assets || []).map((a) => ({
    name: a.name,
    downloadUrl: a.browser_download_url,
    size: a.size,
  })),
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="getGithubFileContent" data-tool-id="getGithubFileContent" data-tool-title="getGithubFileContent" markdown>
<div class="tcg-name"><span class="tcg-name__text">getGithubFileContent</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches the raw text content of a file from a public GitHub repository (no auth).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `path` · `ref`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Content is clipped to the first 10,000 characters (`truncated: true`). For directories this returns a listing instead: [{ name, type, path, size }]. Files over ~1 MB are not supported by this endpoint and return a `note` instead of content.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repo owner |
| `repo` | `STRING` | ✓ | Repo name |
| `path` | `STRING` | ✓ | Path inside the repo (e.g. 'README.adoc') |
| `ref` | `STRING` |  | Branch / tag / commit SHA (default: repo's default branch) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Fetches a file (or directory listing) from a public GitHub repository.
 * Endpoint: GET https://api.github.com/repos/{owner}/{repo}/contents/{path}?ref={ref}
 *
 * File response: base64-encoded content + sha + size. We decode to UTF-8 text.
 * Directory response: array of entries; we return a slimmed listing.
 */

if (owner == null || owner === '') throw new Error('owner required');
if (repo == null || repo === '') throw new Error('repo required');
if (path == null || path === '') throw new Error('path required');

const refQs = ref && ref !== '' ? '?ref=' + encodeURIComponent(ref) : '';
const segments = String(path)
  .split('/')
  .filter(Boolean)
  .map(encodeURIComponent)
  .join('/');
const url =
  'https://api.github.com/repos/' +
  encodeURIComponent(owner) +
  '/' +
  encodeURIComponent(repo) +
  '/contents/' +
  segments +
  refQs;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 5_000_000,
});
if (resp.status === 404) return { found: false, owner, repo, path };
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };
const data = resp.json();
if (Array.isArray(data)) {
  // Directory listing
  return data.map((e) => ({
    name: e.name,
    type: e.type,
    path: e.path,
    size: e.size,
  }));
}
// File - decode base64 content. GitHub wraps lines every 60 chars; strip whitespace first.
if (data.encoding !== 'base64' || data.type !== 'file') {
  return {
    found: true,
    type: data.type,
    name: data.name,
    path: data.path,
    size: data.size,
    note: 'unsupported content; use a smaller file or different endpoint',
  };
}
const b64 = String(data.content || '').replace(/\s+/g, '');
const bin = atob(b64);
const bytes = new Uint8Array(bin.length);
for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
const text = new TextDecoder('utf-8', { fatal: false }).decode(bytes);
// Whole manifests/READMEs can be tens of thousands of chars; clip so one read stays a few
// thousand tokens. The marker and flag tell the model the tail is missing rather than empty.
const MAX_CHARS = 10000;
const truncated = text.length > MAX_CHARS;
const content = truncated
  ? text.slice(0, MAX_CHARS) +
    '\n...[truncated ' +
    (text.length - MAX_CHARS) +
    ' of ' +
    text.length +
    ' chars]'
  : text;
return {
  name: data.name,
  path: data.path,
  size: data.size,
  sha: data.sha,
  encoding: 'utf-8',
  truncated,
  content,
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubCommits" data-tool-id="listGithubCommits" data-tool-title="listGithubCommits" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubCommits</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists commits of a public GitHub repository, newest first (GET /repos/{owner}/{repo}/commits, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `sha` · `path` · `author` · `since` · `until` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Filter by branch or SHA, file path, author and time range.

Returns: [{ sha, shortSha, title, message, authorLogin, authorName, date, htmlUrl }].

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repository owner |
| `repo` | `STRING` | ✓ | Repository name |
| `sha` | `STRING` |  | Branch name or commit SHA to start from (default: the default branch) |
| `path` | `STRING` |  | Only commits touching this file path, e.g. 'README.md' |
| `author` | `STRING` |  | GitHub login or email of the commit author |
| `since` | `STRING` |  | ISO 8601 timestamp, e.g. '2026-01-01T00:00:00Z' |
| `until` | `STRING` |  | ISO 8601 timestamp |
| `perPage` | `INTEGER` |  | Commits per page (1-100, default 10) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const SEGMENT = /^(?!\.{1,2}$)[A-Za-z0-9_.-]+$/;
if (owner == null || !SEGMENT.test(owner))
  throw new Error('owner is required (letters, digits, . _ -)');
if (repo == null || !SEGMENT.test(repo))
  throw new Error('repo is required (letters, digits, . _ -)');
const size = perPage == null ? 10 : Number(perPage);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('perPage must be an integer between 1 and 100');
const pageNumber = page == null ? 1 : Number(page);
if (!Number.isInteger(pageNumber) || pageNumber < 1)
  throw new Error('page must be a positive integer');

const isoInstant = (value, label) => {
  if (value == null || value === '') return null;
  if (Number.isNaN(Date.parse(value)))
    throw new Error(
      label + " must be an ISO 8601 timestamp such as '2026-01-01T00:00:00Z'"
    );
  return new Date(value).toISOString();
};

let url =
  'https://api.github.com/repos/' +
  owner +
  '/' +
  repo +
  '/commits?per_page=' +
  size +
  '&page=' +
  pageNumber;
const filters = {
  sha,
  path,
  author,
  since: isoInstant(since, 'since'),
  until: isoInstant(until, 'until'),
};
for (const [key, value] of Object.entries(filters)) {
  if (value != null && String(value) !== '')
    url += '&' + key + '=' + encodeURIComponent(String(value));
}

const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

return JSON.parse(resp.text()).map((item) => {
  const commit = item.commit || {};
  const message = String(commit.message || '');
  return {
    sha: item.sha,
    shortSha: String(item.sha || '').slice(0, 7),
    title: message.split('\n')[0],
    message: message.length > 1000 ? message.slice(0, 1000) + '...' : message,
    authorLogin: item.author ? item.author.login : null,
    authorName: commit.author ? commit.author.name : null,
    date: commit.author ? commit.author.date : null,
    htmlUrl: item.html_url,
  };
});
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubPulls" data-tool-id="listGithubPulls" data-tool-title="listGithubPulls" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubPulls</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists pull requests of a public GitHub repository (GET /repos/{owner}/{repo}/pulls, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `state` · `base` · `sort` · `direction` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns: [{ number, title, state, draft, author, base, head, labels, createdAt, updatedAt, mergedAt, closedAt, htmlUrl }].

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repository owner |
| `repo` | `STRING` | ✓ | Repository name |
| `state` | `STRING` |  | open \| closed \| all (default open) |
| `base` | `STRING` |  | Only pull requests targeting this base branch, e.g. 'main' |
| `sort` | `STRING` |  | created \| updated \| popularity \| long-running (default created) |
| `direction` | `STRING` |  | asc \| desc (default desc) |
| `perPage` | `INTEGER` |  | Pull requests per page (1-100, default 10) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const SEGMENT = /^(?!\.{1,2}$)[A-Za-z0-9_.-]+$/;
if (owner == null || !SEGMENT.test(owner))
  throw new Error('owner is required (letters, digits, . _ -)');
if (repo == null || !SEGMENT.test(repo))
  throw new Error('repo is required (letters, digits, . _ -)');
const pick = (value, allowed, fallback, label) => {
  if (value == null || value === '') return fallback;
  if (!allowed.includes(value))
    throw new Error(label + ' must be one of: ' + allowed.join(', '));
  return value;
};
const pullState = pick(state, ['open', 'closed', 'all'], 'open', 'state');
const pullSort = pick(
  sort,
  ['created', 'updated', 'popularity', 'long-running'],
  'created',
  'sort'
);
const pullDirection = pick(direction, ['asc', 'desc'], 'desc', 'direction');
const size = perPage == null ? 10 : Number(perPage);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('perPage must be an integer between 1 and 100');
const pageNumber = page == null ? 1 : Number(page);
if (!Number.isInteger(pageNumber) || pageNumber < 1)
  throw new Error('page must be a positive integer');

let url =
  'https://api.github.com/repos/' +
  owner +
  '/' +
  repo +
  '/pulls?state=' +
  pullState +
  '&sort=' +
  pullSort +
  '&direction=' +
  pullDirection +
  '&per_page=' +
  size +
  '&page=' +
  pageNumber;
if (base != null && base !== '') url += '&base=' + encodeURIComponent(base);

const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

return JSON.parse(resp.text()).map((pull) => ({
  number: pull.number,
  title: pull.title,
  state: pull.state,
  draft: Boolean(pull.draft),
  author: pull.user ? pull.user.login : null,
  base: pull.base ? pull.base.ref : null,
  head: pull.head ? pull.head.label : null,
  labels: (pull.labels || []).map((label) => label.name),
  createdAt: pull.created_at,
  updatedAt: pull.updated_at,
  mergedAt: pull.merged_at ?? null,
  closedAt: pull.closed_at ?? null,
  htmlUrl: pull.html_url,
}));
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="getGithubPullFiles" data-tool-id="getGithubPullFiles" data-tool-title="getGithubPullFiles" markdown>
<div class="tcg-name"><span class="tcg-name__text">getGithubPullFiles</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists the files changed by a GitHub pull request with per-file line counts and the diff patch (GET /repos/{owner}/{repo}/pulls/{number}/files, no auth, anonymous quota 60 requests per hour).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `owner` · `repo` · `number` · `includePatch` · `perPage` · `page`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Each patch is clipped to 2,000 characters; GitHub returns at most 3,000 files per pull request.

Returns: { pullNumber, page, count, additions, deletions, files: [{ filename, status, additions, deletions, changes, previousFilename, patch }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `owner` | `STRING` | ✓ | Repository owner |
| `repo` | `STRING` | ✓ | Repository name |
| `number` | `INTEGER` | ✓ | Pull request number |
| `includePatch` | `BOOLEAN` |  | false to omit diff patches (default true) |
| `perPage` | `INTEGER` |  | Files per page (1-100, default 30) |
| `page` | `INTEGER` |  | Page number (1-based, default 1) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const SEGMENT = /^(?!\.{1,2}$)[A-Za-z0-9_.-]+$/;
const MAX_PATCH_CHARS = 2000;
if (owner == null || !SEGMENT.test(owner))
  throw new Error('owner is required (letters, digits, . _ -)');
if (repo == null || !SEGMENT.test(repo))
  throw new Error('repo is required (letters, digits, . _ -)');
const pullNumber = Number(number);
if (!Number.isInteger(pullNumber) || pullNumber < 1)
  throw new Error('number must be a positive pull request number');
const size = perPage == null ? 30 : Number(perPage);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('perPage must be an integer between 1 and 100');
const pageNumber = page == null ? 1 : Number(page);
if (!Number.isInteger(pageNumber) || pageNumber < 1)
  throw new Error('page must be a positive integer');

const url =
  'https://api.github.com/repos/' +
  owner +
  '/' +
  repo +
  '/pulls/' +
  pullNumber +
  '/files?per_page=' +
  size +
  '&page=' +
  pageNumber;
const resp = await fetch(url, {
  headers: {
    Accept: 'application/vnd.github+json',
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'spring-ai-playground',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const clipPatch = (patch) => {
  if (includePatch === false || patch == null) return null;
  const text = String(patch);
  return text.length <= MAX_PATCH_CHARS
    ? text
    : text.slice(0, MAX_PATCH_CHARS) +
        '\n...[patch truncated, ' +
        text.length +
        ' chars]';
};
const files = JSON.parse(resp.text()).map((file) => ({
  filename: file.filename,
  status: file.status,
  additions: file.additions,
  deletions: file.deletions,
  changes: file.changes,
  previousFilename: file.previous_filename ?? null,
  patch: clipPatch(file.patch),
}));
return {
  pullNumber,
  page: pageNumber,
  count: files.length,
  additions: files.reduce((sum, file) => sum + (file.additions || 0), 0),
  deletions: files.reduce((sum, file) => sum + (file.deletions || 0), 0),
  files,
};
```

</details>

</div>
</div>

<div class="tcg-card t-github tcg-card--clickable" id="listGithubAdvisories" data-tool-id="listGithubAdvisories" data-tool-title="listGithubAdvisories" markdown>
<div class="tcg-name"><span class="tcg-name__text">listGithubAdvisories</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-github:</div>
<div class="tcg-type">web · github · dev <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists GitHub's global security advisories (GET /advisories, no auth, anonymous quota 60 requests per hour), newest first.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `ghsaId` · `cveId` · `ecosystem` · `packageName` · `severity` · `type` · `perPage`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Filter by GHSA id, CVE id, ecosystem, affected package and severity. Malware advisories are excluded unless type is malware.

Returns: [{ ghsaId, cveId, summary, severity, cvssScore, publishedAt, updatedAt, withdrawnAt, htmlUrl, vulnerabilities: [{ ecosystem, package, vulnerableVersionRange, firstPatchedVersion }] }].

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `ghsaId` | `STRING` |  | GHSA id such as 'GHSA-29mw-wpgm-hmr9' |
| `cveId` | `STRING` |  | CVE id such as 'CVE-2021-44228' |
| `ecosystem` | `STRING` |  | rubygems \| npm \| pip \| maven \| nuget \| composer \| go \| rust \| erlang \| actions \| pub \| swift \| other |
| `packageName` | `STRING` |  | Affected package name, or 'name@version' to match a specific version |
| `severity` | `STRING` |  | low \| medium \| high \| critical \| unknown |
| `type` | `STRING` |  | reviewed \| malware \| unreviewed (default reviewed) |
| `perPage` | `INTEGER` |  | Advisories per page (1-100, default 10) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.github.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const ECOSYSTEMS = [
  'rubygems',
  'npm',
  'pip',
  'maven',
  'nuget',
  'composer',
  'go',
  'rust',
  'erlang',
  'actions',
  'pub',
  'swift',
  'other',
];
const SEVERITIES = ['low', 'medium', 'high', 'critical', 'unknown'];
const TYPES = ['reviewed', 'malware', 'unreviewed'];
const given = (value) => value != null && String(value).trim() !== '';

const params = [];
if (given(ghsaId)) {
  if (!/^GHSA(-[23456789cfghjmpqrvwx]{4}){3}$/.test(ghsaId))
    throw new Error("ghsaId must look like 'GHSA-29mw-wpgm-hmr9'");
  params.push('ghsa_id=' + ghsaId);
}
if (given(cveId)) {
  if (!/^CVE-\d{4}-\d{4,}$/.test(cveId))
    throw new Error("cveId must look like 'CVE-2021-44228'");
  params.push('cve_id=' + cveId);
}
if (given(ecosystem)) {
  if (!ECOSYSTEMS.includes(ecosystem))
    throw new Error('ecosystem must be one of: ' + ECOSYSTEMS.join(', '));
  params.push('ecosystem=' + ecosystem);
}
if (given(packageName))
  params.push('affects=' + encodeURIComponent(String(packageName).trim()));
if (given(severity)) {
  if (!SEVERITIES.includes(severity))
    throw new Error('severity must be one of: ' + SEVERITIES.join(', '));
  params.push('severity=' + severity);
}
if (given(type)) {
  if (!TYPES.includes(type))
    throw new Error('type must be one of: ' + TYPES.join(', '));
  params.push('type=' + type);
}
const size = perPage == null ? 10 : Number(perPage);
if (!Number.isInteger(size) || size < 1 || size > 100)
  throw new Error('perPage must be an integer between 1 and 100');
params.push('per_page=' + size);

const resp = await fetch(
  'https://api.github.com/advisories?' + params.join('&'),
  {
    headers: {
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'User-Agent': 'spring-ai-playground',
    },
    maxLength: 10_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 500),
  };

const patchedVersion = (value) =>
  value != null && typeof value === 'object'
    ? (value.identifier ?? null)
    : (value ?? null);
return JSON.parse(resp.text()).map((advisory) => ({
  ghsaId: advisory.ghsa_id,
  cveId: advisory.cve_id ?? null,
  summary: advisory.summary,
  severity: advisory.severity,
  cvssScore: (advisory.cvss && advisory.cvss.score) || null,
  publishedAt: advisory.published_at,
  updatedAt: advisory.updated_at,
  withdrawnAt: advisory.withdrawn_at ?? null,
  htmlUrl: advisory.html_url,
  vulnerabilities: (advisory.vulnerabilities || []).map((entry) => ({
    ecosystem: entry.package ? entry.package.ecosystem : null,
    package: entry.package ? entry.package.name : null,
    vulnerableVersionRange: entry.vulnerable_version_range ?? null,
    firstPatchedVersion: patchedVersion(entry.first_patched_version),
  })),
}));
```

</details>

</div>
</div>

</div>

## Questions and discussion { #questions-and-discussion }

<div class="tcg-grid" markdown>

<div class="tcg-card t-stack tcg-card--clickable" id="searchStackOverflow" data-tool-id="searchStackOverflow" data-tool-title="searchStackOverflow" markdown>
<div class="tcg-name"><span class="tcg-name__text">searchStackOverflow</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-stackoverflow:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches Stack Overflow questions via the public Stack Exchange API (anonymous, capped at 300 requests / IP / day).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `pageSize` · `sort` · `tags`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `pageSize` results sorted by `sort` (relevance | activity | votes | creation), each as: { id, title, score, answerCount, isAnswered, tags, link, createdAt, owner }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search text, matched against the whole question |
| `pageSize` | `INTEGER` |  | Max results (1-30, default 5) |
| `sort` | `STRING` |  | relevance \| activity \| votes \| creation |
| `tags` | `STRING` |  | Semicolon-separated tag filter (e.g. 'java;spring') |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `api.stackexchange.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches Stack Overflow questions via the Stack Exchange API.
 *
 * Endpoint: https://api.stackexchange.com/2.3/search/advanced
 *
 * Anonymous quota: 300 requests / IP / day. Returns paginated results
 * (this tool returns the first page only - adjust `pageSize` up to 30).
 */

if (query == null || query === '') throw new Error('query required');
const n =
  Number.isInteger(pageSize) && pageSize > 0 && pageSize <= 30 ? pageSize : 5;
const orderBy =
  sort === 'activity' || sort === 'votes' || sort === 'creation'
    ? sort
    : 'relevance';

const params = new URLSearchParams();
params.set('order', 'desc');
params.set('sort', orderBy);
params.set('q', String(query));
params.set('site', 'stackoverflow');
params.set('pagesize', String(n));
if (tags && tags !== '') params.set('tagged', String(tags));

const resp = await fetch(
  'https://api.stackexchange.com/2.3/search/advanced?' + params.toString(),
  {
    headers: { Accept: 'application/json' },
    maxLength: 2_000_000,
  }
);
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const data = resp.json();
return (data.items || []).map((q) => ({
  id: q.question_id,
  title: q.title,
  score: q.score,
  answerCount: q.answer_count,
  isAnswered: q.is_answered,
  tags: q.tags || [],
  link: q.link,
  createdAt: q.creation_date,
  owner: q.owner && q.owner.display_name,
}));
```

</details>

</div>
</div>

<div class="tcg-card t-hn tcg-card--clickable" id="searchHackerNews" data-tool-id="searchHackerNews" data-tool-title="searchHackerNews" markdown>
<div class="tcg-name"><span class="tcg-name__text">searchHackerNews</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:simple-ycombinator:</div>
<div class="tcg-type">web · search <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Searches Hacker News stories and comments via the public Algolia HN Search API (no auth needed).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query` · `hits` · `tag`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Returns up to `hits` results, each as: { id, title, url, points, author, commentCount, createdAt, hnLink }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Search query string |
| `hits` | `INTEGER` |  | Max results to return (1-20, default 5) |
| `tag` | `STRING` |  | HN tag filter such as story, comment or poll (optional; omit to search every type) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `hn.algolia.com`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
/**
 * Searches Hacker News via the Algolia HN Search API.
 *
 * Endpoint:  https://hn.algolia.com/api/v1/search?query=...&hitsPerPage=...&tags=...
 *
 * Available tags: story, comment, poll, pollopt, show_hn, ask_hn, front_page.
 * No authentication, public rate limit.
 */

if (query == null || query === '') throw new Error('query required');
const n = Number.isInteger(hits) && hits > 0 && hits <= 20 ? hits : 5;

const params = new URLSearchParams();
params.set('query', String(query));
params.set('hitsPerPage', String(n));
if (tag && tag !== '') params.set('tags', String(tag));

const resp = await fetch(
  'https://hn.algolia.com/api/v1/search?' + params.toString(),
  {
    maxLength: 2_000_000,
  }
);
if (!resp.ok)
  return { success: false, status: resp.status, message: resp.text() };

const data = resp.json();
return (data.hits || []).map((h) => ({
  id: h.objectID,
  title: h.title || h.story_title,
  url: h.url || h.story_url,
  points: h.points,
  author: h.author,
  commentCount: h.num_comments,
  createdAt: h.created_at,
  hnLink: 'https://news.ycombinator.com/item?id=' + h.objectID,
}));
```

</details>

</div>
</div>

</div>

## Domains and sites { #domains-and-sites }

DNS records, registration data over RDAP (the successor to WHOIS), HTTP security headers, `robots.txt`, sitemaps and Wayback Machine snapshots.

<div class="tcg-grid" markdown>

<div class="tcg-card tcg-card--clickable" id="dnsLookup" data-tool-id="dnsLookup" data-tool-title="dnsLookup" markdown>
<div class="tcg-name"><span class="tcg-name__text">dnsLookup</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-dns-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Resolves DNS records over HTTPS using the public JSON APIs of Cloudflare (cloudflare-dns.com) or Google Public DNS (dns.google).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `name` · `type` · `resolver`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Supports A, AAAA, MX, TXT, CNAME, NS and CAA. TXT strings are unquoted and joined.

Returns: { name, type, resolver, status (NOERROR, NXDOMAIN, ...), authenticatedData, truncated, answers: [{ name, type, ttl, data }], matchingAnswers, authority }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `name` | `STRING` | ✓ | Host name, e.g. 'example.com' (ASCII; use punycode for internationalized names) |
| `type` | `STRING` |  | A \| AAAA \| MX \| TXT \| CNAME \| NS \| CAA (default A) |
| `resolver` | `STRING` |  | cloudflare \| google (default cloudflare) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `cloudflare-dns.com`, `dns.google`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const TYPES = {
  A: 1,
  NS: 2,
  CNAME: 5,
  SOA: 6,
  MX: 15,
  TXT: 16,
  AAAA: 28,
  CAA: 257,
};
const QUERYABLE = ['A', 'AAAA', 'MX', 'TXT', 'CNAME', 'NS', 'CAA'];
const STATUS = [
  'NOERROR',
  'FORMERR',
  'SERVFAIL',
  'NXDOMAIN',
  'NOTIMP',
  'REFUSED',
];
const RESOLVERS = {
  cloudflare: 'https://cloudflare-dns.com/dns-query',
  google: 'https://dns.google/resolve',
};

const host = String(name ?? '')
  .trim()
  .replace(/\.$/, '')
  .toLowerCase();
const LABEL = /^(?!-)[a-z0-9_-]{1,63}(?<!-)$/;
if (
  host === '' ||
  host.length > 253 ||
  !host.split('.').every((label) => LABEL.test(label))
) {
  throw new Error(
    "name must be an ASCII host name such as 'example.com' (use punycode for IDN)"
  );
}
const recordType = type == null || type === '' ? 'A' : String(type);
if (!QUERYABLE.includes(recordType))
  throw new Error('type must be one of: ' + QUERYABLE.join(', '));
const resolverName =
  resolver == null || resolver === '' ? 'cloudflare' : String(resolver);
if (!Object.hasOwn(RESOLVERS, resolverName))
  throw new Error('resolver must be cloudflare or google');

const resp = await fetch(
  RESOLVERS[resolverName] +
    '?name=' +
    encodeURIComponent(host) +
    '&type=' +
    recordType,
  {
    headers: { Accept: 'application/dns-json' },
    maxLength: 1_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };
const data = JSON.parse(resp.text());

const typeName = (code) =>
  Object.keys(TYPES).find((key) => TYPES[key] === code) ?? String(code);
const unquoteTxt = (text) => {
  const segments = String(text).match(/"((?:[^"\\]|\\.)*)"/g);
  return segments
    ? segments
        .map((segment) => segment.slice(1, -1).replace(/\\(.)/g, '$1'))
        .join('')
    : String(text);
};
const toRecord = (record) => ({
  name: String(record.name).replace(/\.$/, ''),
  type: typeName(record.type),
  ttl: record.TTL,
  data:
    record.type === TYPES.TXT ? unquoteTxt(record.data) : String(record.data),
});

const answers = (data.Answer || []).map(toRecord);
return {
  name: host,
  type: recordType,
  resolver: resolverName,
  status: STATUS[data.Status] ?? String(data.Status),
  authenticatedData: Boolean(data.AD),
  truncated: Boolean(data.TC),
  answers,
  matchingAnswers: answers.filter((record) => record.type === recordType)
    .length,
  authority: answers.length === 0 ? (data.Authority || []).map(toRecord) : [],
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="whoisLookup" data-tool-id="whoisLookup" data-tool-title="whoisLookup" markdown>
<div class="tcg-name"><span class="tcg-name__text">whoisLookup</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-card-search-outline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Looks up registration data for a domain, IP address or autonomous system over RDAP, the successor to WHOIS. Finds the authoritative registry through the IANA bootstrap files (data.iana.org), then queries that registry's RDAP server, so the host varies (strict network mode).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `query`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Personal contact details are not returned.

Returns (domain): { query, kind, rdapServer, handle, name, status, registeredAt, updatedAt, expiresAt, registrar: { name, ianaId }, nameservers, dnssec }. Returns (IP): { ..., name, type, startAddress, endAddress, cidrs, country, entities: [{ handle, roles, name }] }. Returns (AS): { ..., name, startAutnum, endAutnum, country, entities }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `query` | `STRING` | ✓ | Domain ('example.com'), IPv4/IPv6 address ('8.8.8.8') or AS number ('AS15169') |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const raw = String(query ?? '').trim();
if (raw === '')
  throw new Error(
    'query is required: a domain, an IPv4/IPv6 address or an AS number'
  );
const headers = { Accept: 'application/rdap+json, application/json' };

const parseIpv4 = (text) => {
  const parts = text.split('.');
  if (
    parts.length !== 4 ||
    !parts.every((part) => /^\d{1,3}$/.test(part) && Number(part) <= 255)
  )
    return null;
  return parts.reduce(
    (total, part) => (total << 8n) + BigInt(Number(part)),
    0n
  );
};
const parseIpv6 = (text) => {
  if (!/^[0-9a-fA-F:]+$/.test(text) || text.split('::').length > 2) return null;
  const [head, tail] = text.includes('::') ? text.split('::') : [text, null];
  const headGroups = head === '' ? [] : head.split(':');
  const tailGroups = tail == null || tail === '' ? [] : tail.split(':');
  const missing = 8 - headGroups.length - tailGroups.length;
  if (tail == null ? missing !== 0 : missing < 1) return null;
  const groups = [
    ...headGroups,
    ...Array(tail == null ? 0 : missing).fill('0'),
    ...tailGroups,
  ];
  if (!groups.every((group) => /^[0-9a-fA-F]{1,4}$/.test(group))) return null;
  return groups.reduce(
    (total, group) => (total << 16n) + BigInt(parseInt(group, 16)),
    0n
  );
};

let kind;
let value;
let path;
const asnMatch = /^(?:AS)?(\d{1,10})$/i.exec(raw);
if (parseIpv4(raw) != null) {
  kind = 'ipv4';
  value = parseIpv4(raw);
  path = 'ip/' + raw;
} else if (raw.includes(':') && parseIpv6(raw) != null) {
  kind = 'ipv6';
  value = parseIpv6(raw);
  path = 'ip/' + raw;
} else if (asnMatch) {
  kind = 'asn';
  value = BigInt(asnMatch[1]);
  path = 'autnum/' + asnMatch[1];
} else {
  const domain = raw.replace(/\.$/, '').toLowerCase();
  const labels = domain.split('.');
  if (
    labels.length < 2 ||
    !labels.every((label) => /^(?!-)[a-z0-9-]{1,63}(?<!-)$/.test(label))
  ) {
    throw new Error(
      "query must be a domain such as 'example.com', an IP address or an AS number such as 'AS15169'"
    );
  }
  kind = 'domain';
  value = domain;
  path = 'domain/' + domain;
}

const bootstrapName = kind === 'domain' ? 'dns' : kind;
const bootstrapResp = await fetch(
  'https://data.iana.org/rdap/' + bootstrapName + '.json',
  { headers, maxLength: 2_000_000 }
);
if (!bootstrapResp.ok)
  return {
    success: false,
    status: bootstrapResp.status,
    message: 'IANA RDAP bootstrap file unavailable',
  };
const services = JSON.parse(bootstrapResp.text()).services || [];

const matchScore = (entry) => {
  if (kind === 'domain') {
    return entry === value || value.endsWith('.' + entry)
      ? entry.split('.').length
      : -1;
  }
  if (kind === 'asn') {
    const [low, high] = entry.split('-').map(BigInt);
    return value >= low && value <= (high ?? low) ? 1 : -1;
  }
  const [network, prefixText] = entry.split('/');
  const width = kind === 'ipv4' ? 32n : 128n;
  const prefix = BigInt(prefixText);
  const networkValue =
    kind === 'ipv4' ? parseIpv4(network) : parseIpv6(network);
  if (networkValue == null) return -1;
  const shift = width - prefix;
  return value >> shift === networkValue >> shift ? Number(prefix) : -1;
};

let best = null;
for (const [entries, urls] of services) {
  for (const entry of entries) {
    const score = matchScore(String(entry).toLowerCase());
    if (score >= 0 && (best == null || score > best.score))
      best = { score, urls };
  }
}
if (best == null)
  return {
    success: false,
    status: 404,
    message: 'no RDAP service is registered for ' + raw,
  };
const server =
  best.urls.find((url) => url.startsWith('https://')) || best.urls[0];

const resp = await fetch(server.replace(/\/?$/, '/') + path, {
  headers,
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    rdapServer: server,
    message: String(resp.text()).slice(0, 300),
  };
const data = JSON.parse(resp.text());

const eventDate = (action) =>
  ((data.events || []).find((event) => event.eventAction === action) || {})
    .eventDate ?? null;
const vcardName = (entity) => {
  const vcard = entity.vcardArray && entity.vcardArray[1];
  const fn = vcard ? vcard.find((item) => item[0] === 'fn') : null;
  return fn ? fn[3] : null;
};
const entities = (data.entities || []).map((entity) => ({
  handle: entity.handle ?? null,
  roles: entity.roles || [],
  name: vcardName(entity),
}));
const common = {
  query: raw,
  kind,
  rdapServer: server,
  handle: data.handle ?? null,
  status: data.status || [],
  registeredAt: eventDate('registration'),
  updatedAt: eventDate('last changed'),
};

if (kind === 'domain') {
  const registrar = (data.entities || []).find((entity) =>
    (entity.roles || []).includes('registrar')
  );
  const ianaId = registrar
    ? (((registrar.publicIds || []).find((id) => /IANA/i.test(id.type)) || {})
        .identifier ?? null)
    : null;
  return {
    ...common,
    name: data.ldhName ?? value,
    expiresAt: eventDate('expiration'),
    registrar: registrar ? { name: vcardName(registrar), ianaId } : null,
    nameservers: (data.nameservers || []).map((nameserver) =>
      String(nameserver.ldhName).toLowerCase()
    ),
    dnssec: data.secureDNS ? Boolean(data.secureDNS.delegationSigned) : null,
  };
}
if (kind === 'asn') {
  return {
    ...common,
    name: data.name ?? null,
    startAutnum: data.startAutnum ?? null,
    endAutnum: data.endAutnum ?? null,
    country: data.country ?? null,
    entities: entities.slice(0, 10),
  };
}
return {
  ...common,
  name: data.name ?? null,
  type: data.type ?? null,
  startAddress: data.startAddress ?? null,
  endAddress: data.endAddress ?? null,
  cidrs: (data.cidr0_cidrs || []).map(
    (cidr) => (cidr.v4prefix || cidr.v6prefix) + '/' + cidr.length
  ),
  country: data.country ?? null,
  entities: entities.slice(0, 10),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="scanSecurityHeaders" data-tool-id="scanSecurityHeaders" data-tool-title="scanSecurityHeaders" markdown>
<div class="tcg-name"><span class="tcg-name__text">scanSecurityHeaders</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-shield-search:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Fetches a URL (strict network mode, any public host) and grades its HTTP security headers locally: Content-Security-Policy, Strict-Transport-Security, X-Content-Type-Options, frame-ancestors or X-Frame-Options, Referrer-Policy and Permissions-Policy.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

The 0-100 score and A-F grade come from this tool's own checklist, not from an external scanner.

Returns: { url, finalUrl, httpStatus, https, score, grade, checks: [{ header, present, value, status (pass, warn, fail), note }], disclosure: [{ header, value }], failed }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Absolute URL, e.g. 'https://example.com' |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
let target;
try {
  target = new URL(String(url ?? '').trim());
} catch {
  throw new Error(
    "url must be an absolute http(s) URL such as 'https://example.com'"
  );
}
if (target.protocol !== 'https:' && target.protocol !== 'http:')
  throw new Error('url must use http or https');

const resp = await fetch(target.href, {
  headers: {
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 1024,
});
const finalUrl = String(resp.url || target.href);
const isHttps = finalUrl.startsWith('https://');
const header = (headerName) => {
  const value = resp.headers.get(headerName);
  return value == null || String(value).trim() === ''
    ? null
    : String(value).trim();
};

const checks = [];
let score = 100;
const record = (name, value, status, penalty, note) => {
  checks.push({ header: name, present: value != null, value, status, note });
  score -= penalty;
};

const csp = header('Content-Security-Policy');
const directive = (name) => {
  if (csp == null) return null;
  const found = csp
    .split(';')
    .map((part) => part.trim())
    .find(
      (part) =>
        part.toLowerCase().startsWith(name + ' ') || part.toLowerCase() === name
    );
  return found == null ? null : found.slice(name.length).trim();
};
const scriptSources = directive('script-src') ?? directive('default-src');
if (csp == null) {
  record(
    'Content-Security-Policy',
    null,
    'fail',
    25,
    'No CSP: injected scripts run without restriction.'
  );
} else if (
  scriptSources != null &&
  /'unsafe-inline'/.test(scriptSources) &&
  !/'nonce-|'sha(256|384|512)-|'strict-dynamic'/.test(scriptSources)
) {
  record(
    'Content-Security-Policy',
    csp,
    'warn',
    10,
    "script-src allows 'unsafe-inline' without nonces or hashes."
  );
} else {
  record('Content-Security-Policy', csp, 'pass', 0, 'CSP present.');
}

const hsts = header('Strict-Transport-Security');
if (!isHttps) {
  record(
    'Strict-Transport-Security',
    hsts,
    'fail',
    20,
    'Page is served over plain HTTP, so HSTS cannot protect it.'
  );
} else if (hsts == null) {
  record(
    'Strict-Transport-Security',
    null,
    'fail',
    20,
    'No HSTS: first visits can be downgraded to HTTP.'
  );
} else {
  const maxAge = Number((/max-age=(\d+)/i.exec(hsts) || [])[1] ?? 0);
  if (maxAge < 15552000)
    record(
      'Strict-Transport-Security',
      hsts,
      'warn',
      5,
      'max-age is below 180 days (15552000 seconds).'
    );
  else
    record(
      'Strict-Transport-Security',
      hsts,
      'pass',
      0,
      'HSTS max-age is at least 180 days.'
    );
}

const contentTypeOptions = header('X-Content-Type-Options');
if (
  contentTypeOptions != null &&
  contentTypeOptions.toLowerCase() === 'nosniff'
) {
  record(
    'X-Content-Type-Options',
    contentTypeOptions,
    'pass',
    0,
    'MIME sniffing disabled.'
  );
} else {
  record(
    'X-Content-Type-Options',
    contentTypeOptions,
    'fail',
    10,
    "Expected 'nosniff'."
  );
}

const frameOptions = header('X-Frame-Options');
const frameAncestors = directive('frame-ancestors');
if (frameAncestors != null) {
  record(
    'frame-ancestors / X-Frame-Options',
    'frame-ancestors ' + frameAncestors,
    'pass',
    0,
    'Framing controlled by CSP frame-ancestors.'
  );
} else if (frameOptions != null && /^(deny|sameorigin)$/i.test(frameOptions)) {
  record(
    'frame-ancestors / X-Frame-Options',
    frameOptions,
    'pass',
    0,
    'Framing controlled by X-Frame-Options.'
  );
} else {
  record(
    'frame-ancestors / X-Frame-Options',
    frameOptions,
    'fail',
    15,
    'No clickjacking protection (frame-ancestors or X-Frame-Options DENY/SAMEORIGIN).'
  );
}

const referrerPolicy = header('Referrer-Policy');
if (referrerPolicy == null) {
  record(
    'Referrer-Policy',
    null,
    'fail',
    10,
    'No Referrer-Policy: browser default applies.'
  );
} else if (/unsafe-url|no-referrer-when-downgrade/i.test(referrerPolicy)) {
  record(
    'Referrer-Policy',
    referrerPolicy,
    'warn',
    5,
    'Policy leaks full URLs to other origins.'
  );
} else {
  record(
    'Referrer-Policy',
    referrerPolicy,
    'pass',
    0,
    'Referrer-Policy present.'
  );
}

const permissionsPolicy = header('Permissions-Policy');
record(
  'Permissions-Policy',
  permissionsPolicy,
  permissionsPolicy == null ? 'warn' : 'pass',
  permissionsPolicy == null ? 5 : 0,
  permissionsPolicy == null
    ? 'No Permissions-Policy: powerful features are not explicitly restricted.'
    : 'Permissions-Policy present.'
);

const disclosure = ['Server', 'X-Powered-By', 'X-AspNet-Version']
  .map((name) => ({ header: name, value: header(name) }))
  .filter((entry) => entry.value != null);

const finalScore = Math.max(0, score);
const grade =
  finalScore >= 90
    ? 'A'
    : finalScore >= 75
      ? 'B'
      : finalScore >= 60
        ? 'C'
        : finalScore >= 45
          ? 'D'
          : 'F';
return {
  url: target.href,
  finalUrl,
  httpStatus: resp.status,
  https: isHttps,
  score: finalScore,
  grade,
  checks,
  disclosure,
  failed: checks
    .filter((check) => check.status === 'fail')
    .map((check) => check.header),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="checkRobotsTxt" data-tool-id="checkRobotsTxt" data-tool-title="checkRobotsTxt" markdown>
<div class="tcg-name"><span class="tcg-name__text">checkRobotsTxt</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-robot-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a site's robots.txt (strict network mode, any public host) and decides whether a user agent may crawl a URL, following RFC 9309: the most specific matching group, longest matching rule, Allow winning ties, '\*' and '$' wildcards.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `userAgent`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

An unavailable (4xx) robots.txt allows everything; a server error (5xx) disallows everything.

Returns: { robotsUrl, status, userAgent, path, allowed, matchedRule: { type, pattern } or null, matchedGroup, crawlDelay, sitemaps, rules, note? }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | URL whose path to check, e.g. 'https://example.com/private/page' |
| `userAgent` | `STRING` |  | Crawler product token, e.g. 'Googlebot' or '\*' (default '\*') |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
let target;
try {
  target = new URL(String(url ?? '').trim());
} catch {
  throw new Error(
    "url must be an absolute http(s) URL such as 'https://example.com/private/page'"
  );
}
if (target.protocol !== 'https:' && target.protocol !== 'http:')
  throw new Error('url must use http or https');
const agent =
  userAgent == null || String(userAgent).trim() === ''
    ? '*'
    : String(userAgent).trim();
if (!/^(\*|[A-Za-z_-]+)$/.test(agent))
  throw new Error(
    "userAgent must be a product token such as 'Googlebot' or '*' (letters, '_' and '-' only)"
  );
const path = (target.pathname || '/') + (target.search || '');
const robotsUrl = target.origin + '/robots.txt';

const resp = await fetch(robotsUrl, {
  headers: {
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
  },
  maxLength: 500_000,
});
const base = { robotsUrl, status: resp.status, userAgent: agent, path };
if (resp.status >= 400 && resp.status < 500) {
  return {
    ...base,
    allowed: true,
    matchedRule: null,
    matchedGroup: [],
    crawlDelay: null,
    sitemaps: [],
    rules: [],
    note: 'robots.txt is unavailable (4xx), so every path is allowed (RFC 9309).',
  };
}
if (!resp.ok) {
  return {
    ...base,
    allowed: false,
    matchedRule: null,
    matchedGroup: [],
    crawlDelay: null,
    sitemaps: [],
    rules: [],
    note:
      'robots.txt is unreachable (' +
      resp.status +
      '), so crawlers must assume everything is disallowed (RFC 9309).',
  };
}

const groups = [];
const sitemaps = [];
let current = null;
for (const rawLine of String(resp.text()).split(/\r?\n/)) {
  const line = rawLine.replace(/#.*$/, '').trim();
  const separator = line.indexOf(':');
  if (separator < 0) continue;
  const key = line.slice(0, separator).trim().toLowerCase();
  const value = line.slice(separator + 1).trim();
  if (key === 'sitemap') {
    if (value) sitemaps.push(value);
    continue;
  }
  if (key === 'user-agent') {
    if (current == null || current.closed) {
      current = { agents: [], rules: [], crawlDelay: null, closed: false };
      groups.push(current);
    }
    current.agents.push(value.split('/')[0].trim().toLowerCase());
  } else if (current != null && (key === 'allow' || key === 'disallow')) {
    current.closed = true;
    if (value !== '') current.rules.push({ type: key, pattern: value });
  } else if (current != null && key === 'crawl-delay') {
    current.closed = true;
    const delay = Number(value);
    if (Number.isFinite(delay)) current.crawlDelay = delay;
  }
}

const token = agent.toLowerCase();
let selected =
  token === '*' ? [] : groups.filter((group) => group.agents.includes(token));
if (selected.length === 0)
  selected = groups.filter((group) => group.agents.includes('*'));
const rules = selected.flatMap((group) => group.rules);

const toRegex = (pattern) => {
  const anchored = pattern.endsWith('$');
  const body = (anchored ? pattern.slice(0, -1) : pattern)
    .split('*')
    .map((part) => part.replace(/[.+?^${}()|[\]\\]/g, '\\$&'))
    .join('.*');
  return new RegExp('^' + body + (anchored ? '$' : ''));
};
let matched = null;
if (target.pathname !== '/robots.txt') {
  for (const rule of rules) {
    if (!toRegex(rule.pattern).test(path)) continue;
    const longer =
      matched == null || rule.pattern.length > matched.pattern.length;
    const tieAllow =
      matched != null &&
      rule.pattern.length === matched.pattern.length &&
      rule.type === 'allow';
    if (longer || tieAllow) matched = rule;
  }
}

return {
  ...base,
  allowed: matched == null || matched.type === 'allow',
  matchedRule: matched,
  matchedGroup: [...new Set(selected.flatMap((group) => group.agents))],
  crawlDelay:
    selected.map((group) => group.crawlDelay).find((delay) => delay != null) ??
    null,
  sitemaps,
  rules: rules.slice(0, 100),
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="readSitemap" data-tool-id="readSitemap" data-tool-title="readSitemap" markdown>
<div class="tcg-name"><span class="tcg-name__text">readSitemap</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-sitemap-outline:</div>
<div class="tcg-type">web <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Reads a website's XML sitemap or sitemap index (strict network mode, any public host). A bare site URL reads /sitemap.xml.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Gzip-compressed sitemaps are not supported.

Returns: { url, type (urlset or sitemapindex), total, truncated, entries: [{ loc, lastmod, changefreq, priority }] } (sitemap index entries have loc and lastmod).

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Sitemap URL such as 'https://example.com/sitemap.xml', or a site root |
| `limit` | `INTEGER` |  | Maximum entries to return (1-1000, default 100) |

**Sandbox** - **L3** (Scoped widening) - `strict` egress - `fetch` to any public host (SSRF-guarded); no filesystem. Gated by human-in-the-loop approval, so the effective chip reads `L3 → L2`.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
let target;
try {
  target = new URL(String(url ?? '').trim());
} catch {
  throw new Error(
    "url must be an absolute http(s) URL such as 'https://example.com/sitemap.xml'"
  );
}
if (target.protocol !== 'https:' && target.protocol !== 'http:')
  throw new Error('url must use http or https');
const max = limit == null ? 100 : Number(limit);
if (!Number.isInteger(max) || max < 1 || max > 1000)
  throw new Error('limit must be an integer between 1 and 1000');
const sitemapUrl =
  target.pathname === '' || target.pathname === '/'
    ? target.origin + '/sitemap.xml'
    : target.href;
if (/\.gz$/i.test(target.pathname))
  throw new Error('gzip-compressed sitemaps (.xml.gz) are not supported');

const resp = await fetch(sitemapUrl, {
  headers: {
    'User-Agent':
      'spring-ai-playground (+https://github.com/spring-ai-community/spring-ai-playground)',
    Accept: 'application/xml,text/xml;q=0.9,*/*;q=0.5',
  },
  maxLength: 10_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: 'sitemap fetch failed with HTTP ' + resp.status,
  };
const contentType = String(
  resp.headers.get('content-type') || ''
).toLowerCase();
if (contentType.includes('gzip'))
  throw new Error('gzip-compressed sitemaps are not supported');

const root = safety.parser.xml(String(resp.text()));
const localName = (node) => String(node.tag).replace(/^.*:/, '');
const childText = (node, name) => {
  const found = [...(node.children || [])].find(
    (child) => localName(child) === name
  );
  return found ? String(found.text).trim() || null : null;
};

const rootName = localName(root);
if (rootName !== 'urlset' && rootName !== 'sitemapindex') {
  throw new Error(
    'not a sitemap: root element is <' +
      root.tag +
      '> (expected <urlset> or <sitemapindex>)'
  );
}
const isIndex = rootName === 'sitemapindex';
const items = [...(root.children || [])].filter(
  (child) => localName(child) === (isIndex ? 'sitemap' : 'url')
);
const entries = items.slice(0, max).map((item) =>
  isIndex
    ? { loc: childText(item, 'loc'), lastmod: childText(item, 'lastmod') }
    : {
        loc: childText(item, 'loc'),
        lastmod: childText(item, 'lastmod'),
        changefreq: childText(item, 'changefreq'),
        priority:
          childText(item, 'priority') == null
            ? null
            : Number(childText(item, 'priority')),
      }
);

return {
  url: String(resp.url || sitemapUrl),
  type: isIndex ? 'sitemapindex' : 'urlset',
  total: items.length,
  truncated: items.length > max,
  entries,
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="getArchivedSnapshot" data-tool-id="getArchivedSnapshot" data-tool-title="getArchivedSnapshot" markdown>
<div class="tcg-name"><span class="tcg-name__text">getArchivedSnapshot</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-history:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Finds the Internet Archive Wayback Machine snapshot closest to a date for a URL (Wayback availability API, archive.org, no key).
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `timestamp`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Without a timestamp it returns the most recent snapshot.

Returns: { url, requestedTimestamp, available, snapshot: { url, timestamp, capturedAt, status } or null }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | Page URL, e.g. 'example.com' or 'https://spring.io/projects/spring-ai' |
| `timestamp` | `STRING` |  | Target date as 1-14 digits YYYYMMDDhhmmss, e.g. '20150101' |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `archive.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const target = String(url ?? '').trim();
if (target === '' || /\s/.test(target))
  throw new Error(
    "url is required, for example 'example.com' or 'https://example.com/page'"
  );
const stamp =
  timestamp == null || String(timestamp).trim() === ''
    ? null
    : String(timestamp).trim();
if (stamp != null && !/^\d{1,14}$/.test(stamp))
  throw new Error(
    'timestamp must be 1-14 digits in YYYYMMDDhhmmss form, e.g. 20200101'
  );

const toIso = (value) => {
  const match = /^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})$/.exec(value);
  return match
    ? match[1] +
        '-' +
        match[2] +
        '-' +
        match[3] +
        'T' +
        match[4] +
        ':' +
        match[5] +
        ':' +
        match[6] +
        'Z'
    : null;
};

const resp = await fetch(
  'https://archive.org/wayback/available?url=' +
    encodeURIComponent(target) +
    (stamp == null ? '' : '&timestamp=' + stamp),
  {
    headers: { Accept: 'application/json' },
    maxLength: 1_000_000,
  }
);
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };
const data = JSON.parse(resp.text());
const closest = data.archived_snapshots && data.archived_snapshots.closest;

if (!closest || closest.available === false) {
  return {
    url: target,
    requestedTimestamp: stamp,
    available: false,
    snapshot: null,
  };
}
return {
  url: target,
  requestedTimestamp: stamp,
  available: true,
  snapshot: {
    url: String(closest.url).replace(/^http:\/\//, 'https://'),
    timestamp: closest.timestamp,
    capturedAt: toIso(closest.timestamp),
    status: closest.status ?? null,
  },
};
```

</details>

</div>
</div>

<div class="tcg-card tcg-card--clickable" id="listSnapshots" data-tool-id="listSnapshots" data-tool-title="listSnapshots" markdown>
<div class="tcg-name"><span class="tcg-name__text">listSnapshots</span> <span class="cost">🆓</span></div>
<div class="tcg-art" markdown>:material-timeline:</div>
<div class="tcg-type">web · network <span class="risk risk-l3">L3</span></div>
<div class="tcg-body" markdown>
Lists Wayback Machine captures of a URL from the Internet Archive CDX server (web.archive.org, no key), oldest first.
</div>
<div class="tcg-stats" markdown>
<div class="tcg-stats__line" markdown>**Params** &nbsp; `url` · `from` · `to` · `matchType` · `collapse` · `statusCode` · `limit`</div>
<div class="tcg-stats__line" markdown>**Env** &nbsp; &nbsp; &nbsp; -</div>
</div>
<div class="tcg-cta">Click for full reference · params · sandbox · JS source</div>
<div class="tcg-detail-template" hidden markdown>

**More detail**

Collapses captures to one per day by default.

Returns: { url, matchType, collapse, count, snapshots: [{ timestamp, capturedAt, original, mimetype, statusCode, length, archiveUrl }] }.

**Parameters**

| Param | Type | Req | Description |
|---|---|---|---|
| `url` | `STRING` | ✓ | URL or URL prefix, e.g. 'example.com' or 'example.com/blog/' |
| `from` | `STRING` |  | Start as 1-14 digits YYYYMMDDhhmmss, e.g. '2010' |
| `to` | `STRING` |  | End as 1-14 digits YYYYMMDDhhmmss, e.g. '2012' |
| `matchType` | `STRING` |  | exact \| prefix \| host \| domain (default exact) |
| `collapse` | `STRING` |  | none \| hour \| day \| month \| year: keep one capture per period (default day) |
| `statusCode` | `STRING` |  | Only captures with this HTTP status, e.g. '200' |
| `limit` | `INTEGER` |  | Maximum captures (1-200, default 20) |

**Sandbox** - **L3** (Scoped widening) - `fetch` allowlisted to `web.archive.org`; no filesystem.

<details class="tcg-sysprompt" markdown>
<summary>JS source</summary>

```javascript
const target = String(url ?? '').trim();
if (target === '' || /\s/.test(target))
  throw new Error(
    "url is required, for example 'example.com' or 'example.com/blog/'"
  );
const stampOrNull = (value, label) => {
  if (value == null || String(value).trim() === '') return null;
  const text = String(value).trim();
  if (!/^\d{1,14}$/.test(text))
    throw new Error(
      label +
        ' must be 1-14 digits in YYYYMMDDhhmmss form, e.g. 2015 or 20150601'
    );
  return text;
};
const fromStamp = stampOrNull(from, 'from');
const toStamp = stampOrNull(to, 'to');
const max = limit == null ? 20 : Number(limit);
if (!Number.isInteger(max) || max < 1 || max > 200)
  throw new Error('limit must be an integer between 1 and 200');
const match = matchType == null || matchType === '' ? 'exact' : matchType;
if (!['exact', 'prefix', 'host', 'domain'].includes(match))
  throw new Error('matchType must be one of: exact, prefix, host, domain');
const collapsing = { none: null, hour: 10, day: 8, month: 6, year: 4 };
const collapseBy = collapse == null || collapse === '' ? 'day' : collapse;
if (!Object.hasOwn(collapsing, collapseBy))
  throw new Error(
    'collapse must be one of: ' + Object.keys(collapsing).join(', ')
  );
if (
  statusCode != null &&
  statusCode !== '' &&
  !/^[1-5]\d\d$/.test(String(statusCode))
)
  throw new Error('statusCode must be a 3-digit HTTP status such as 200');

let query =
  'url=' +
  encodeURIComponent(target) +
  '&output=json&fl=timestamp,original,mimetype,statuscode,length' +
  '&matchType=' +
  match +
  '&limit=' +
  max;
if (fromStamp) query += '&from=' + fromStamp;
if (toStamp) query += '&to=' + toStamp;
if (collapsing[collapseBy] != null)
  query += '&collapse=timestamp:' + collapsing[collapseBy];
if (statusCode != null && statusCode !== '')
  query += '&filter=statuscode:' + statusCode;

const resp = await fetch('https://web.archive.org/cdx/search/cdx?' + query, {
  headers: { Accept: 'application/json' },
  maxLength: 5_000_000,
});
if (!resp.ok)
  return {
    success: false,
    status: resp.status,
    message: String(resp.text()).slice(0, 300),
  };
const body = String(resp.text()).trim();
const rows = body === '' ? [] : JSON.parse(body);

const toIso = (value) => {
  const parts = /^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})$/.exec(value);
  return parts
    ? parts[1] +
        '-' +
        parts[2] +
        '-' +
        parts[3] +
        'T' +
        parts[4] +
        ':' +
        parts[5] +
        ':' +
        parts[6] +
        'Z'
    : null;
};
const [header, ...records] = rows;
const snapshots = records
  .filter((row) => Array.isArray(row) && row.length === (header || []).length)
  .map((row) => {
    const record = Object.fromEntries(
      header.map((field, index) => [field, row[index]])
    );
    return {
      timestamp: record.timestamp,
      capturedAt: toIso(record.timestamp),
      original: record.original,
      mimetype: record.mimetype,
      statusCode: record.statuscode === '-' ? null : record.statuscode,
      length:
        record.length == null || record.length === '-'
          ? null
          : Number(record.length),
      archiveUrl:
        'https://web.archive.org/web/' +
        record.timestamp +
        '/' +
        record.original,
    };
  });
return {
  url: target,
  matchType: match,
  collapse: collapseBy,
  count: snapshots.length,
  snapshots,
};
```

</details>

</div>
</div>

</div>

## Composition patterns { #composition-patterns }

- **Dependency audit** - `getPackageVersions(ecosystem, name)` for the latest release → `checkPackageVulns(ecosystem, name, version)` for known advisories → `getCve(cveId)` for CVSS details on the worst one.
- **Upgrade planning** - `getProductEol(product)` for the runtime's support window, then `listImageTags(image)` to pick the matching Docker base image.
- **PR review prep** - `listGithubPulls(owner, repo)` → `getGithubPullFiles(owner, repo, number)` for the diff → summarize the change and flag missing tests.
- **Release radar** - `getGithubLatestRelease(owner, repo)` → a short digest of its notes. [Tutorial 8](../../tutorials/8-default-tool-recipes.md) builds it as a tool.
- **Error lookup** - `searchStackOverflow(query)` + `searchGithubIssues(query)` in parallel; the agent reconciles the answers.
- **Domain check** - `dnsLookup(name)` + `whoisLookup(query)` + `scanSecurityHeaders(url)` for a quick external posture report.

## Keys & secrets

**None.** All 28 are keyless. GitHub's anonymous quota is 60 requests per hour (search: 10 per minute), Stack Exchange allows 300 requests per IP per day, and NVD about 5 requests per 30 seconds without a key.

→ [Tool Studio: SSRF four-layer guard](../tool-studio/index.md#ssrf-four-layer-guard) - the network policy these tools run under.
