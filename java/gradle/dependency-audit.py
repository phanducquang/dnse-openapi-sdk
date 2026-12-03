#!/usr/bin/env python3
"""Query OSV for the resolved Maven modules. No project credentials or source are sent."""
import json
import pathlib
import sys
import urllib.request

root = pathlib.Path(__file__).resolve().parent.parent
report_dir = root / "build" / "reports" / "dependency-audit"
modules = json.loads((report_dir / "resolved.json").read_text(encoding="utf-8"))
if not isinstance(modules, list) or not modules:
    raise SystemExit("ERROR: missing or empty resolved dependency list")

results = []
for start in range(0, len(modules), 100):
    batch = modules[start:start + 100]
    queries = [{"package": {"ecosystem": "Maven", "name": f"{m['group']}:{m['name']}"},
                "version": m["version"]} for m in batch]
    request = urllib.request.Request(
        "https://api.osv.dev/v1/querybatch",
        data=json.dumps({"queries": queries}).encode("utf-8"),
        headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(request, timeout=60) as response:
        items = json.load(response)["results"]
    if len(items) != len(batch):
        raise SystemExit("ERROR: incomplete OSV batch response")
    for module, item in zip(batch, items):
        if item.get("next_page_token"):
            raise SystemExit("ERROR: paginated OSV response; manual follow-up required")
        if not isinstance(item, dict):
            raise SystemExit("ERROR: invalid OSV result")
        results.append({**module, "advisories": item.get("vulns", [])})

# OSV batch responses contain IDs, not a complete severity or reachability assessment.
# Keep known unresolved advisories visible even if a database has not indexed them yet.
known = []
for module in modules:
    if module["group"] == "org.msgpack" and module["name"] == "msgpack-core" and module["version"] == "0.9.12":
        known.append({"package": "org.msgpack:msgpack-core:0.9.12", "id": "CVE-2026-90473",
                      "status": "published advisory; no released fix identified at review date",
                      "reference": "https://github.com/msgpack/msgpack-java/issues/1014"})
report = {"source": "OSV querybatch", "modules": results, "known_advisories": known}
(report_dir / "osv-report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
print(f"Scanned {len(results)} resolved Maven module versions")
for item in results:
    coordinate = f"{item['group']}:{item['name']}:{item['version']}"
    ids = ", ".join(v["id"] for v in item["advisories"]) or "no OSV matches"
    print(f"{coordinate} [{', '.join(item['scopes'])}]: {ids}")
for item in known:
    print(f"KNOWN: {item['package']} {item['id']}: {item['status']}")
count = sum(bool(item["advisories"]) for item in results)
print(f"OSV matches in {count} module versions; manually tracked advisories: {len(known)}")
print("Report-only audit: review findings before release; a successful scan is not a clean CVE verdict.")
