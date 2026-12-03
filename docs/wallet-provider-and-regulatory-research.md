# NeaRer Wallet — provider and Nigerian regulatory research notes

Research snapshot: 3 December 2026
Scope: initial direct-APK distribution, NGN-denominated internal wallet, deposits through a payment provider, NeaRer-to-NeaRer transfers, purchases of NeaRer digital features, and creator earnings.

This is product/engineering research, not legal advice, a licence opinion, or confirmation that NeaRer has been approved by any regulator or payment provider. Re-check official documents and obtain written advice/approval before accepting live customer funds.

## 1. CBN framework: do not assume a closed-loop label avoids regulation

The CBN's Framework and Guidelines on Mobile Money Services in Nigeria (July 2021) says Mobile Money Operators must be licensed by the CBN and lists wallet creation/management and e-money issuance among permissible MMO activities. It also describes KYC, customer-fund safeguards and consumer protection obligations.

Official source:
- https://www.cbn.gov.ng/Out/2021/CCD/Framework%20and%20Guidelines%20on%20Mobile%20Money%20Services%20in%20Nigeria%20-%20July%202021.pdf

The CBN's Payment Service Providers page lists licensing categories and relevant frameworks, including stored-value/prepaid-card and mobile-money rules:
- https://www.cbn.gov.ng/PaymentsSystem/PSPs.html

The CBN's published PSP licensing categorisation describes different permissions for payment solution services, payment solution service providers, mobile money operations and switching/processing. It is not safe to infer that a software merchant or ordinary Paystack merchant account has permission to issue stored value or operate an independent wallet:
- https://www.cbn.gov.ng/out/2020/ccd/categorization%20of%20psps.pdf

Engineering decision:
- NeaRer must not launch customer-funded balances or P2P transfers until Nigerian counsel and the CBN-authorised partner confirm the exact legal structure.
- Preferred route to investigate: operate the user-facing NeaRer experience under an appropriately licensed partner's programme/ledger or other explicitly approved arrangement, rather than assuming NeaRer can self-issue e-money.
- Do not hold, pool, safeguard or settle customer funds in a normal creator/business bank account.
- No customer cash-out is in the initial product scope, but refunds, reversals and customer remediation remain mandatory where applicable.

## 2. Paystack is a merchant payment provider, not automatically NeaRer's wallet licence

Paystack's current merchant terms describe settlement to a payout account in the merchant's name, local payout timing subject to acquiring banks, disputes/chargebacks, reversals, refunds and the merchant's responsibility for its products and services:
- https://paystack.ng/terms

Paystack's published Nigeria pricing currently describes local transactions at 1.5% + NGN 100, capped at NGN 2,000, with the NGN 100 component waived below NGN 2,500. Actual charges and availability must be rechecked in the merchant dashboard/contract:
- https://support.paystack.com/en/articles/2130306

Engineering decision:
- Paystack is intended as a deposit checkout option only, subject to written confirmation that the proposed deposit flow and business model are permitted for this merchant account.
- Paystack payment success in the app, redirect, screenshot or unverified callback is never sufficient to credit a wallet.
- Verify signed webhooks, independently verify transaction status, deduplicate events, reconcile settlement, and credit once.
- Do not assume ordinary Paystack merchant settlement allows NeaRer to pay arbitrary creator earnings or customer wallet balances from an internal ledger.
- Fees are not zero; show the applicable fee and total before deposit, or clearly disclose who bears the fee.

## 3. Free hosting limits are incompatible with a production availability promise

Cloudflare's current Workers limits page lists a Workers Free request quota of 100,000 requests/day and a CPU time limit of 10 ms/request, among other limits:
- https://developers.cloudflare.com/workers/platform/limits/

Cloudflare's D1 FAQ states that the Free plan is intended for prototyping/experimentation and that database queries return errors when daily read/write limits are exceeded:
- https://developers.cloudflare.com/d1/reference/faq/

Engineering decision:
- Cloudflare Workers + D1 may be used for local development or isolated sandbox testing if signup/account terms allow it without adding a card or enabling paid usage.
- It must not be represented as production-grade hosting for customer funds or as a guarantee of uninterrupted transfers.
- Do not enable billing, auto-upgrades or paid overages. Stop if a card or payment method is required.
- If no zero-cost, commercially permitted, locally compliant production host and licensed operating partner are available, keep real-money functionality disabled. Do not misrepresent a hobby service as a reliable financial ledger.

## 4. Product and accounting decisions

- All money uses integer kobo, not floating-point numbers.
- Every posted journal balances debits and credits per currency and value class.
- Customer deposits create customer-fund liabilities, not creator revenue.
- P2P transfers debit one customer's wallet liability and credit another's. No Paystack call is needed for each internal transfer once the approved ledger programme supports them.
- A purchase allocates the exact customer debit between seller/publisher payables and NeaRer platform revenue. No unallocated remainder is allowed.
- Refunds/reversals use compensating journals; posted ledger entries are never edited or deleted.
- A creator earnings statement includes NeaRer's earned platform share and subtracts refunds, payment fees, taxes and third-party content/seller shares. Customer deposits and P2P transfers are excluded.
- A bank payout is a separate external settlement operation and requires an approved provider, verified business/beneficiary details, authorisation, reconciliation and audit records.

## 5. Open questions that must be answered before live launch

1. Which licensed entity is responsible for issuing/safeguarding stored value and maintaining customer wallet liabilities?
2. Does that entity expressly support internal P2P transfers and NeaRer digital-feature purchases?
3. Is Paystack willing to process deposits for the exact NeaRer closed-loop model under the existing merchant account, and what product/category/contract changes are needed?
4. Which entity owns the funds at each stage and which entity settles NeaRer's earned platform revenue to the creator's Nigerian bank?
5. What KYC/KYB, AML/CFT, transaction limits, sanctions checks, complaint handling, data retention and reporting duties apply?
6. Where must payment transaction data be stored, and what current CBN/NDP Act requirements apply to the selected partner and NeaRer as a technology provider?
7. Can a production provider meet security, availability, backup, recovery and data-location needs with genuinely zero cost at the intended volume? If not, obtain explicit budget approval or do not launch live funds.

## 6. Practical conclusion

We can build the Android user experience, local drafts, catalogue, purchase/entitlement contracts, accounting projections, SQL reference schema, and sandbox tests now. We cannot honestly claim that live stored-value wallets, deposits, P2P transfers or creator payouts are ready until the authorised partner, compliance, infrastructure and security gates are complete.
