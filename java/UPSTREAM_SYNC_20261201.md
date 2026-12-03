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

