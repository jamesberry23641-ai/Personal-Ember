# Personal-Ember
Ember 1.0

## Architecture docs (v1 draft)

Personal Ember is a private, on-device Android AI companion for one owner. Design docs:

- [Architecture](docs/ARCHITECTURE.md): goals, component diagram, modules, listening modes, kill switch, audit log
- [Data flow](docs/DATA_FLOW.md): mic → ring buffer → VAD gate → speaker check → ASR → relevance → LLM → response → memory; retention, encryption, export/delete
- [Permissions](docs/PERMISSIONS.md): Android permissions, consent flow, revocation, mic indicator, bystander handling
- [Battery](docs/BATTERY.md): gating, duty cycling, model sizing, thermal tiers, Phase 0 benchmarks
- [Implementation plan](docs/IMPLEMENTATION_PLAN.md): phases, Gradle modules, tests, open questions
- [Decisions](docs/DECISIONS.md): open decisions with recommendations
