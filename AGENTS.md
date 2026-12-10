# Clean Architecture repo guide

## Architecture decisions

Before changing JPA entities, REST controllers or search queries, read [ADR.md](ADR.md):
it lists each decision with its reason, the rejected alternative and the trade-offs.

## Domain language

[GLOSSARY.md](GLOSSARY.md) lists the business's terms and where each lives in code: name new methods and tests with them.

## Comments

Keep code comments to the bare minimum: no pointers to docs (`// see GLOSSARY.md`), no restating what the code or an annotation already says.
