# ADR-010 · Product positioning: what an identity can really do, not the governance work queue

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Lineward serves three purposes, and when they conflict the order decides: the base of a product, a serious technical platform, and a professional showcase. This record is about the first one, and it has been pending since the decision index was written, with a note that it had to be settled before the project is presented to anybody. It is being settled now because that presentation is this week.

The positioning question is not what Lineward is able to do. It is **which sentence is said first**, because that sentence decides which comparison table the listener opens.

**The finding that forced this.** Section 17.8 described the gap as a mid-size organization with a modern identity provider, no budget for an enterprise governance programme, and in regulated sectors the condition that the data stay on its own servers. That description has an occupant, and it is not a company nobody has heard of:

**midPoint**, by Evolveum, is an open source identity governance platform under the European Union Public Licence. It is free to use, and the only features reserved for paying subscribers are clustering and the removal of some footer messages. It covers provisioning with retries, a role model more general than classic RBAC, access requests with approvals, access certification since version 3.2, segregation of duties and audit. It is deployed in banking, telecommunications and the European public sector, and it presents itself as an essential component for the regulatory compliance of any mid-size or large organization. Its own roadmap places non-human identities, AI agents included, in the 4.12.0 long term support release.

Section 17.8 had written its own refutation signals in advance, and the first of them was that an enterprise vendor would publish a light, affordable edition. That is not what happened. The light, free, self-hostable edition was already there and had been for years, built by an open source project rather than by a vendor moving down-market. The signal was right about the risk and wrong about the direction it would come from.

**What this does not change.** That the problem is real and that it is paid for is now better supported, not worse: SailPoint sells it at a median of a hundred and ten thousand dollars a year, Okta built an agent governance product for it, and Evolveum has sustained an open source platform around it for fifteen years. Three independent parties do not fund the same problem by accident.

**The forces at play:**

- **One person, building part time.** Feature parity with a fifteen year old platform is not a plan, it is a way of being perpetually second.
- **The complaint about midPoint is not its price, it is its on-ramp.** It is a policy engine: it tells you nothing until you have described your organization, your roles and your policies to it. Its documentation is widely reported as not being for beginners, and the cost does not disappear, it moves from the licence to the expertise.
- **Lineward today already does the opposite.** Point it at three systems and it reports the accounts nobody can account for, without a single rule having been written.
- **Nothing open source answers the question an attacker would ask.** How far does a stolen account reach. That capability is sold by closed, expensive products, and section 17.8 had already written it down as capability 2.
- **The author's field is offensive security.** In the first framing that is a line on a CV. In the second it is the credential.

## Options considered

**1. Lead as an identity governance platform.** Say "Lineward is an open source IGA platform that does lifecycle, aggregation, correlation, certification and audit". It is true, and it is the framing the README and section 2.1 carry today.

Its cost is immediate and is paid in the first five minutes of any conversation with somebody who knows the field. The listener opens a comparison table against midPoint, which is also open source, also free, also self-hostable, also European, and fifteen years ahead on every row. There is no answer to "why yours" that survives that table, because the honest answer is that this one does less. The table is not opened by the competitor. It is opened by the opening sentence.

**2. Lead with what an identity can really do, and how far it reaches.** Say "give us read only access for a day and we will tell you which accounts have no owner, and for each one, what it can actually do in your business". The governance core stays, as the foundation rather than as the product.

No comparison table opens, because what has been described is not a governance platform, it is a diagnostic. The claim is also close to true already: phase 1 reads, correlates and reconciles, and what is missing is the translation of a technical permission into a business capability, which is M4 and already on the roadmap.

Its risk is that it is a positioning bet with no client validation behind it yet, which is exactly the risk section 3.4 names as the project's main one.

**3. Lead with AI agent governance.** This was the original hypothesis of section 17.1 and it is already refuted in that section: Okta has sold agent governance since April 2026, with inventory, owner, certification and a kill switch, and Evolveum governs agents with the same tooling it uses for other non-human identities. Leading with it means claiming an empty field that two vendors are standing in.

What survives from it is narrower and is kept: the combination of a person and an agent acting on their behalf, where the authority adds up and the pair can do what neither should. Nobody addresses that, Evolveum's roadmap included.

## Decision

**Option 2.** Lineward leads with the question of what an identity can really do and how far it reaches, and not with the governance work queue.

Concretely, and this is the part that changes the plan rather than the wording:

1. **The headline question is "who can really do what, and is it dangerous".** The first deliverable a stranger sees is an answer with its evidence, not a tray of pending approvals.
2. **The IGA core stays and is not downgraded.** Aggregation, correlation and reconciliation are the foundation of the answer, and a diagnostic built on a toy governance core fails at the first hard question. Nothing already built is discarded.
3. **What is not built next:** the request catalogue, the approval workflow engine, certification campaigns, and a general purpose segregation of duties engine. These are what midPoint does best and what nobody would choose Lineward for.
4. **What is built next:** M4 with entitlements translated into business capabilities, so the answer is "can approve payments" and not `SAP_FI_Z03`; effective authority across a person and the agents acting on their behalf; and the smallest possible slice of writing, which is to revoke a finding and then read the system again to prove it was revoked. A revocation that has not been verified is a note, not a revocation.
5. **What ships first is the blast radius of an account**, not the full chain from a repository to a production database. The full chain needs to know which credentials are stored where, which no connector in the roadmap aggregates, and section 17.8 was right to mark it as future.

## Consequences

**The roadmap moves.** Phase 3 was requests, approvals and segregation of duties. M4 moves up and changes in character, and M5 and M7 move back. Horizon H1 no longer ends at "a real IGA including requests and approvals". The affected sections of the working document are 2.1, 2.2, 5.0, 11.0, phase 3, 17.1, 17.8 and 17.9, and they are revised in the same delivery as this record.

**The public face moves.** The README's opening paragraph describes a governance platform. It now describes what the platform answers.

**The demo moves.** It becomes the diagnostic: read the systems, find the account nobody can account for, show what it can reach. Those are steps 1 to 3 of the three minute demo already written in section 17.8, which is the half that was already realistic.

**The bet is not validated yet, and the rule that guards it still applies.** Section 17.8 committed to not building any of its five candidate capabilities before a conversation with a real client says which one weighs most. This record does not lift that rule. It decides the order of the roadmap and the sentence used to open, both of which are reversible, and it authorizes no feature that validation has not asked for.

**What would make this decision wrong**, written before looking for confirmation, as sections 17.1 and 17.8 both require:

- That Evolveum ships the same answer, which is plausible: it has the data already and only needs the risk layer on top.
- That a mid-size company does not care how far a stolen account reaches, because no audit asks it that.
- That the question cannot be answered well enough without the credential inventory the roadmap does not gather, so the honest version of the answer is too small to pay for.
- That the consultancy's clients want the work queue and not the answer, because what they lack is execution rather than insight.

**What does not change:** the security posture of ADR-014, the modular monolith of ADR-001, the domain model of ADR-013, and the principle that humans and AI agents are governed under one model. This record changes what is built first and what is said first. It changes nothing about how any of it is built.
