# Checkout and enrollment preview

The local preview uses the real API, authentication, Flyway schema, PostgreSQL,
pricing and enrollment services. Email/SMS delivery and bKash/SSLCommerz are
simulated in test-source adapters. No payment is charged and no code is sent to
an external address or phone. These adapters are not packaged in the API image.

Open [the preview launcher](http://localhost:18080/public/preview) for links to
course, semester and program checkout, enrollment, login and the code inbox.

All seeded accounts use the password `Learning123`:

| Account | Scenario |
| --- | --- |
| `tester@preview.test` | Fresh checkout with no existing purchases |
| `credits@preview.test` | Previous standalone purchases, including an expired completed course with earned credit |
| `pass@preview.test` | An existing 18-credit semester pass ready for course enrollment |
| `program@preview.test` | A purchased full program, ready for Program enroll |
| `mixed@preview.test` | Purchased Foundations program plus a 4-credit legacy pass fixture, for mixed coverage |

For a new-account test, enter a new address such as `new-student@preview.test`.
After Continue, use the launcher's inbox form to retrieve the generated code.
Verification and profile setup stay in checkout. Then accept the terms and select
a payment method. The simulated gateway lets you confirm or cancel payment.

After semester payment, select Semester enroll on the result page. The originating
program is preselected. Review and confirm the proposed course assignment, then use
Self enroll to spend the remaining allowance. Reopening guided enrollment
does not assign another fifteen credits.

## Start the preview

Use a disposable, loopback-only PostgreSQL instance on port 55449 with separate
`checkout_preview` and `checkout_test` databases. The current local instance uses
`/private/tmp/elearning-checkout-pg`, user `postgres`, and trust authentication.
Keep it bound to loopback; do not point the preview or integration tests at hosted
data. The integration-test database must end in `_test`.

From the repository root, run:

```bash
./gradlew :api:checkoutPreview --console=plain
```

From `apps/web`, run:

```bash
CHECKOUT_PREVIEW=true \
NEXT_PUBLIC_API_URL=http://localhost:18080 \
API_URL=http://127.0.0.1:18080 \
npm run dev -- --hostname 127.0.0.1 --port 3024
```

The web preview flag enables only a loopback rewrite for the simulated gateway.
Production does not enable that rewrite. Google sign-in requires the normal Google
client configuration; the local scenarios use email/phone authentication.

## Verify the flow

With both servers running:

Foundations of Faith has Monday morning and evening offerings so the guided plan
can exercise the class-time dropdown. Confirmation retains the selected offering.

```bash
playwright-cli -s=elearning-checkout open http://localhost:3024/login
playwright-cli -s=elearning-checkout run-code --filename=tests/checkout-enrollment-smoke.js
```

This smoke test creates a new local account and exercises the actual UI and API.
It covers public totals, code verification, profile setup, simulated payment,
program context, fifteen assigned credits, three manually selected credits,
ownership errors, free enrollment, responsive layout and ordinary password login.

Apply migrations V44 and V45 through the normal migration release process before
deploying the application changes. Hosted services continue to leave Flyway
disabled at application startup.

For automatic coverage, sign in as mixed@preview.test and choose Foundations of
Faith, Quran Studies, Arabic Reading and Prophetic Biography in Self enroll. The
first two are covered by the Foundations program, Arabic by the pass, and Prophetic
Biography costs its listed 600 BDT. The selected course order is preserved. This
fixture intentionally has a four-credit legacy allowance; new passes still default
to eighteen. Leave checkout unconfirmed to retain this scenario for another test.

credits@preview.test demonstrates My Programs membership through individual course
purchases, including the completed Foundations course's green check. The Foundations
preview program's full-program fee is intentionally unset after its existing grant,
so its public page also demonstrates hiding the full-program purchase toggle.
