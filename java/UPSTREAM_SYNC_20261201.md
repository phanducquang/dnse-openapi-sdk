# DNSE upstream incremental sync — 2026-12-01

- Java baseline: 0f24609e0141c12214cdd3d52047b6e5501ac5aa
- Python upstream: 8ae244f199ae9c82f342e8d409a8762d73af644a
- Base: feature/java-websocket-sdk; review via PR, no automatic merge.
- Scope: 13 REST method names added; volume profile time/boardId and loan packages includeAll; handoff per-request timeout. Keep legacy volume profile overload deprecated; account WebSocket channel removed entirely as requested.
- WebSocket: eight nullable Order fields; preserve old constructor, all market data and custom lifecycle/mapping/subscription logic.
- Dependencies: security fixes only; Java 17 and Jackson 2 retained; confirm resolved artifacts and scan transitive dependencies.
- Verification: REST wire contracts and dry run, JSON/MessagePack mapping, complete Gradle test/build, review diff, scan before release. No real trading requests.
- No upstream merge or Python/JavaScript/spec sync.

Baseline and final build/security scan are pending until a Gradle runner is available.
