## [t3] Mapped SRS user journeys and interaction requirements
- Codebase/domain discoveries: SRS interaction baseline includes role-specific portals, strict scope controls, configurable workflow routes, goal-sheet acceptance/revision/version states, confidential 360, staged rating convergence, and final HR release. Frontend behavior must not imply final ratings or approved routes while baseline decisions remain open.
- Wrong assumptions and corrections: do not assume three-click navigation means filter persistence; do not surface sensitive identity/details just because a record is reachable; do not hard-code rating/360/auth policies from generic UX norms.
- Debugging dead-ends and what actually worked: context.md, decisions.md, and UX log/inbox were absent; the board identified t2 as the dependency, whose artifact plus targeted DOCX table extraction provided sufficient requirement anchors.
- Techniques/patterns worth reusing: specify visible actor, permitted action, state transition, error behavior, authorization boundary, and SRS IDs together; label IA suggestions separately from normative SRS behavior.
- Learnings consumed: [pm/srs-id-integrity]
