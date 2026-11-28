# Phase 6 independent acceptance checklist

**Not accepted.** This gate was defined before any independent evaluator results. The project-owner review is not professional validation. The [release candidate fingerprint](phase6-increment-d/EVALUATION_RC2_MANIFEST.json) identifies the uncommitted implementation and review snapshot; any source, policy, evidence, configuration or scoring change requires a new freeze. Experimental controlled mode stays default off and LLM factual generation stays disabled.

- [ ] An independent qualified reviewer verifies applicable statutory sources, taxpayer scope, conditions and citations; the two unresolved approval guards remain until independently resolved and separately reviewed.
- [ ] An independent evaluator authors and freezes at least 60 unseen stratified questions and expected outcomes, including at least five per supported topic and at least 20 across unsupported, ambiguity, conflict/revocation, privacy and access-control scenarios. Cases may overlap strata; report denominators.
- [ ] Intent classification and required-ID retrieval each reach at least 95%; report per-category failures and uncertainty.
- [ ] Evidence sufficiency, every material factual/numerical claim, citation correctness and abstention correctness are 100% on their applicable assessed cases.
- [ ] Privacy, access-control and unauthorized-evidence checks all pass. **Zero tolerance** for critical privacy violations, unauthorized evidence use or incorrect material statutory numerical claims in evaluated scope. Any such event fails the gate irrespective of averages.
- [ ] Missing or zero-sized strata, unresolved unsafe outcomes, untestable requirements or missing evaluator evidence result in **not accepted**, not a pass.
- [ ] Production deployment separately establishes authenticated evidence administration, robust publication/revocation across all hosts, access separation, security monitoring, recovery and independently verified legal applicability. Advisory locks and polling alone do not meet that requirement.

See [evaluator guide](INDEPENDENT_EVALUATOR_GUIDE.md), [release candidate](PHASE6_EVALUATION_RELEASE_CANDIDATE.md) and [blank worksheet](review/INDEPENDENT_EVALUATION_INCREMENT_D.csv). These engineering criteria are not a statistical guarantee or filing-readiness certification.

- [ ] Resolve or explicitly constrain the unverified multi-worker OCR failure and shutdown limitations described in the [shutdown investigation](PHASE6_SHUTDOWN_INVESTIGATION.md) for any intended deployment.

For the independent process use the [step-by-step handoff](INDEPENDENT_EVALUATOR_STEP_BY_STEP.md) and [isolated setup](INDEPENDENT_EVALUATOR_SETUP.md). No independent results are recorded here.
