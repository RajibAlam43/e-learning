# Checkout and login decisions

Agreed on December 4, 2026. Checkout, inline authentication and guided enrollment
are implemented in the working tree. See [Checkout and enrollment preview](checkout-preview.md)
for the local test setup; hosted deployment still uses the normal release process.

## Shared checkout and purchase modes

Use one standard checkout page with shared pricing, authentication, customer
details, terms, payment methods and payment results. Support three purchase modes:

- Courses: one or more individual courses in a single order.
- Semester: one semester and its configured credit allowance.
- Program: one full program under its access and registration terms.

Keep semester and program purchases separate from other purchase types. Do not
mix courses, semesters and programs in one order for this version.

A semester purchase buys the semester credit allowance. Course selection belongs
in enrollment after the semester purchase; checkout does not require choosing
courses before payment. The existing selection-before-payment behavior is not the
target experience.

## Guided semester enrollment

Offer guided course enrollment after a semester purchase is confirmed and the
student returns to the site. Let the student choose a program, preferably
preselecting the program from which checkout was initiated. Preserve that program
context through checkout, authentication and the payment return. Let the student
change the proposed program.

Use the action label **Enroll in courses**. Choosing a program guides the semester
course assignment; it does not grant the full-program entitlement sold by a program
purchase.

The standard semester allowance remains **18 credits**. Guided enrollment assigns
up to **15 credits**, leaving **3 credits for the student's own choices**. Select
whole courses within the available budget; do not force exactly 15 credits if
eligibility or course sizes produce a smaller valid assignment. Respect the
allowance snapshotted on an existing purchased pass.

Base assignment on recognized completed credits, available offerings and, most
importantly, the program's curriculum semester order. Start with the earliest
unfinished curriculum semester and prioritize its required courses. Skip courses
whose academic credit the student has already earned. Enforce prerequisites,
capacity, registration windows, access eligibility, timetable compatibility and
the pass's remaining allowance. Filling the credit budget must not take priority
over curriculum progression.

Store explicit, stable curriculum ordering. Free-text semester labels are display
labels, not a reliable academic sort order.

When a proposed course has multiple eligible offerings, show a class-time dropdown.
Include only offerings compatible with the other proposed courses. Preserve the
chosen offering on confirmation and revalidate availability before enrolling.

Preserve existing registrations and never silently withdraw or replace them when
the student changes the proposed program or runs guided enrollment again. Repeated
use must not add another 15 credits or duplicate a course. Account for existing
registrations and the remaining allowance before assigning additional courses.

For the dashboard Enrollment view:

- Combine the current Semester and Course by course tabs into one manual course
  selection tab, since both are driven by the student's own choices. Preserve the
  distinction between using a pass and paying for individual courses within that
  flow.
- Provide a separate guided enrollment tab where the student can buy a semester
  pass and then use Enroll in courses.
- If a usable semester pass is already owned, show it and its used/remaining
  credits, and offer Enroll in courses without another purchase.
- Keep credit waivers available separately.

Use the same guided enrollment behavior after payment and from the signed-in
dashboard. The purpose is to offer institution-assigned courses for students who
prefer a closed-credit experience, while retaining manual choice.

A prepayment availability estimate is not a prerequisite for this version. Course
supply is an operational responsibility; if a purchased pass cannot be used, a
refund can be considered manually when requested. Add no automated refund flow.

When an earlier curriculum course is unavailable, assignment may continue into
later curriculum semesters if prerequisites permit. Keep eligible courses from
earlier unfinished semesters first in priority. An unavailable earlier course
remains outstanding; advancing does not waive it or mark it completed. Show the
skipped course and why it was not assigned.

## Public prices and totals

Show the purchase summary, public item prices, applicable public discounts and
total without requiring sign-in. Place the order details and total above the
authentication and payment form. Omit the discount row when no discount applies. Calculate authoritative prices on the server.

Explain that signing in can apply discounts based on eligible previous purchases.
After authentication, validate access and recalculate the total. Show the updated
summary before payment, including the reason for each adjustment. Never proceed
directly to a gateway without letting the customer review the final amount.

## Combined identifier and inline authentication

Replace the email/phone toggle with one email-or-mobile-number field in both login
and checkout. Detect the channel and normalize identifiers consistently on the
server. Support the existing Bangladesh phone formats and show validation messages
appropriate to the entered identifier. Allow the customer to correct the identifier.

Follow the existing login page's design, typography, colors and component styling
where appropriate. The supplied screenshots illustrate the combined-field
interaction; they do not replace the site's visual identity.

Within checkout, keep authentication in the same page and form area:

1. Ask for email or phone, then let the customer select Continue.
2. For an existing password account, ask for the password.
3. For a new account, send a verification code and ask the customer to verify it.
4. After verification, collect the name and set up the password needed for future
   password login. Collect only other genuinely required setup details.
5. For existing users, request profile completion only when required information
   is missing.

Handle Google-created accounts without passwords, unverified accounts, password
recovery and verification inside the checkout experience. Preserve the selected
purchase and summary throughout. Use the same authentication behavior in ordinary
login, with navigation appropriate to that login's destination.

The account-existence disclosure from presenting different next steps is an accepted
tradeoff. Retain abuse controls and rate limits for account lookup, login and code
sending/verification.

## Access validation after authentication

Immediately after authentication, validate the purchase against the customer's
actual current entitlements and update pricing. Keep those results visible while
collecting any missing profile information.

For a course the customer already has usable registered access to, retain the item
and show a clear error above the form. Explain the affected course and access source, with a link
to the relevant course or program where appropriate. Do not silently remove the
course or automatically remove it with a notification. The customer must resolve
the conflicting item before paying; recalculate the total when the selection changes.

Apply a narrow access rule:

- Expired access does not automatically prevent another purchase.
- Being listed in a program curriculum alone is insufficient to establish access.
- Check the actual entitlement and registration eligibility, including any
  applicable allowance, prerequisites and availability.
- Temporary program or semester access is not automatically equivalent to the
  standalone access the customer is trying to purchase.

## Program discounts for previous standalone purchases

Discount a full-program purchase for eligible courses previously purchased
separately. Calculate the program's average price per credit using its required
credits, rather than the sum of every offered elective:

```text
price per credit = program price / required program credits
credit discount = price per credit * eligible previously purchased credits
final discount = min(credit discount, eligible amount actually paid, program price)
program total = program price - final discount
```

For example, a BDT 12,000 program requiring 120 credits values six eligible credits
at BDT 600. If the customer paid only BDT 200 for those eligible standalone
purchases, the discount is capped at BDT 200.

Count each academic course identity once, including when it has multiple offerings.
Count only courses recognized by the purchased program and respect its elective
limits. Exclude free grants, credit waivers, refunded purchases and access acquired
through other programs or semester passes. Apply the program requirements used
for the purchase rather than silently changing an existing purchase contract.

Expired standalone purchases qualify for the discount when the student completed
the course and its earned credits count toward the program's requirements. Current
access is not required in that case: the student has already earned the relevant
academic credit. An expired, incomplete purchase does not qualify on this basis.

Recognize those existing earned credits toward program completion, counting each
course once and respecting the program's requirements and elective limits. The
financial discount does not itself award new academic credit or waive completion
requirements for courses the student has not passed.

## Final review and payment

Keep ownership/access errors and price adjustments visible above the form and in
the purchase summary. Save submitted customer details and use them appropriately
for checkout; form fields must not be merely cosmetic checks.

After successful authentication, required profile completion, purchase validation
and terms acceptance, show an explicit Pay BDT X action for the reviewed final
total. Use the shared bKash and SSLCommerz payment flow. A valid zero-total purchase
must activate the purchased access without opening a payment gateway.

## Refund scope

No automated refund policy or new refund automation is included in this work.
Refunds may be reviewed manually in the future. Do not add refund-dependent
discount recovery or automated repayment rules as a prerequisite for this checkout
change. This decision does not request removal of existing refund-related code.

## Enrollment interface refinements

Use Program enroll and Self enroll as the enrollment tabs. In Self enroll, program
and curriculum semester are compact list filters; show semester only after choosing
a program. Keep selections when filters change and omit Level. Hide ineligible
courses by default, with an Include ineligible courses toggle showing unmet
prerequisites. Keep these courses disabled. Keep waiver copy concise. Show the
dashboard enrollment card only for an owned semester pass, without rule explanations.

## Program membership and automatic coverage — December 5

My Programs includes every published program containing a course in the student's
course enrollment history, including purchases, free grants, semester registrations
and program registrations. This association tracks progress and never creates a
CollectionEnrollment or grants other course access. Purchased program rights remain
separate. Program details show a progress bar and the public curriculum structure;
recognized completed courses show green checks instead of cart buttons.

Enrollment has Semester enroll (the guided pass flow), Program enroll for active
purchased programs, Self enroll and Credit waivers. Self enroll chooses funding
without asking the student: an eligible purchased program first, an eligible open
semester pass next, and the listed individual course price for anything remaining.
Apply semester allowance to whole courses that fit. There is no extra-credit rate
or fee note. Show the actual funding source under courses in Self enroll and checkout.

Store coverage with each order item and reserve pending allowances. Recheck prices,
prerequisites, capacity, timetable and coverage before initiating payment. Preserve
course selection order through payment validation. Covered course registrations use
their actual program or semester entitlement; they do not become independently paid
grants. A zero-payable checkout completes without a gateway.

Course-detail Enroll adds to an existing course cart and opens shared checkout.
An existing program cart remains separate. Hide full-program purchase controls when
its fee is unset; do not sell an unpriced program through a direct API call. An unset
semester fee defaults to 7,500 BDT on the server. Semester fees cannot be zero through
the platform. Show Closed below the fee when registration is unavailable. Serialize
semester administration changes and reject overlapping enabled registration windows;
academic teaching dates may overlap.
