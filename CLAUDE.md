# Homa — branch `claude/adoring-maxwell-9q0k2s`

## Sources of truth

On this branch, the `homa-engineer` skill and every task take their rules and plan from these two Notion pages:

| Notion page | Owns | Repo copy |
| --- | --- | --- |
| [Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576) | Every rule, journey and Homa-set value. Code follows it. | `docs/homa-mvp-features.md` |
| [Homa MVP App Development Plan](https://app.notion.com/p/42e8436ade40818dbb5efb74292cbbaf) | Repo layout, backend and frontend plan, API contract, slices and delivery order, settled decisions | `docs/homa-mvp-development-plan.md` |

- These two pages replace the "Homa MVP Backend Development Plan" as the plan to follow. The App Development Plan builds on that backend plan, and where they differ, the App Development Plan is current.
- Read the Notion pages before starting work. If Notion and the repo copy differ, Notion wins: update the repo copy in the same change.
- If a rule is unclear or missing, ask the founder. Don't invent business rules.
- Change Notion only when the founder asks.
