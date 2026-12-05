---
name: "backend-module-discipline"
description: "Enforce Clean Architecture/DDD module layout (domain, usecase, infra, kernel, ie) for Java/Spring backends. Use when creating, reviewing, or refactoring any backend module, usecase, entity, port, controller, or integration event."
---

# Backend Module Architecture & Engineering Discipline

Layer-based and framework-agnostic; reference stack is Java + Spring. Business logic sits at the center; frameworks and delivery mechanisms are edge details.

## Step 0: Understand the spec before writing code

Before creating or changing anything, read the task carefully and, for every class, rule, or file you are about to touch, explicitly decide:

1. Which layer owns it (domain, usecase, infra, kernel, ie, or app).
2. Why it belongs there (use the placement tests below).
3. What must NOT be in that layer, and whether anything you planned violates that.

Misplacement is the most common failure. A rule in the wrong layer silently erodes the architecture, and later fixes are expensive. If a requirement is ambiguous between layers, apply the placement tests, state the choice and reason briefly, and ask only if it is genuinely undecidable. Do not copy a layout blindly; reason from what each layer is for.

## Simplicity first

- Build only what the current requirement needs: no speculative ports, events, abstractions, or extension points.
- Create folders only when they have content.
- Start with one bounded context. Split only when the language, rules, or ownership clearly differ.
- Use integration events only for real cross-context communication.
- Extract shared code only after a second real use.
- When two designs both follow these rules, choose the one with fewer types and less indirection.
- Simplicity never justifies skipping layer boundaries, dependency direction, or the rules in this skill (including usecase interfaces, per-usecase DTOs, and quality gates).

## Pillars

- **Domain-centric:** Clean Architecture, SOLID, DDD.
- **Strict encapsulation:** each bounded context is a black box exposing behavior only through usecase `port/in` (inward) and integration events (outward).
- **Inward-only dependencies:** infra -> usecase -> domain -> kernel.

## Modules

- `kernel/`: tiny immutable, domain-agnostic value objects (`Money`, `Percentage`). Java stdlib only. Admission requires all of: needed by 2+ bounded contexts; immutable value object compared by value; no rule specific to one context; no deps beyond the JDK. Changes are reviewed like contract changes. The only module `domain` may import.
- `ie/`: integration event contracts only (`ie/port/` interfaces, `ie/events/` events). No behavior. Events carry primitives, Strings, and `kernel/` types, never domain objects. Depends only on `kernel/`; `domain` never imports it.
- `app/`: composition root; only module depending on every bounded context. Owns startup, runtime entry point, wiring of infra to ports.
- `deploy/<target>/`: infrastructure as code.
- Other shared modules: domain-agnostic cross-cutting primitives; domain may not import them.

## What belongs where (the core of this skill)

### domain = application-wide (enterprise) business rules

Rules that hold true for the business regardless of which feature or usecase triggers them. They would survive if every screen, API, and workflow were rewritten.

Belongs:
- Entities, aggregates, value objects, domain id generators (`ReservationId().generate()` returns a String).
- Invariants and state transitions each object enforces on itself (e.g. a submitted reservation cannot be submitted again).
- Domain exceptions in `domain/exception/` for business-rule violations.
- Names from the ubiquitous language.

Must not:
- Import `usecase`, `infra`, `ie`, other shared modules, or any framework (no Spring, JPA, Jackson annotations). Only `kernel/`.
- Contain feature-specific orchestration, workflow sequencing across objects for one scenario, or "what this endpoint does".
- Know about DTOs, ports, repositories, transactions, HTTP, messaging, or events as transport.
- Push its rules outward: no rule that a domain object should enforce may live in a usecase or controller.

Test: "Would this rule still be true if this application's feature set changed completely?" Yes -> domain.

### usecase = application-specific business rules

Rules and flow that exist because of what this application does: orchestrating domain objects to fulfil one specific intent. Created only when the domain alone lacks an orchestrator.

Belongs:
- One usecase = one interface (`port/in`) + one implementation (`usecase/`). No god services.
- Sequencing: load via an out-port, call domain behavior, persist via an out-port, publish an IE.
- Application-specific policies (who may do this, what happens next, which event to emit).
- Dedicated request/response DTOs per usecase in `dto/` (never shared between usecases).
- Usecase-level exceptions in `exception/` for orchestration failures (e.g. entity not found, not authorized to proceed).
- Outbound interfaces in `port/out` (repository, IE publisher, clients).
- IE handler usecases in `usecase/ie/` (see below).

Must not:
- Import `infra` classes or any framework/cloud SDK; reach infrastructure only through `port/out`.
- Re-implement or duplicate a rule a domain object should own.
- Return or accept domain objects across the boundary to callers (use DTOs).
- Depend on another bounded context's domain/usecase/infra.

Test: "Is this about coordinating objects to achieve a specific intent of this app?" Yes -> usecase. "Is it a rule of the business itself?" -> domain.

### infra = technical implementation

Up to four subdirectories, each created only when needed:
- `persistent/`: repositories (implementing `port/out`), DB access, caching, entity/row mapping.
- `transport/`: `controller/` (REST; depends on `port/in` interfaces and their DTOs, never implementations or domain objects), `messaging/` (queue/scheduler triggers that call ordinary usecase ports), `client/` (cloud SDKs, third-party APIs behind `port/out`).
- `security/`: auth infrastructure; maps token claims into the domain's terms.
- `event/`: IE publisher and listener (Spring `ApplicationEventPublisher`, `@TransactionalEventListener`, `@EventListener`).

Each submodule owns its own exception level for technical failures.

Must not:
- Contain business rules or orchestration decisions. If an `if` encodes a business or application decision, it belongs in domain or usecase.
- Be depended on by domain or usecase.
- Be imported by another bounded context.

Infra depends only on domain, usecase, and shared modules. Cloud/runtime SDKs appear only in `app/` and in infra submodules implementing a usecase port.

## Blueprint

```text
<bounded-context>/
├── domain/
│   ├── <Entity>.java
│   ├── <Entity>Id.java
│   └── exception/
├── usecase/
│   ├── port/
│   │   ├── in/     # usecase interfaces and IE handler interfaces
│   │   └── out/    # repository, IE publisher, client interfaces
│   ├── dto/        # per-usecase request/response DTOs
│   ├── exception/
│   ├── ie/         # IE handler usecase implementations
│   └── <UsecaseImpl>.java
└── infra/
    ├── persistent/
    ├── transport/{controller,messaging,client}/
    ├── security/
    └── event/

ie/{port,events}/    kernel/
```

### usecase/ie/ (IE handler usecases)

`usecase/ie/` holds the implementations that handle integration events, one per event (`HandleReservationSubmittedIE implements ReservationSubmittedIEHandler`). Their interfaces stay in `usecase/port/in/` because they are inbound gateways like any usecase port. The infra listener injects the handler interface, never the implementation. An IE handler is a usecase: it orchestrates domain objects in response to an event, so it follows the same rules (no infra imports, out-ports only, no god handler). Regular usecase implementations stay at the `usecase/` root.

## Encapsulation rules

- `usecase/port/in` is the only entry into a context's behavior; callers depend on the interface.
- Contexts talk only through `ie/` events. Never import another context's domain, usecase, or infra.
- Domain objects never cross transport; controllers use the port's DTOs for OpenAPI.
- Within a layer, siblings may reference each other freely.

## Separation of definition and implementation

- Interface and implementation never share a file.
- Preferred naming: implementation named for the action, interface for the actor: `UserRegisterAccount implements UserAccountRegistrator`; methods reveal intent (`register()`).
- Exceptions are owned by the layer that raises them: `domain/exception/`, `usecase/exception/`, `infra/<submodule>/`.

## Integration events

| Component | Location |
| --- | --- |
| Event interface (`ReservationIE`) | `ie/port` |
| Events (`ReservationSubmittedIE`) | `ie/events/` |
| Publisher interface | `usecase/port/out` |
| Publisher impl (`SpringReservationIEPublisher`) | `infra/event/` |
| Handler interface | `usecase/port/in` |
| Handler impl | `usecase/ie/` |
| Listener | `infra/event/` |

Rules: exactly one IE publisher per context with `.publish()` taking the IE interface; listener injects the handler interface; one handler per event; publisher and listener delegate to the framework's dispatching and transaction management. Event handling is synchronous in the transaction or via a durable outbox, never fire-and-forget threads.

## Workflow (enforced order)

1. Domain first: business objects and rules.
2. Usecase second: orchestrators, ports, DTOs, IE handlers.
3. Infra last: persistence, transport, security, events.

Infra can only be written once the ports it satisfies exist.

## Testing and quality gates

- Intent-focused unit tests are a prerequisite for all gates; test behavior and I/O contracts, not implementation. Domain and kernel tests run with no framework. Use shared fixtures/builders. `persistent` and `event` infra are verified with Testcontainers/LocalStack, not mocks alone.
- Gates (any failure fails the module): CRAP index below 6; mutation score kernel+domain >= 90%, usecase >= 80%, infra no mutation gate; mutation score never drops below its last passing score (ratchet); report overall score and test strength (killed / covered); equivalent mutants excluded only with a written reason; dependency rules verified by tooling (domain imports only `kernel/`, `kernel/` imports nothing); startup within budget.

## Deployment discipline

Bounded contexts are runtime-agnostic; changing the deployment target changes only `app/` and `deploy/`. Deployables are stateless, configured from outside, bounded startup, disposable, connection-aware, observable (structured stdout logs; health/readiness via `transport/`). Default is one deployable for all contexts; split per context only for scaling, ownership, or fault isolation, moving events to a durable broker confined to `infra/event/`. Scheduled/long-running work enters through `infra/transport/messaging/` and calls an ordinary usecase port. Build once, deploy the same artifact everywhere. Reference target: AWS Lambda behind API Gateway.

## Final self-check before delivering

- Does any domain file import anything besides `kernel/` and the JDK?
- Does any usecase file import infra, a framework, or a cloud SDK?
- Is any business rule living in a controller, repository, listener, or usecase that a domain object should enforce?
- Is any orchestration or application-specific policy sitting in domain?
- Does infra contain any decision logic beyond technical translation?
- Does one context import another's internals?
- Are IE handler implementations in `usecase/ie/`, one per event, with interfaces in `port/in`?
- Are interface and implementation in separate files, with per-usecase DTOs?
- Is there any type, folder, event, or abstraction that no current requirement needs?