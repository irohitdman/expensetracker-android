# Real SMS samples

Drop masked real SMS here as `.sms` files (any name, e.g. `hdfc.sms`, `icici-card.sms`).
The parser tests read every file in this folder, so each new sample becomes a test.

Mask before saving: account / card digits (keep the last 4 as e.g. 1234), names of people,
phone numbers and reference numbers (keep the length, replace digits).

Format (same as `core/sms-parser/src/test/resources/fixtures/synthetic.sms`):

```
### short-name-for-this-case
sender: VM-HDFCBK
received: 2026-10-27T13:45
body: Rs.250.00 debited from A/c XX1234 on 27-10-26 to VPA zomato@hdfcbank. UPI Ref 430112345678.
expect: kind=TRANSACTION amount=250.00 direction=DEBIT last4=1234 counterparty=Zomato
```

`expect:` can be left as just `kind=TRANSACTION` if you don't know the rest; Claude will fill it in.
Multi-line SMS: keep the lines under `body:` until the `expect:` line.
