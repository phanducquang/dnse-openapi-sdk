# DNSE upstream incremental sync — 2026-12-01

- Java baseline: 0f24609e0141c12214cdd3d52047b6e5501ac5aa
- Python upstream: 8ae244f199ae9c82f342e8d409a8762d73af644a
- Base: feature/java-websocket-sdk; review via PR, no automatic merge.
- Scope: 13 REST method names added; volume profile time/boardId and loan packages includeAll; handoff per-request timeout. Keep legacy volume profile overload deprecated; account WebSocket channel removed entirely as requested.
- WebSocket: eight nullable Order fields; preserve old constructor, all market data and custom lifecycle/mapping/subscription logic.
- Dependencies: security fixes only; Java 17 and Jackson 2 retained; confirm resolved artifacts and scan transitive dependencies.
- Verification: REST wire contracts and dry run, JSON/MessagePack mapping, complete Gradle test/build, review diff, scan before release. No real trading requests.
- No upstream merge or Python/JavaScript/spec sync.

## Post-merge verification — 2026-12-03

PR #2 merged as 0a16f63a44b74b6297e7a5290951e572fbba2ce8. Baseline Gradle test and post-merge Gradle test both passed:
- https://github.com/phanducquang/dnse-openapi-sdk/actions/runs/42650250832
- https://github.com/phanducquang/dnse-openapi-sdk/actions/runs/47114839887

Security review:
- Jackson 2.18.12 fixes CVE-2026-110879; https://github.com/FasterXML/jackson-databind/security/advisories/GHSA-m8xf-2cr7-77ph
- OkHttp 4.12.1 includes the certificate blocklist for CVE-2026-111943; https://publicobject.com/2026/10/20/mitigating-bad-roots-in-okhttp/
- msgpack-core 0.9.12 includes the CVE-2026-21452 fix released in 0.9.11; https://github.com/advisories/GHSA-cw39-r4h6-8j3x
- CVE-2026-90473 also affects msgpack-core through 0.9.12. No newer release found in Maven Central at review time. The vulnerable MessageUnpacker.skipValue path is not called by the Jackson MessagePackParser in v0.9.12 per upstream issue https://github.com/msgpack/msgpack-java/issues/1014 and source inspection. SDK uses MessagePackFactory/ObjectMapper.readTree, not direct skipValue; this limits known exposure but does not remove the dependency finding. Do not downgrade or claim zero CVEs. Reassess when a fixed release becomes available.

Follow-up CI runs clean build and exports resolved runtime, example, and test dependencies; the OSV audit is report-only for findings and fails on resolution/API errors. No new SDK dependencies or production logic changes. Inspect the audit artifact before release. A clean build or successful scan execution is not proof of zero vulnerabilities.


## Resolved dependency remediation — 2026-12-03

Merged PR #3 as 8b501a25c249ec3056be0fee40d4cbc4f7e8358b. Clean build, tests, dependency resolution, OSV audit and artifact upload succeeded in https://github.com/phanducquang/dnse-openapi-sdk/actions/runs/47129963768.

The audit identified a real resolution issue: MessagePack 0.9.12 declares jackson-databind 2.20.0 (https://github.com/msgpack/msgpack-java/blob/v0.9.12/build.sbt), so Gradle selected Jackson BOM/core/databind 2.20.0 instead of the declared 2.18.12. OSV returned four core and twelve databind advisory IDs across 28 resolved Maven module versions. No other modules matched OSV, with CVE-2026-90473 separately tracked for msgpack-core.

Move the Jackson BOM to 2.21.9 (LTS, https://github.com/FasterXML/jackson/wiki/Jackson-Release-2.21.9) rather than forcing a lower-than-requested Jackson version. This supersedes the initial 2.18.12 recommendation. Keep all other dependencies and production Java code unchanged. Verify the actual resolved versions and OSV report again after this change. Consumer applications must also verify their own dependency graph; the library uses a regular BOM rather than enforcedPlatform.
