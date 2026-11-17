# Preserve SRS Identifier Integrity

When a released SRS already supplies requirement IDs, preserve those IDs as the traceability baseline and explicitly flag duplicates, spelling/case variants, and blank requirement rows rather than silently renumbering or merging them.

## What Happened
For BNB-PMS task t2, the full DOCX contained duplicate normalized IDs (`FAM-360-004` for two distinct meanings and `GM-VAL-004` for a repeated validation), a case variant (`Cs-006`), and three blank “Must” requirement descriptions (`GM-ASN-004`, `GM-CRW-002`, `GM-TKS-002`). Replacing the source IDs with new identifiers would hide these acceptance gaps from downstream test/implementation traceability.

## Takeaway
Use exact SRS IDs in the coverage matrix and downstream evidence. When an ID is duplicated, cite both source sections/meanings until the owner issues a canonical crosswalk; do not infer missing requirement text or silently resolve a policy conflict.

## History
- 2026-11-17 (BNB-PMS/t2): initial
